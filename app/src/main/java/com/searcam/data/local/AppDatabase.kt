package com.searcam.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.searcam.data.local.converter.SearCamTypeConverters
import com.searcam.data.local.dao.ChecklistDao
import com.searcam.data.local.dao.DeviceDao
import com.searcam.data.local.dao.ReportDao
import com.searcam.data.local.entity.ChecklistEntity
import com.searcam.data.local.entity.DeviceEntity
import com.searcam.data.local.entity.RiskPointEntity
import com.searcam.data.local.entity.ScanReportEntity

/**
 * SearCam Room 데이터베이스
 *
 * 앱 전역에서 사용하는 단일 SQLite 데이터베이스.
 * DatabaseModule에서 싱글톤으로 제공된다.
 *
 * 버전 관리:
 * - 스키마를 변경할 때마다 version을 올리고 Migration을 추가해야 한다.
 * - 개발 중에는 fallbackToDestructiveMigration()으로 자동 재생성.
 * - 프로덕션 릴리즈 전에 Migration 전략으로 교체 필요.
 *
 * @property version 데이터베이스 스키마 버전 (변경 시 반드시 증가)
 * @property entities Room이 관리할 Entity 클래스 목록
 * @property exportSchema 스키마를 schemas/ 디렉토리에 저장 (버전 관리 추적용)
 */
@Database(
    entities = [
        ScanReportEntity::class,
        DeviceEntity::class,
        ChecklistEntity::class,
        RiskPointEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(SearCamTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    /** 스캔 리포트 DAO */
    abstract fun reportDao(): ReportDao

    /** 네트워크 기기 DAO */
    abstract fun deviceDao(): DeviceDao

    /** 체크리스트 DAO */
    abstract fun checklistDao(): ChecklistDao

    companion object {

        /**
         * v1 → v2: 스캔 리포트의 상세 내역을 실제로 보존하도록 컬럼을 넓힌다.
         *
         * v1은 점수·등급만 저장하고 레이어 결과·의심 포인트·보정계수를 버렸기 때문에,
         * 저장된 리포트를 다시 열면 상세가 전부 비어 있었다. 다섯 컬럼을 추가해
         * [com.searcam.data.local.converter.ScanReportJson] 이 직렬화한 값을 담는다.
         *
         * 기존 행은 기본값(빈 배열/객체, 보정계수 1.0)으로 채워진다. v1 시점에는
         * 애초에 상세가 저장된 적이 없으므로 손실되는 정보가 없다.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE scan_reports ADD COLUMN layer_results_json TEXT NOT NULL DEFAULT '{}'",
                )
                db.execSQL(
                    "ALTER TABLE scan_reports ADD COLUMN retro_points_json TEXT NOT NULL DEFAULT '[]'",
                )
                db.execSQL(
                    "ALTER TABLE scan_reports ADD COLUMN ir_points_json TEXT NOT NULL DEFAULT '[]'",
                )
                db.execSQL(
                    "ALTER TABLE scan_reports ADD COLUMN magnetic_readings_json TEXT NOT NULL DEFAULT '[]'",
                )
                db.execSQL(
                    "ALTER TABLE scan_reports ADD COLUMN correction_factor REAL NOT NULL DEFAULT 1.0",
                )
            }
        }
    }
}
