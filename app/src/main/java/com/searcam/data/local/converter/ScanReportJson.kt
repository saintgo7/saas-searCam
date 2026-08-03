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
import org.json.JSONArray
import org.json.JSONObject

/**
 * ScanReport의 중첩 컬렉션을 Room TEXT 컬럼에 담기 위한 JSON 직렬화기.
 *
 * Room TypeConverter는 단순 타입만 다루므로, 기기·발견사항·레이어 결과처럼
 * 중첩 구조를 가진 값은 여기서 JSON 문자열로 바꾼다.
 *
 * 설계 원칙:
 * - **도메인 모델을 건드리지 않는다.** 직렬화 애너테이션 대신 data 레이어에서
 *   필드를 직접 읽고 쓴다(Clean Architecture 단방향 의존 유지).
 * - **역직렬화는 절대 예외를 던지지 않는다.** 저장 포맷이 바뀌거나 값이 깨져도
 *   리포트 조회 전체가 실패하면 안 되므로, 항목 단위로 건너뛴다.
 * - `org.json` 사용 — `ScanReportUploader` 와 같은 방식이며 추가 의존성이 없다.
 *   (JVM 단위 테스트에서는 `testImplementation("org.json:json")` 이 실제 구현을 제공한다.)
 */
object ScanReportJson {

    // ── NetworkDevice ──

    fun devicesToJson(devices: List<NetworkDevice>): String =
        JSONArray().apply {
            devices.forEach { d ->
                put(
                    JSONObject().apply {
                        put("ip", d.ip)
                        put("mac", d.mac)
                        put("hostname", d.hostname ?: JSONObject.NULL)
                        put("vendor", d.vendor ?: JSONObject.NULL)
                        put("deviceType", d.deviceType.name)
                        put("openPorts", JSONArray(d.openPorts))
                        put("services", JSONArray(d.services))
                        put("riskScore", d.riskScore)
                        put("isCamera", d.isCamera)
                        put("discoveryMethod", d.discoveryMethod.name)
                        put("discoveredAt", d.discoveredAt)
                    },
                )
            }
        }.toString()

    fun devicesFromJson(json: String?): List<NetworkDevice> =
        mapArray(json) { o ->
            NetworkDevice(
                ip = o.optString("ip"),
                mac = o.optString("mac"),
                hostname = o.optStringOrNull("hostname"),
                vendor = o.optStringOrNull("vendor"),
                deviceType = enumOf(o.optString("deviceType"), DeviceType.UNKNOWN),
                openPorts = o.optIntList("openPorts"),
                services = o.optStringList("services"),
                riskScore = o.optInt("riskScore"),
                isCamera = o.optBoolean("isCamera"),
                discoveryMethod = enumOf(o.optString("discoveryMethod"), DiscoveryMethod.ARP),
                discoveredAt = o.optLong("discoveredAt"),
            )
        }

    // ── Finding ──

    fun findingsToJson(findings: List<Finding>): String =
        JSONArray().apply {
            findings.forEach { f ->
                put(
                    JSONObject().apply {
                        put("id", f.id)
                        put("type", f.type.name)
                        put("severity", f.severity.name)
                        put("description", f.description)
                        put("evidence", f.evidence)
                        put("contributionScore", f.contributionScore)
                    },
                )
            }
        }.toString()

    fun findingsFromJson(json: String?): List<Finding> =
        mapArray(json) { o ->
            Finding(
                id = o.optString("id"),
                type = enumOf(o.optString("type"), FindingType.SUSPICIOUS_DEVICE),
                severity = enumOf(o.optString("severity"), Severity.INFO),
                description = o.optString("description"),
                evidence = o.optString("evidence"),
                contributionScore = o.optInt("contributionScore"),
            )
        }

    // ── RetroreflectionPoint ──

    fun retroPointsToJson(points: List<RetroreflectionPoint>): String =
        JSONArray().apply {
            points.forEach { p ->
                put(
                    JSONObject().apply {
                        put("x", p.x)
                        put("y", p.y)
                        put("radius", p.radius.toDouble())
                        put("brightness", p.brightness.toDouble())
                        put("circularity", p.circularity.toDouble())
                        put("isStable", p.isStable)
                        put("flashDependency", p.flashDependency)
                        put("riskScore", p.riskScore)
                        put("detectedAt", p.detectedAt)
                    },
                )
            }
        }.toString()

    fun retroPointsFromJson(json: String?): List<RetroreflectionPoint> =
        mapArray(json) { o ->
            RetroreflectionPoint(
                x = o.optInt("x"),
                y = o.optInt("y"),
                radius = o.optFloat("radius"),
                brightness = o.optFloat("brightness"),
                circularity = o.optFloat("circularity"),
                isStable = o.optBoolean("isStable"),
                flashDependency = o.optBoolean("flashDependency"),
                riskScore = o.optInt("riskScore"),
                detectedAt = o.optLong("detectedAt"),
            )
        }

    // ── IrPoint ──

