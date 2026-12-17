package dev.jmx.client

import dev.jmx.client.core.image.ImagePipeline
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * issue #33：JM1496089 的 3000×3600 混淆页。
 * 段数为 14/16 时采样退化为 1 倍，双位图估值 ~94 MiB；旧预算（堆/4，上限 128 MiB）在
 * 256 MiB 堆的手机上只有 64 MiB，直接拒载。下载侧 8 倍估值 82.4 MiB 又被固定 80 MiB 判据拒绝。
 * 这里锁住两条修复的边界。
 */
class LargeScrambledPageTest {
    private val mib = 1024L * 1024L

    // ---- 显示路径：预算 ----

    @Test fun decodeBudgetIsHalfTheHeapClampedTo32And256Mib() {
        assertEquals(128 * mib, readerDecodeBudgetBytes(256 * mib))
        assertEquals(256 * mib, readerDecodeBudgetBytes(512 * mib))
        assertEquals(256 * mib, readerDecodeBudgetBytes(4096 * mib))
        assertEquals(64 * mib, readerDecodeBudgetBytes(128 * mib))
        assertEquals(32 * mib, readerDecodeBudgetBytes(48 * mib))
    }

    @Test fun oldBudgetRejectedTheIssuePageOnA256MibHeap() {
        // 旧值：maxMemory/4，夹在 32..128 MiB。256 MiB 堆 → 64 MiB。
        val oldBudget = (256 * mib / 4).coerceIn(32 * mib, 128 * mib)
        assertEquals(64 * mib, oldBudget)
        assertEquals(1, readerScrambledSampleSize(3000, 3600, 1080, 14))
        assertEquals(1, readerScrambledSampleSize(3000, 3600, 1080, 16))
        // 段数能被采样倍数整除的页仍走 2 倍采样，旧预算下也正常——所以只有部分页失败。
        assertEquals(2, readerScrambledSampleSize(3000, 3600, 1080, 10))
        assertEquals(2, readerScrambledSampleSize(3000, 3600, 1080, 2))

        val full = readerDecodeReservation(3000, 3600, 1, 4_250_000)
        assertTrue(full > oldBudget)              // 旧预算下 require 直接失败（issue 的报错）
        assertTrue(full > oldBudget && full <= 128 * mib) // 旧的绝对上限 128 MiB 放得下，但旧预算只给 64 MiB

        // 新预算 = 堆的一半：256 MiB 堆 → 128 MiB，双位图直接放行。
        assertTrue(full <= readerDecodeBudgetBytes(256 * mib))

        // 更低的 128 MiB 堆 → 新预算 64 MiB：双位图仍放不下，但单图原地兜底放得下。
        val tight = readerDecodeBudgetBytes(128 * mib)
        assertEquals(64 * mib, tight)
        assertTrue(full > tight)
        val inPlace = readerInPlaceDecodeReservation(3000, 3600, 1, 4_250_000)
        assertTrue(inPlace <= tight)
        assertEquals(full - 3000L * 3600 * 4, inPlace) // 比双位图少一张整图，余量项相同
    }

    @Test fun sampledPageFitsEvenTheOldBudget() {
        val full = readerDecodeReservation(3000, 3600, 2, 4_250_000)
        assertTrue(full <= 64 * mib)
    }

    @Test fun inPlaceReservationCountsOneBitmapEncodedBytesAndScratch() {
        assertEquals(1080L * 1500 * 4 + 1024 + 8 * mib, readerInPlaceDecodeReservation(1080, 1500, 1, 1024))
        assertEquals(540L * 750 * 4 + 1024 + 8 * mib, readerInPlaceDecodeReservation(1080, 1500, 2, 1024))
        // 与双位图估值的差恰好是第二张整图的像素字节数。
        assertEquals(
            readerDecodeReservation(1080, 1500, 1, 1024) - 1080L * 1500 * 4,
            readerInPlaceDecodeReservation(1080, 1500, 1, 1024),
        )
    }

    @Test fun malformedDimensionsCannotOverflowTheInPlaceReservation() {
        for ((width, height) in listOf(0 to 100, -1 to 100, Int.MAX_VALUE to Int.MAX_VALUE)) {
            try { readerInPlaceDecodeReservation(width, height, 1, 1); throw AssertionError("must reject") } catch (_: IllegalArgumentException) {}
        }
    }

