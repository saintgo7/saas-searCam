package com.searcam.domain.usecase

import javax.inject.Inject

import com.searcam.domain.model.LayerResult
import com.searcam.domain.model.LayerType
import com.searcam.domain.model.ScanStatus
import kotlin.math.roundToInt

/**
 * 교차 검증 기반 위험도 산출 UseCase
 *
 * 3개 레이어 결과를 가중치 합산한 뒤 보정 계수를 적용하여
 * 최종 위험도 점수(0~100)를 반환한다.
 *
 * 알고리즘:
 *   1. Wi-Fi 연결 여부에 따라 가중치를 동적 조정
 *   2. weighted = Σ(layer.weight × layer.score) ÷ Σ(layer.weight)  ← **실행된 레이어만**
 *   3. 양성(score > 0) 레이어 수에 따른 보정 계수 적용
 *      - 1개: × 0.7  (단일 레이어만으로 확신 불가)
 *      - 2개: × 1.2  (복수 레이어 교차 확인)
 *      - 3개: × 1.5  (전 레이어 양성 — 고위험)
 *   4. 최종 점수 = clamp(weighted × correction, 0, 100)
 *
 * **2단계의 나눗셈(모드별 정규화)이 핵심이다.** 가중치는 4계층을 전부 돌린
 * Full Scan 기준으로 합이 1.0이 되게 잡혀 있다. 나누지 않으면 일부 계층만 도는
 * 모드에서 만점을 받아도 그 계층의 가중치가 상한이 되어 버린다.
 *
 * 실제로 Wi-Fi 한 계층만 도는 Quick Scan은 이 나눗셈이 없을 때
 * `100 × 0.50 × 0.7 = 35점` 이 구조적 상한이었고, 등급표상 CAUTION(41점)에
 * **영원히 도달할 수 없었다.** 30초 스크리닝이 대표 기능인데 경고를 띄울 수 없는
 * 상태였던 것이다. 실행된 계층의 가중치 합으로 나누면 그 계층들만으로 100점
 * 만점을 재구성하므로, Quick Scan도 최대 70점(DANGER)까지 낼 수 있다.
 */
class CalculateRiskUseCase @Inject constructor() {

    /**
     * 레이어별 결과 Map을 받아 종합 위험도 점수(0~100)를 반환한다.
     *
     * @param layerResults 레이어 유형 → LayerResult 매핑
     * @return 교차 검증 후 보정이 적용된 최종 위험도 점수 (0~100)
     */
    operator fun invoke(layerResults: Map<LayerType, LayerResult>): Int =
        invokeWithCorrection(layerResults).first

    /**
     * 최종 점수와 함께 보정 계수도 반환하는 확장 버전
     *
     * ScanReport.correctionFactor 필드 저장 시 사용한다.
     *
     * @param layerResults 레이어 유형 → LayerResult 매핑
     * @return Pair(finalScore, correctionFactor)
     */
    fun invokeWithCorrection(layerResults: Map<LayerType, LayerResult>): Pair<Int, Float> {
        val completedLayers = layerResults.values.filter { it.status == ScanStatus.COMPLETED }

        if (completedLayers.isEmpty()) return Pair(0, 1.0f)

        val isWifiAvailable = layerResults[LayerType.WIFI]?.status == ScanStatus.COMPLETED

        fun weightOf(layerResult: LayerResult): Double =
            if (isWifiAvailable) {
                layerResult.layerType.weight.toDouble()
            } else {
                layerResult.layerType.weightNoWifi.toDouble()
            }

        // 실행된 계층의 가중치 합. Full Scan 전 계층이면 1.0, Quick Scan(Wi-Fi만)이면 0.5.
        val weightSum = completedLayers.sumOf(::weightOf)

        // 가중치가 전부 0인 조합(예: Wi-Fi 미연결인데 WIFI 계층만 완료)은 점수를 낼 수 없다.
        if (weightSum <= 0.0) return Pair(0, 1.0f)

        // 실행된 계층만으로 100점 만점을 재구성한다(모드별 정규화).
        val weightedScore = completedLayers.sumOf { weightOf(it) * it.score } / weightSum

        val positiveCount = completedLayers.count { it.isPositive }

        val correctionFactor = when (positiveCount) {
            0 -> 1.0f
            1 -> CORRECTION_SINGLE
            2 -> CORRECTION_DOUBLE
            else -> CORRECTION_ALL
        }

        val finalScore = (weightedScore * correctionFactor).roundToInt().coerceIn(0, 100)
        return Pair(finalScore, correctionFactor)
    }

    companion object {
        /** 양성 레이어 1개 — 신뢰도 하향 보정 */
        private const val CORRECTION_SINGLE = 0.7f

        /** 양성 레이어 2개 — 교차 확인 가중 보정 */
        private const val CORRECTION_DOUBLE = 1.2f

        /** 양성 레이어 3개 이상 — 전 레이어 양성 가중 보정 */
        private const val CORRECTION_ALL = 1.5f
    }
}
