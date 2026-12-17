package dev.jmx.client

import dev.jmx.client.core.runtime.WeightedResourceGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore

/** Process-wide, not per-screen: speculative images cannot fill the host's five asynchronous slots. */
internal object ImageWorkBudgets {
    private const val MIB = 1024L * 1024L
    const val MAX_ENCODED_BYTES = 16L * MIB
    val prefetch = Semaphore(2)
    val decoderSlots = Semaphore(2)
    val decodeDispatcher = Dispatchers.Default.limitedParallelism(2)
    val decodeMemory = WeightedResourceGate(readerDecodeBudgetBytes(Runtime.getRuntime().maxMemory()))
}

private const val RESERVATION_MIB = 1024L * 1024L

/**
 * 进程级解码内存预算：取堆上限的一半，夹在 32–256 MiB。
 *
 * 旧值 `maxMemory / 4`（上限 128 MiB）在 256 MiB 堆的手机上只剩 64 MiB：
 * 3000×3600 的混淆页一旦落在 14/16 段，段边界对不齐 2 倍采样，只能按原分辨率解，
 * 双位图估值约 93 MiB 就会被这里直接拒掉（issue #33「图片过大，超过本机解码预算」）。
 * 预算是「同时在途的估值之和」，不是硬分配；一张双位图请求的峰值由它自己的
 * reservation 决定，翻倍只是让单张大页有机会进入排队，并不会让并发数变大。
 */
internal fun readerDecodeBudgetBytes(maxMemory: Long): Long =
    ((maxMemory / 2).coerceIn(32L * RESERVATION_MIB, 256L * RESERVATION_MIB))

/** Conservative two-ARGB-bitmap + encoded + scratch estimate, before any pixel allocation. */
internal fun readerDecodeReservation(width: Int, height: Int, sample: Int, encodedBytes: Int): Long {
    require(width in 1..131_072 && height in 1..131_072 && sample > 0 && encodedBytes >= 0) { "图片尺寸无效" }
    val decodedWidth = (width.toLong() + sample - 1) / sample
    val decodedHeight = (height.toLong() + sample - 1) / sample
    return decodedWidth * decodedHeight * 8L + encodedBytes + 8L * 1024 * 1024
}

/**
 * 原地还原（[readerRowPermutation]）的峰值估值：只有一张 ARGB 位图，没有第二份整图，
 * 外加编码字节、行缓冲（width×4 字节）与解码器/内存缓存的余量。
 * 只为放不进双位图预算的大页兜底；正常页仍走双位图的 canvas 还原。
 */
internal fun readerInPlaceDecodeReservation(width: Int, height: Int, sample: Int, encodedBytes: Int): Long {
    require(width in 1..131_072 && height in 1..131_072 && sample > 0 && encodedBytes >= 0) { "图片尺寸无效" }
    val decodedWidth = (width.toLong() + sample - 1) / sample
    val decodedHeight = (height.toLong() + sample - 1) / sample
    return decodedWidth * decodedHeight * 4L + encodedBytes + 8L * RESERVATION_MIB
}
