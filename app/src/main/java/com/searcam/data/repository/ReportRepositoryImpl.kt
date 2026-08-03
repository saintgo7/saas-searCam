package com.searcam.data.repository

import com.searcam.data.local.converter.ScanReportJson
import com.searcam.data.local.dao.ReportDao
import com.searcam.data.local.entity.ScanReportEntity
import com.searcam.domain.model.RiskLevel
import com.searcam.domain.model.ScanMode
import com.searcam.domain.model.ScanReport
import com.searcam.domain.repository.ReportRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject

/**
 * ReportRepository 구현체
 *
 * Room DB를 통해 스캔 리포트를 CRUD 처리한다.
 *
 * 중첩 컬렉션(기기·발견사항·레이어 결과·의심 포인트)은
 * [ScanReportJson] 으로 직렬화해 TEXT 컬럼에 보존한다.
 */
class ReportRepositoryImpl @Inject constructor(
    private val reportDao: ReportDao
) : ReportRepository {

    override suspend fun saveReport(report: ScanReport): Result<Unit> {
        return try {
            val entity = report.toEntity()
            reportDao.insert(entity)
            Timber.d("리포트 저장 완료: id=${report.id}, score=${report.riskScore}")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "리포트 저장 실패: id=${report.id}")
            Result.failure(e)
        }
    }

    override suspend fun getReport(id: String): Result<ScanReport> {
        return try {
            val entity = reportDao.findById(id)
                ?: return Result.failure(NoSuchElementException("리포트를 찾을 수 없음: id=$id"))
            Result.success(entity.toDomain())
        } catch (e: Exception) {
            Timber.e(e, "리포트 조회 실패: id=$id")
            Result.failure(e)
        }
    }

    override fun observeReports(): Flow<List<ScanReport>> =
        reportDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun deleteReport(id: String): Result<Unit> {
        return try {
            val entity = reportDao.findById(id)
                ?: return Result.failure(NoSuchElementException("리포트를 찾을 수 없음: id=$id"))
            reportDao.delete(entity)
            Timber.d("리포트 삭제 완료: id=$id")
            Result.success(Unit)
        } catch (e: Exception) {
            Timber.e(e, "리포트 삭제 실패: id=$id")
            Result.failure(e)
        }
    }

    override suspend fun exportToPdf(report: ScanReport, outputPath: String): Result<String> {
        // TODO Phase 2: PDF 생성 로직 구현
        Timber.d("PDF 내보내기 (Phase 1 스텁): outputPath=$outputPath")
        return Result.failure(NotImplementedError("PDF 내보내기는 Phase 2에서 구현 예정"))
    }

    // ── Entity ↔ Domain 매핑 ──

    /**
     * ScanReport(Domain) → ScanReportEntity(Room) 변환
     *
     * 중첩 컬렉션은 [ScanReportJson] 이 JSON 문자열로 직렬화해 TEXT 컬럼에 담는다.
     */
    private fun ScanReport.toEntity(): ScanReportEntity = ScanReportEntity(
        id = id,
        mode = mode.name,
        startedAt = startedAt,
        completedAt = completedAt,
        riskScore = riskScore,
        riskLevel = riskLevel.name,
        devicesJson = ScanReportJson.devicesToJson(devices),
        findingsJson = ScanReportJson.findingsToJson(findings),
        layerResultsJson = ScanReportJson.layerResultsToJson(layerResults),
        retroPointsJson = ScanReportJson.retroPointsToJson(retroPoints),
        irPointsJson = ScanReportJson.irPointsToJson(irPoints),
        magneticReadingsJson = ScanReportJson.magneticReadingsToJson(magneticReadings),
        correctionFactor = correctionFactor,
        locationNote = locationNote
    )

    /**
     * ScanReportEntity(Room) → ScanReport(Domain) 변환
     *
     * enum 이름이 바뀌었거나 저장 값이 깨져도 조회 전체가 실패하지 않도록,
     * 열거형은 기본값으로 접고 컬렉션은 항목 단위로 건너뛴다([ScanReportJson]).
     */
    private fun ScanReportEntity.toDomain(): ScanReport = ScanReport(
        id = id,
        mode = runCatching { ScanMode.valueOf(mode) }.getOrDefault(ScanMode.QUICK),
        startedAt = startedAt,
        completedAt = completedAt,
        riskScore = riskScore,
        riskLevel = runCatching { RiskLevel.valueOf(riskLevel) }.getOrDefault(RiskLevel.SAFE),
        devices = ScanReportJson.devicesFromJson(devicesJson),
        findings = ScanReportJson.findingsFromJson(findingsJson),
        layerResults = ScanReportJson.layerResultsFromJson(layerResultsJson),
        correctionFactor = correctionFactor,
        locationNote = locationNote,
        retroPoints = ScanReportJson.retroPointsFromJson(retroPointsJson),
        irPoints = ScanReportJson.irPointsFromJson(irPointsJson),
        magneticReadings = ScanReportJson.magneticReadingsFromJson(magneticReadingsJson)
    )
}
