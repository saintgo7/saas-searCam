package com.searcam.domain.usecase

import com.searcam.domain.model.DeviceType
import com.searcam.domain.model.DiscoveryMethod
import com.searcam.domain.model.LayerResult
import com.searcam.domain.model.LayerType
import com.searcam.domain.model.NetworkDevice
import com.searcam.domain.model.RiskLevel
import com.searcam.domain.model.ScanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * CalculateRiskUseCase 단위 테스트
 *
 * 가중치 합산 + 보정 계수 로직을 검증한다.
 *
 * 점수 = [Σ(weight × score) ÷ Σ(weight)] × 보정계수, 실행된 계층만 합산한다.
 * 분모의 나눗셈(모드별 정규화)이 없으면 일부 계층만 도는 모드에서 그 계층의
 * 가중치가 곧 점수 상한이 된다.
 *
 * 보정 계수:
 *   양성 레이어 0개 → × 1.0
 *   양성 레이어 1개 → × 0.7
 *   양성 레이어 2개 → × 1.2
 *   양성 레이어 3개 → × 1.5
 */
class CalculateRiskUseCaseTest {

    private lateinit var useCase: CalculateRiskUseCase

    @Before
    fun setUp() {
        useCase = CalculateRiskUseCase()
    }

    // ──────────────────────────────────────────────
    // 빈 결과
    // ──────────────────────────────────────────────

    @Test
    fun `레이어 결과가 비어 있으면 0 반환`() {
        val result = useCase(emptyMap())
        assertEquals(0, result)
    }

