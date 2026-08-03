package com.searcam.data.local.converter

import com.searcam.domain.model.DeviceType
import com.searcam.domain.model.DiscoveryMethod
import com.searcam.domain.model.EmfLevel
import com.searcam.domain.model.Finding
import com.searcam.domain.model.FindingType
import com.searcam.domain.model.IrColor
import com.searcam.domain.model.IrPoint
import com.searcam.domain.model.LayerResult
import com.searcam.domain.model.LayerType
import com.searcam.domain.model.MagneticReading
import com.searcam.domain.model.NetworkDevice
import com.searcam.domain.model.RetroreflectionPoint
import com.searcam.domain.model.ScanStatus
import com.searcam.domain.model.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ScanReportJson 직렬화 왕복 테스트
 *
 * 이 변환기가 생기기 전에는 리포트를 저장해도 기기·발견사항·레이어 결과가
 * 전부 버려져, 저장된 리포트를 다시 열면 상세가 비어 있었다.
 * 여기서는 **저장 → 복원 후 값이 그대로인지**와, 저장 값이 깨졌을 때
 * 조회 전체가 실패하지 않는지를 검증한다.
 */
class ScanReportJsonTest {

    // ── 왕복(round-trip) ──

    @Test
    fun `기기 목록은 왕복 후 모든 필드가 보존된다`() {
        val original = listOf(
            NetworkDevice(
                ip = "192.168.0.42",
                mac = "AA:BB:CC:DD:EE:FF",
                hostname = "ipcam-livingroom",
                vendor = "Hangzhou Hikvision",
                deviceType = DeviceType.IP_CAMERA,
                openPorts = listOf(554, 8080),
                services = listOf("_rtsp._tcp", "_http._tcp"),
                riskScore = 85,
                isCamera = true,
                discoveryMethod = DiscoveryMethod.MDNS,
                discoveredAt = 1_722_000_000_000L,
            ),
        )

        val restored = ScanReportJson.devicesFromJson(ScanReportJson.devicesToJson(original))

        assertEquals(original, restored)
    }

    @Test
    fun `hostname과 vendor가 null이어도 왕복된다`() {
        val original = listOf(
            NetworkDevice(
                ip = "192.168.0.7",
                mac = "11:22:33:44:55:66",
                hostname = null,
                vendor = null,
                deviceType = DeviceType.UNKNOWN,
                openPorts = emptyList(),
                services = emptyList(),
                riskScore = 0,
                isCamera = false,
                discoveryMethod = DiscoveryMethod.ARP,
                discoveredAt = 1L,
            ),
        )

        val restored = ScanReportJson.devicesFromJson(ScanReportJson.devicesToJson(original))

        assertEquals(original, restored)
        assertEquals(null, restored.first().hostname)
        assertEquals(null, restored.first().vendor)
    }

    @Test
    fun `발견사항은 왕복 후 보존된다`() {
        val original = listOf(
            Finding(
                id = "f-1",
                type = FindingType.RTSP_PORT_OPEN,
                severity = Severity.HIGH,
                description = "554 포트가 열려 있음",
                evidence = "192.168.0.42:554",
                contributionScore = 30,
            ),
        )

        val restored = ScanReportJson.findingsFromJson(ScanReportJson.findingsToJson(original))

        assertEquals(original, restored)
    }

    @Test
    fun `역반사 포인트는 왕복 후 실수값이 보존된다`() {
        val original = listOf(
            RetroreflectionPoint(
                x = 120,
                y = 340,
                radius = 12.5f,
                brightness = 247.75f,
                circularity = 0.87f,
                isStable = true,
                flashDependency = true,
                riskScore = 70,
                detectedAt = 1_722_000_000_000L,
            ),
        )

        val restored = ScanReportJson.retroPointsFromJson(ScanReportJson.retroPointsToJson(original))

        assertEquals(original, restored)
    }

    @Test
    fun `IR 포인트는 왕복 후 보존된다`() {
        val original = listOf(
            IrPoint(
                x = 55,
                y = 66,
                intensity = 233.5f,
                timestamp = 1_722_000_000_000L,
                isStable = true,
                color = IrColor.PURPLE,
                riskScore = 60,
            ),
        )

        val restored = ScanReportJson.irPointsFromJson(ScanReportJson.irPointsToJson(original))

        assertEquals(original, restored)
    }

    @Test
    fun `자기장 측정은 왕복 후 보존된다`() {
        val original = listOf(
            MagneticReading(
                timestamp = 1_722_000_000_000L,
                x = 12.5f,
                y = -3.25f,
                z = 44.0f,
                magnitude = 46.1f,
                delta = 18.5f,
                level = EmfLevel.CAUTION,
            ),
        )

        val restored = ScanReportJson.magneticReadingsFromJson(
            ScanReportJson.magneticReadingsToJson(original),
        )

        assertEquals(original, restored)
    }

