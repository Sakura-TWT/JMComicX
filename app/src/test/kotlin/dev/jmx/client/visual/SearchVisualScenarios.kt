package dev.jmx.client

import android.app.Application
import android.content.Context
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.mockito.Answers
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * 输入即搜范式下的视觉场景：查询写入外置 TextFieldState 后防抖自动搜索，
 * 不再有显式提交按钮/IME 提交/输入模式切换。历史面板交互与旧版一致。
 */
abstract class SearchVisualScenarios : VisualHarness() {
    private fun searchFixture(action: (AtomicInteger, AtomicReference<TextFieldState>) -> Unit) {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("jmx_search_history", Context.MODE_PRIVATE).edit()
            .putString("queries", JSONArray(VisualFixtures.history).toString())
            .putBoolean("legacy_history_migrated", true).commit()
        val calls = AtomicInteger()
        val queryStateRef = AtomicReference<TextFieldState>()
        val settings = Mockito.withSettings().defaultAnswer { call ->
            if (call.method.name == "search") {
                calls.incrementAndGet()
                VisualFixtures.page
            } else Answers.RETURNS_DEFAULTS.answer(call)
        }
        Mockito.mockConstruction(ComicSearchRepository::class.java, settings) { _, _ -> }.use {
            val home = Mockito.mock(HomeRepository::class.java)
            render {
                val queryState = rememberTextFieldState()
                SideEffect { queryStateRef.set(queryState) }
                ComicSearchOverlayContent(
                    queryState = queryState,
                    gridState = rememberLazyGridState(),
                    homeRepository = home,
                    manageSystemBar = false,
                    liftedAlbumId = null,
                    onAlbumSelected = { _, _ -> },
                )
            }
            action(calls, queryStateRef)
        }
    }

    @Test fun historyManagementFrames() = searchFixture { _, _ ->
        capture("history-management", "00-start")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(VisualFixtures.history.first()).performTouchInput { longClick() }
        compose.mainClock.advanceTimeBy(32)
        capture("history-management", "01-enter-32ms", "32ms after long-press; Android gesture injected by Compose test API")
        compose.mainClock.advanceTimeBy(96)
        capture("history-management", "02-enter-128ms")
        compose.mainClock.advanceTimeBy(240)
        compose.onNodeWithText("6 条记录 · 管理中").assertExists()
        capture("history-management", "03-management-settled")
        compose.onNodeWithText("完成").performClick()
        compose.mainClock.advanceTimeBy(64)
        capture("history-management", "04-exit-64ms")
        compose.mainClock.advanceTimeBy(240)
        compose.onNodeWithText("6 条记录").assertExists()
        capture("history-management", "05-end")
        compose.mainClock.advanceTimeBy(1000)
        capture("history-management", "06-end-plus-1000ms", "Extra settling frame to distinguish transient exit measurement from persistent row/card spacing")
        compose.mainClock.autoAdvance = true
    }

    @Test fun historySubmission() = searchFixture { calls, _ ->
        capture("history-submit", "00-input")
        compose.onNodeWithText(VisualFixtures.history.first()).performClick()
        checkSubmission("history-submit", calls)
    }

    @Test fun liveTypingSubmission() = searchFixture { calls, queryStateRef ->
        capture("typing-submit", "00-input")
        compose.runOnUiThread { queryStateRef.get().setTextAndPlaceCursorAtEnd("本地测试") }
        checkSubmission("typing-submit", calls)
    }

    private fun checkSubmission(scenario: String, calls: AtomicInteger) {
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        capture(scenario, "01-submitted-1000ms")
        observation(
            scenario,
            "After 1000ms virtual Compose time: live-search debounce fired; fixture search repository calls=${calls.get()}. No real API traffic.",
        )
        check(calls.get() == 1) { "Live search must reach deterministic fixture repository exactly once" }
        compose.onNodeWithText(VisualFixtures.albums.first().name).assertExists()
        capture(scenario, "02-results")
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h873dp-notnight-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SearchVisualLightTest : SearchVisualScenarios() { override val dark = false }

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w393dp-h873dp-night-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class SearchVisualDarkTest : SearchVisualScenarios() { override val dark = true }