    // ---- 显示路径：原地行置换 ----

    private fun sourceRows(height: Int, width: Int): Array<IntArray> =
        Array(height) { row -> IntArray(width) { col -> row * 7919 + col * 31 + 1 } }

    /** 按 restoreMoves 逐行取源行的参考还原（等价于双位图 canvas 路径）。 */
    private fun restoreReference(rows: Array<IntArray>, height: Int, segments: Int): Array<IntArray> {
        if (segments <= 1) return rows
        val moves = ImagePipeline().restoreMoves(height, segments)
        return Array(height) { t ->
            val move = moves.first { t >= it.targetY && t < it.targetY + it.height }
            rows[move.sourceY + (t - move.targetY)]
        }
    }

    private fun applyInPlace(working: Array<IntArray>, perm: IntArray, width: Int) {
        applyRowPermutationInPlace(
            height = working.size,
            perm = perm,
            width = width,
            readRow = { row, dest -> working[row].copyInto(dest) },
            writeRow = { row, src -> src.copyInto(working[row]) },
        )
    }

    private fun assertInPlaceMatchesReference(height: Int, width: Int, segments: Int) {
        val original = sourceRows(height, width)
        val working = Array(height) { original[it].copyOf() }
        val perm = readerRowPermutation(height, segments)
        applyInPlace(working, perm, width)
        val expected = restoreReference(original, height, segments)
        for (t in 0 until height) {
            assertEquals("row $t / height $height / segments $segments", original[perm[t]].toList(), working[t].toList())
            assertArrayEquals("row $t / height $height / segments $segments", expected[t], working[t])
        }
    }

    @Test fun inPlaceRowPermutationMatchesRestoreMoves() {
        assertInPlaceMatchesReference(11, 3, 4)
        assertInPlaceMatchesReference(7, 2, 3)
        assertInPlaceMatchesReference(6, 5, 2)
        assertInPlaceMatchesReference(3600, 4, 14)
        assertInPlaceMatchesReference(3600, 4, 16)
        assertInPlaceMatchesReference(597, 4, 10)
        assertInPlaceMatchesReference(1, 4, 1)
    }

    @Test fun rowPermutationIsIdentityForSingleSegmentAndMapsMovesOtherwise() {
        val identity = readerRowPermutation(3600, 1)
        assertTrue(identity.withIndex().all { (i, v) -> i == v })
        val perm = readerRowPermutation(3600, 14)
        assertTrue(perm.toList() != (0 until 3600).toList())
        for (move in ImagePipeline().restoreMoves(3600, 14)) {
            for (offset in 0 until move.height) {
                assertEquals(move.sourceY + offset, perm[move.targetY + offset])
            }
        }
        assertEquals(0, readerRowPermutation(0, 10).size)
    }

    // ---- 下载路径：固定 80 MiB 判据 ----

    @Test fun offlineBudgetScalesWithTheHeapAndCoversTheIssuePage() {
        assertEquals(128 * mib, offlineBitmapBudgetBytes(256 * mib))
        assertEquals(256 * mib, offlineBitmapBudgetBytes(512 * mib))
        assertEquals(256 * mib, offlineBitmapBudgetBytes(8192 * mib))
        assertEquals(80 * mib, offlineBitmapBudgetBytes(128 * mib))
        assertEquals(80 * mib, offlineBitmapBudgetBytes(64 * mib))

        val pixels = 3000L * 3600
        val pixels4 = pixels * 4 // 43,200,000 B ≈ 41.2 MiB：解码后唯一一张整图
        val pixels8 = pixels * 8 // 86,400,000 B ≈ 82.4 MiB：旧判据 / 双位图估值
        assertTrue(pixels4 < 80 * mib)
        assertTrue(pixels8 > 80 * mib)                                // 旧固定判据必拒（82.4 > 80）
        assertTrue(pixels4 <= offlineBitmapBudgetBytes(128 * mib))    // 128 MiB 堆：流式路径可还原
        assertTrue(pixels8 > offlineBitmapBudgetBytes(128 * mib))     // 128 MiB 堆：非流式双图不放行
        assertTrue(pixels8 <= offlineBitmapBudgetBytes(256 * mib))    // 256 MiB 堆：双图也放行
    }
}