    @Test
    fun `레이어 결과 맵은 중첩 컬렉션까지 왕복된다`() {
        val device = NetworkDevice(
            ip = "192.168.0.42",
            mac = "AA:BB:CC:DD:EE:FF",
            hostname = "cam",
            vendor = "ACME",
            deviceType = DeviceType.IP_CAMERA,
            openPorts = listOf(554),
            services = listOf("_rtsp._tcp"),
            riskScore = 85,
            isCamera = true,
            discoveryMethod = DiscoveryMethod.PORT_SCAN,
            discoveredAt = 1L,
        )
        val finding = Finding(
            id = "f-1",
            type = FindingType.LENS_DETECTED,
            severity = Severity.CRITICAL,
            description = "렌즈 반사 감지",
            evidence = "circularity=0.9",
            contributionScore = 40,
        )
        val original = mapOf(
            LayerType.WIFI to LayerResult(
                layerType = LayerType.WIFI,
                status = ScanStatus.COMPLETED,
                score = 80,
                devices = listOf(device),
                durationMs = 12_345L,
                findings = listOf(finding),
            ),
            LayerType.MAGNETIC to LayerResult(
                layerType = LayerType.MAGNETIC,
                status = ScanStatus.SKIPPED,
                score = 0,
                devices = emptyList(),
                durationMs = 0L,
                findings = emptyList(),
                magneticReadings = listOf(
                    MagneticReading(1L, 1f, 2f, 3f, 3.7f, 0.5f, EmfLevel.NORMAL),
                ),
            ),
        )

        val restored = ScanReportJson.layerResultsFromJson(
            ScanReportJson.layerResultsToJson(original),
        )

        assertEquals(original, restored)
        assertEquals(1, restored[LayerType.WIFI]?.devices?.size)
        assertEquals(1, restored[LayerType.MAGNETIC]?.magneticReadings?.size)
    }

    @Test
    fun `빈 컬렉션도 왕복된다`() {
        assertEquals(emptyList<NetworkDevice>(), ScanReportJson.devicesFromJson(ScanReportJson.devicesToJson(emptyList())))
        assertEquals(emptyList<Finding>(), ScanReportJson.findingsFromJson(ScanReportJson.findingsToJson(emptyList())))
        assertEquals(emptyMap<LayerType, LayerResult>(), ScanReportJson.layerResultsFromJson(ScanReportJson.layerResultsToJson(emptyMap())))
    }

    // ── 깨진 입력 방어 ──

    @Test
    fun `null이나 빈 문자열은 빈 컬렉션으로 복원된다`() {
        assertTrue(ScanReportJson.devicesFromJson(null).isEmpty())
        assertTrue(ScanReportJson.devicesFromJson("").isEmpty())
        assertTrue(ScanReportJson.findingsFromJson("   ").isEmpty())
        assertTrue(ScanReportJson.layerResultsFromJson(null).isEmpty())
    }

    @Test
    fun `JSON이 깨져 있어도 예외를 던지지 않는다`() {
        assertTrue(ScanReportJson.devicesFromJson("{not json").isEmpty())
        assertTrue(ScanReportJson.retroPointsFromJson("<<<>>>").isEmpty())
        assertTrue(ScanReportJson.layerResultsFromJson("[1,2,3]").isEmpty())
    }

    @Test
    fun `모르는 enum 이름은 기본값으로 접히고 나머지 필드는 살아남는다`() {
        // 저장 후 enum 상수가 이름을 바꿔도 그 리포트 전체가 사라지면 안 된다.
        val json = """
            [{"ip":"192.168.0.9","mac":"AA","deviceType":"WAS_REMOVED",
              "discoveryMethod":"ALSO_GONE","riskScore":42,"isCamera":true}]
        """.trimIndent()

        val restored = ScanReportJson.devicesFromJson(json)

        assertEquals(1, restored.size)
        assertEquals("192.168.0.9", restored.first().ip)
        assertEquals(42, restored.first().riskScore)
        assertEquals(DeviceType.UNKNOWN, restored.first().deviceType)
        assertEquals(DiscoveryMethod.ARP, restored.first().discoveryMethod)
    }

    @Test
    fun `배열 안에 깨진 항목이 섞여 있으면 그 항목만 건너뛴다`() {
        val json = """[{"ip":"192.168.0.1","mac":"AA"}, 12345, {"ip":"192.168.0.2","mac":"BB"}]"""

        val restored = ScanReportJson.devicesFromJson(json)

        assertEquals(2, restored.size)
        assertEquals(listOf("192.168.0.1", "192.168.0.2"), restored.map { it.ip })
    }

    @Test
    fun `모르는 레이어 키는 무시하고 아는 키만 복원한다`() {
        val json = """
            {"WIFI":{"status":"COMPLETED","score":50,"durationMs":10},
             "TELEPATHY":{"status":"COMPLETED","score":99}}
        """.trimIndent()

        val restored = ScanReportJson.layerResultsFromJson(json)

        assertEquals(setOf(LayerType.WIFI), restored.keys)
        assertEquals(50, restored[LayerType.WIFI]?.score)
    }
}
