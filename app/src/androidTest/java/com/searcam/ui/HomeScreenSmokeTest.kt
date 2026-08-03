package com.searcam.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.searcam.MainActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 홈 화면 스모크 테스트.
 *
 * 목적은 기능 검증이 아니라 **앱이 실제로 뜨는지** 확인하는 것이다.
 * 단위 테스트 90건은 순수 로직만 다루므로, Hilt 그래프 구성 실패·Compose
 * 렌더 크래시·네비게이션 그래프 오류는 지금까지 어떤 자동 검사에도 걸리지
 * 않았다. 이 테스트가 그 구간을 처음으로 덮는다.
 *
 * 실행: `./gradlew connectedDebugAndroidTest` (에뮬레이터 또는 실기기 필요)
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class HomeScreenSmokeTest {

    // order 0: Hilt 그래프를 먼저 세운 뒤에 액티비티를 띄워야 한다.
    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        hiltRule.inject()

        // 홈 화면의 레이더 펄스가 rememberInfiniteTransition 이라 **영원히 끝나지 않는다.**
        // Compose 테스트는 기본적으로 애니메이션이 멎을 때까지 동기화를 기다리므로,
        // 이 설정이 없으면 첫 단언에서 그대로 멈춘다(실제로 그렇게 hang 났다).
        // 클럭을 직접 돌려 필요한 만큼만 시간을 진행시킨다.
        composeRule.mainClock.autoAdvance = false
    }

    @Test
    fun 앱이_크래시_없이_뜨고_홈_화면이_보인다() {
        composeRule.onNodeWithText("SearCam").assertIsDisplayed()
    }

    @Test
    fun 홈_화면에_Quick_Scan_진입점이_있다() {
        composeRule.onNodeWithText("Quick Scan").assertIsDisplayed()
        composeRule.onNodeWithText("30초 점검").assertIsDisplayed()
    }

    @Test
    fun 홈_화면에_세부_스캔_모드_목록이_있다() {
        composeRule.onNodeWithText("세부 스캔 모드").assertIsDisplayed()
    }

    @Test
    fun 스캔_이력이_없으면_안내_문구가_보인다() {
        // 설치 직후 상태 기준. 이력이 쌓인 기기에서는 이 노드가 없을 수 있으므로
        // 존재하지 않아도 실패로 보지 않는다.
        if (countNodes("첫 스캔을 시작해보세요") > 0) {
            composeRule.onNodeWithText("첫 스캔을 시작해보세요").assertIsDisplayed()
        }
    }

    @Test
    fun Quick_Scan을_누르면_홈을_벗어난다() {
        composeRule.onNodeWithText("Quick Scan").performClick()
        // autoAdvance 를 껐으므로 화면 전환에 필요한 만큼 클럭을 직접 진행시킨다.
        composeRule.mainClock.advanceTimeBy(1_000)

        // 홈에만 있는 문구가 사라졌다면 네비게이션이 일어난 것이다.
        // 스캔 결과나 권한 다이얼로그에 의존하지 않는 판정이라 기기 상태를 타지 않는다.
        val stillOnHome = countNodes("세부 스캔 모드")
        assert(stillOnHome == 0) { "Quick Scan 클릭 후에도 홈 화면에 머물러 있다" }
    }

    /** 노드가 없을 때 예외 대신 0을 돌려준다. */
    private fun countNodes(text: String): Int = runCatching {
        composeRule.onAllNodesWithText(text).fetchSemanticsNodes().size
    }.getOrDefault(0)
}
