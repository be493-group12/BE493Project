package com.group12.vela.data

import android.content.Context
import com.group12.vela.core.EventLog
import com.group12.vela.guidance.BreastSide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** How one region of a finished scan went. */
data class RegionResult(
    val id: String,
    val title: String,
    val clockHour: Int,
    /** 0..1 of the required scan time achieved. */
    val fraction: Float,
    val done: Boolean,
    val meanContact: Float,
)

/** One guided scan, as listed under "My scans". */
data class ScanSessionRecord(
    val id: String,
    val startedAtMs: Long,
    val durationMs: Long,
    val side: BreastSide,
    /** 0..1 */
    val coverage: Float,
    /** Every region reached its required time. Incomplete scans are flagged for the clinician. */
    val complete: Boolean,
    val regions: List<RegionResult>,
    val probeName: String,
    val framesSaved: Int,
    /** Folder name under recordings/, or null when frames were not recorded. */
    val recordingName: String?,
)

/** Stores finished scans in a JSON file inside the app's private storage. */
class SessionRepository(context: Context) {
    private val file = File(context.filesDir, "scan_sessions.json")
    private val _sessions = MutableStateFlow(load())

    /** Newest first. */
    val sessions: StateFlow<List<ScanSessionRecord>> = _sessions.asStateFlow()

    @Synchronized
    fun add(record: ScanSessionRecord) {
        _sessions.value = listOf(record) + _sessions.value
        save()
    }

    @Synchronized
    fun delete(id: String) {
        _sessions.value = _sessions.value.filter { it.id != id }
        save()
    }

    @Synchronized
    fun clear() {
        _sessions.value = emptyList()
        save()
    }

    private fun save() {
        try {
            val array = JSONArray()
            for (s in _sessions.value) array.put(toJson(s))
            file.writeText(array.toString())
        } catch (t: Throwable) {
            EventLog.add("DATA", "Could not save scans: $t")
        }
    }

    private fun load(): List<ScanSessionRecord> {
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            val list = ArrayList<ScanSessionRecord>()
            for (i in 0 until array.length()) list += fromJson(array.getJSONObject(i))
            list
        } catch (t: Throwable) {
            emptyList()
        }
    }

    private fun toJson(s: ScanSessionRecord): JSONObject {
        val regions = JSONArray()
        for (r in s.regions) {
            regions.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("clockHour", r.clockHour)
                    .put("fraction", r.fraction.toDouble())
                    .put("done", r.done)
                    .put("meanContact", r.meanContact.toDouble()),
            )
        }
        return JSONObject()
            .put("id", s.id)
            .put("startedAtMs", s.startedAtMs)
            .put("durationMs", s.durationMs)
            .put("side", s.side.name)
            .put("coverage", s.coverage.toDouble())
            .put("complete", s.complete)
            .put("regions", regions)
            .put("probeName", s.probeName)
            .put("framesSaved", s.framesSaved)
            .put("recordingName", s.recordingName ?: "")
    }

    private fun fromJson(o: JSONObject): ScanSessionRecord {
        val regions = ArrayList<RegionResult>()
        val array = o.optJSONArray("regions")
        if (array != null) {
            for (i in 0 until array.length()) {
                val r = array.getJSONObject(i)
                regions += RegionResult(
                    id = r.optString("id"),
                    title = r.optString("title"),
                    clockHour = r.optInt("clockHour", 0),
                    fraction = r.optDouble("fraction", 0.0).toFloat(),
                    done = r.optBoolean("done", false),
                    meanContact = r.optDouble("meanContact", 0.0).toFloat(),
                )
            }
        }
        val recording = o.optString("recordingName")
        return ScanSessionRecord(
            id = o.optString("id"),
            startedAtMs = o.optLong("startedAtMs", 0L),
            durationMs = o.optLong("durationMs", 0L),
            side = if (o.optString("side") == BreastSide.RIGHT.name) BreastSide.RIGHT else BreastSide.LEFT,
            coverage = o.optDouble("coverage", 0.0).toFloat(),
            complete = o.optBoolean("complete", false),
            regions = regions,
            probeName = o.optString("probeName"),
            framesSaved = o.optInt("framesSaved", 0),
            recordingName = if (recording.isEmpty()) null else recording,
        )
    }
}