    @Test
    fun `완료된 레이어가 없으면 0 반환`() {
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.FAILED, score = 80),
        )
        val result = useCase(layerResults)
        assertEquals(0, result)
    }

    // ──────────────────────────────────────────────
    // 보정 계수 테스트 (Wi-Fi 연결 기준)
    // ──────────────────────────────────────────────

    @Test
    fun `양성 레이어 없으면 보정 계수 1-0 적용`() {
        // Wi-Fi 완료 + score=0 → 양성 아님
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 0),
        )
        val result = useCase(layerResults)
        assertEquals(0, result) // 0 * 0.5 * 1.0 = 0
    }

    @Test
    fun `양성 레이어 1개이면 보정 계수 0-7 적용`() {
        // Wi-Fi score=100 → 양성 1개
        // weighted = (100 * 0.5) / 0.5 = 100   ← 실행된 계층의 가중치 합으로 정규화
        // corrected = 100 * 0.7 = 70
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertEquals(70, result)
    }

    @Test
    fun `양성 레이어 2개이면 보정 계수 1-2 적용`() {
        // Wi-Fi score=100, LENS score=100 → 양성 2개
        // weighted = (100 * 0.5 + 100 * 0.2) / 0.7 = 100
        // corrected = 100 * 1.2 = 120 → clamp(100)
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertEquals(100, result)
    }

    @Test
    fun `부분 양성이면 정규화 후에도 점수가 낮게 유지된다`() {
        // 4계층 전부 실행, Wi-Fi만 양성 → 정규화 분모는 1.0 이므로 희석이 유지된다.
        // weighted = (100*0.5 + 0*0.2 + 0*0.15 + 0*0.15) / 1.0 = 50
        // corrected = 50 * 0.7 = 35
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 0),
            LayerType.IR to makeLayerResult(LayerType.IR, ScanStatus.COMPLETED, score = 0),
            LayerType.MAGNETIC to makeLayerResult(LayerType.MAGNETIC, ScanStatus.COMPLETED, score = 0),
        )
        val result = useCase(layerResults)
        assertEquals(35, result)
    }

    @Test
    fun `양성 레이어 3개 이상이면 보정 계수 1-5 적용`() {
        // Wi-Fi=100, LENS=100, MAGNETIC=100 → 양성 3개
        // weighted = 100*0.5 + 100*0.2 + 100*0.15 = 85
        // corrected = 85 * 1.5 = 127.5 → clamp(100)
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
            LayerType.MAGNETIC to makeLayerResult(LayerType.MAGNETIC, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertEquals(100, result) // 클램핑
    }

    // ──────────────────────────────────────────────
    // Wi-Fi 미연결 가중치
    // ──────────────────────────────────────────────

    @Test
    fun `Wi-Fi 미연결 시 weightNoWifi 사용`() {
        // Wi-Fi 없음 → LENS.weightNoWifi = 0.45 사용
        // LENS score=100 양성 1개
        // weighted = (100 * 0.45) / 0.45 = 100
        // corrected = 100 * 0.7 = 70
        val layerResults = mapOf(
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertEquals(70, result)
    }

    @Test
    fun `Wi-Fi 미연결 시 가중치 0인 WIFI 계층만 완료되면 0 반환`() {
        // weightNoWifi 가 0.00 이라 분모가 0이 된다. 나눗셈으로 터지지 않고 0을 돌려줘야 한다.
        val layerResults = mapOf(
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.FAILED, score = 0),
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.SKIPPED, score = 0),
        )
        val result = useCase(layerResults)
        assertEquals(0, result)
    }

    // ──────────────────────────────────────────────
    // 모드별 정규화 — Quick Scan 등급 도달 가능성
    // ──────────────────────────────────────────────

    @Test
    fun `Quick Scan은 Wi-Fi 한 계층만으로도 CAUTION 등급에 도달할 수 있다`() {
        // 회귀 방지: 정규화 이전에는 100 * 0.5 * 0.7 = 35점이 구조적 상한이라
        // CAUTION 하한(41점)에 영원히 닿지 못했다.
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertTrue("Quick Scan 최대 점수가 CAUTION 하한(41) 이상이어야 함", result >= 41)
        assertEquals(RiskLevel.DANGER, RiskLevel.fromScore(result))
    }

    // ──────────────────────────────────────────────
    // 점수 클램핑
    // ──────────────────────────────────────────────

    @Test
    fun `최종 점수는 0~100 범위로 제한`() {
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
            LayerType.IR to makeLayerResult(LayerType.IR, ScanStatus.COMPLETED, score = 100),
            LayerType.MAGNETIC to makeLayerResult(LayerType.MAGNETIC, ScanStatus.COMPLETED, score = 100),
        )
        val result = useCase(layerResults)
        assertTrue("점수가 100 이하여야 함", result <= 100)
        assertTrue("점수가 0 이상이어야 함", result >= 0)
    }

    // ──────────────────────────────────────────────
    // invokeWithCorrection
    // ──────────────────────────────────────────────

    @Test
    fun `invokeWithCorrection은 빈 결과에서 (0, 1-0f) 반환`() {
        val (score, factor) = useCase.invokeWithCorrection(emptyMap())
        assertEquals(0, score)
        assertEquals(1.0f, factor, 0.001f)
    }

    @Test
    fun `invokeWithCorrection은 양성 1개에서 factor 0-7f 반환`() {
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
        )
        val (score, factor) = useCase.invokeWithCorrection(layerResults)
        assertEquals(70, score)
        assertEquals(0.7f, factor, 0.001f)
    }

    @Test
    fun `invokeWithCorrection은 양성 2개에서 factor 1-2f 반환`() {
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
        )
        val (_, factor) = useCase.invokeWithCorrection(layerResults)
        assertEquals(1.2f, factor, 0.001f)
    }

    @Test
    fun `invokeWithCorrection은 양성 3개에서 factor 1-5f 반환`() {
        val layerResults = mapOf(
            LayerType.WIFI to makeLayerResult(LayerType.WIFI, ScanStatus.COMPLETED, score = 100),
            LayerType.LENS to makeLayerResult(LayerType.LENS, ScanStatus.COMPLETED, score = 100),
            LayerType.MAGNETIC to makeLayerResult(LayerType.MAGNETIC, ScanStatus.COMPLETED, score = 100),
        )
        val (_, factor) = useCase.invokeWithCorrection(layerResults)
        assertEquals(1.5f, factor, 0.001f)
    }

    // ──────────────────────────────────────────────
    // 헬퍼
    // ──────────────────────────────────────────────

    private fun makeLayerResult(
        layerType: LayerType,
        status: ScanStatus,
        score: Int,
    ) = LayerResult(
        layerType = layerType,
        status = status,
        score = score,
        devices = emptyList(),
        durationMs = 0L,
        findings = emptyList(),
    )
}