    fun irPointsToJson(points: List<IrPoint>): String =
        JSONArray().apply {
            points.forEach { p ->
                put(
                    JSONObject().apply {
                        put("x", p.x)
                        put("y", p.y)
                        put("intensity", p.intensity.toDouble())
                        put("timestamp", p.timestamp)
                        put("isStable", p.isStable)
                        put("color", p.color.name)
                        put("riskScore", p.riskScore)
                    },
                )
            }
        }.toString()

    fun irPointsFromJson(json: String?): List<IrPoint> =
        mapArray(json) { o ->
            IrPoint(
                x = o.optInt("x"),
                y = o.optInt("y"),
                intensity = o.optFloat("intensity"),
                timestamp = o.optLong("timestamp"),
                isStable = o.optBoolean("isStable"),
                color = enumOf(o.optString("color"), IrColor.PURPLE),
                riskScore = o.optInt("riskScore"),
            )
        }

    // ── MagneticReading ──

    fun magneticReadingsToJson(readings: List<MagneticReading>): String =
        JSONArray().apply {
            readings.forEach { r ->
                put(
                    JSONObject().apply {
                        put("timestamp", r.timestamp)
                        put("x", r.x.toDouble())
                        put("y", r.y.toDouble())
                        put("z", r.z.toDouble())
                        put("magnitude", r.magnitude.toDouble())
                        put("delta", r.delta.toDouble())
                        put("level", r.level.name)
                    },
                )
            }
        }.toString()

    fun magneticReadingsFromJson(json: String?): List<MagneticReading> =
        mapArray(json) { o ->
            MagneticReading(
                timestamp = o.optLong("timestamp"),
                x = o.optFloat("x"),
                y = o.optFloat("y"),
                z = o.optFloat("z"),
                magnitude = o.optFloat("magnitude"),
                delta = o.optFloat("delta"),
                level = enumOf(o.optString("level"), EmfLevel.NORMAL),
            )
        }

    // ── Map<LayerType, LayerResult> ──

    fun layerResultsToJson(results: Map<LayerType, LayerResult>): String =
        JSONObject().apply {
            results.forEach { (type, r) ->
                put(
                    type.name,
                    JSONObject().apply {
                        put("layerType", r.layerType.name)
                        put("status", r.status.name)
                        put("score", r.score)
                        put("durationMs", r.durationMs)
                        put("devices", JSONArray(devicesToJson(r.devices)))
                        put("findings", JSONArray(findingsToJson(r.findings)))
                        put("retroPoints", JSONArray(retroPointsToJson(r.retroPoints)))
                        put("irPoints", JSONArray(irPointsToJson(r.irPoints)))
                        put("magneticReadings", JSONArray(magneticReadingsToJson(r.magneticReadings)))
                    },
                )
            }
        }.toString()

    fun layerResultsFromJson(json: String?): Map<LayerType, LayerResult> {
        if (json.isNullOrBlank()) return emptyMap()

        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<LayerType, LayerResult>()

        root.keys().forEach { key ->
            val type = runCatching { LayerType.valueOf(key) }.getOrNull() ?: return@forEach
            val o = root.optJSONObject(key) ?: return@forEach

            result[type] = LayerResult(
                layerType = enumOf(o.optString("layerType"), type),
                status = enumOf(o.optString("status"), ScanStatus.PENDING),
                score = o.optInt("score"),
                devices = devicesFromJson(o.optJSONArray("devices")?.toString()),
                durationMs = o.optLong("durationMs"),
                findings = findingsFromJson(o.optJSONArray("findings")?.toString()),
                retroPoints = retroPointsFromJson(o.optJSONArray("retroPoints")?.toString()),
                irPoints = irPointsFromJson(o.optJSONArray("irPoints")?.toString()),
                magneticReadings = magneticReadingsFromJson(
                    o.optJSONArray("magneticReadings")?.toString(),
                ),
            )
        }
        return result
    }

    // ── 내부 헬퍼 ──

    /**
     * JSON 배열을 파싱해 각 원소를 [transform] 으로 변환한다.
     *
     * 배열 자체가 깨졌으면 빈 리스트를, 개별 원소가 깨졌으면 그 원소만 건너뛴다.
     * 저장된 리포트 하나가 조회 전체를 막지 않게 하려는 것이다.
     */
    private inline fun <T> mapArray(json: String?, transform: (JSONObject) -> T): List<T> {
        if (json.isNullOrBlank()) return emptyList()

        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val out = ArrayList<T>(array.length())

        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            runCatching { transform(o) }.getOrNull()?.let(out::add)
        }
        return out
    }

    /** 이름이 맞지 않으면 [fallback] 을 쓴다. 저장 후 enum이 바뀌어도 깨지지 않게 한다. */
    private inline fun <reified E : Enum<E>> enumOf(name: String?, fallback: E): E =
        if (name.isNullOrBlank()) fallback
        else runCatching { enumValueOf<E>(name) }.getOrDefault(fallback)

    /** `JSONObject.NULL` 과 빈 문자열을 모두 null로 접는다. */
    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun JSONObject.optFloat(key: String): Float = optDouble(key, 0.0).toFloat()

    private fun JSONObject.optIntList(key: String): List<Int> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).map { a.optInt(it) }
    }

    private fun JSONObject.optStringList(key: String): List<String> {
        val a = optJSONArray(key) ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optString(it).takeIf(String::isNotEmpty) }
    }
}
