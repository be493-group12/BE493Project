package com.group12.vela.core

import android.content.Context
import android.content.pm.ApplicationInfo
import com.group12.vela.guidance.GuidanceConfig
import com.group12.vela.imaging.SimContact
import com.group12.vela.imaging.SimMotion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Which ultrasound source the app uses. */
enum class ProbeChoice(val label: String) {
    /** The real probe. In demo mode: the simulator when the SonoStar SDK is not in app/libs. */
    AUTO("Automatic"),
    SIMULATED("Simulated probe"),
    SONOSTAR("SonoStar SDK"),
}

/** Which of the SDK's two image callbacks feeds the analysis and recording. */
enum class AnalysisSource(val label: String) {
    AUTO("Automatic"),
    DISPLAY("Display image"),
    RAW_B("Raw B-mode"),
}

enum class RecordFormat(val label: String, val extension: String) {
    JPEG("JPEG (small)", "jpg"),
    PNG("PNG (lossless)", "png"),
}

enum class ImuChoice(val label: String) {
    OFF("Off"),
    SIMULATED("Simulated IMU"),
}

/**
 * Everything adjustable from Developer options. One immutable object, saved as JSON, so a
 * setting is changed with `settings.update { it.copy(recordFps = 8) }`.
 */
data class DevSettings(
    /**
     * Developer options are visible. [SettingsStore] turns this on by default in debug builds
     * (what Android Studio's Run button installs) and leaves it off in release builds.
     */
    val devUnlocked: Boolean = false,

    // --- imaging source
    val probeChoice: ProbeChoice = ProbeChoice.AUTO,
    val analysisSource: AnalysisSource = AnalysisSource.AUTO,
    /** Cap on how many frames per second are copied out of the SDK for display and analysis. */
    val maxFrameRate: Int = 20,
    /** Show the SDK's own button panel inside its view (USSetting.showUSButton). */
    val sdkShowButtons: Boolean = false,
    /** Show the SDK's own text overlay: gain, depth, MI/TIS ... (USSetting.visibleInformation). */
    val sdkShowInfo: Boolean = true,
    /** Pick the small-parts exam preset automatically when a probe connects. */
    val autoExamPreset: Boolean = true,
    /** Set the imaging depth from the patient's saved size when a guided scan starts. */
    val autoDepthFromProfile: Boolean = false,

    // --- patient scan
    /** Show the live ultrasound image during a guided scan. Patients do not see it by default. */
    val showLiveImageInPatientScan: Boolean = false,
    val recordDuringScan: Boolean = true,
    val recordFormat: RecordFormat = RecordFormat.JPEG,
    val recordFps: Int = 4,

    // --- guidance thresholds (see GuidanceConfig)
    val contactGood: Float = 0.35f,
    val motionStill: Float = 1.2f,
    val motionFast: Float = 14f,
    val tiltMaxDeg: Float = 30f,
    val timeScale: Float = 1f,
    /** Gray level above which a block of the image counts as tissue (FrameAnalyzer.tissueLevel). */
    val tissueLevel: Float = 22f,

    // --- simulator
    /**
     * Demo mode: allow the simulated probe and simulated IMU. Off by default, so the app only
     * ever shows data from real hardware. Turn on to present or test without the probe.
     */
    val demoMode: Boolean = false,
    val simContact: SimContact = SimContact.GOOD,
    val simMotion: SimMotion = SimMotion.STEADY,

    // --- IMU (preview)
    val imuChoice: ImuChoice = ImuChoice.OFF,
    val imuInvert: Boolean = false,
) {
    fun guidanceConfig(): GuidanceConfig = GuidanceConfig(
        contactGood = contactGood.toDouble(),
        motionStill = motionStill.toDouble(),
        motionFast = motionFast.toDouble(),
        tiltMaxDeg = tiltMaxDeg.toDouble(),
        timeScale = timeScale.toDouble(),
    )
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("vela_dev_settings", Context.MODE_PRIVATE)

    /** Settings of a fresh install. A debuggable build starts with Developer options unlocked. */
    private val defaults = DevSettings(
        devUnlocked = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
    )
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<DevSettings> = _settings.asStateFlow()

    @Synchronized
    fun update(change: (DevSettings) -> DevSettings) {
        val next = change(_settings.value)
        _settings.value = next
        prefs.edit().putString(KEY, toJson(next).toString()).apply()
    }

    fun resetToDefaults() {
        val keepUnlocked = _settings.value.devUnlocked
        update { DevSettings(devUnlocked = keepUnlocked) }
    }

    private fun load(): DevSettings {
        val text = prefs.getString(KEY, null) ?: return defaults
        return try {
            fromJson(JSONObject(text))
        } catch (t: Throwable) {
            defaults
        }
    }

    private fun toJson(s: DevSettings): JSONObject = JSONObject()
        .put("devUnlocked", s.devUnlocked)
        .put("probeChoice", s.probeChoice.name)
        .put("analysisSource", s.analysisSource.name)
        .put("maxFrameRate", s.maxFrameRate)
        .put("sdkShowButtons", s.sdkShowButtons)
        .put("sdkShowInfo", s.sdkShowInfo)
        .put("autoExamPreset", s.autoExamPreset)
        .put("autoDepthFromProfile", s.autoDepthFromProfile)
        .put("showLiveImageInPatientScan", s.showLiveImageInPatientScan)
        .put("recordDuringScan", s.recordDuringScan)
        .put("recordFormat", s.recordFormat.name)
        .put("recordFps", s.recordFps)
        .put("contactGood", s.contactGood.toDouble())
        .put("motionStill", s.motionStill.toDouble())
        .put("motionFast", s.motionFast.toDouble())
        .put("tiltMaxDeg", s.tiltMaxDeg.toDouble())
        .put("timeScale", s.timeScale.toDouble())
        .put("tissueLevel", s.tissueLevel.toDouble())
        .put("demoMode", s.demoMode)
        .put("simContact", s.simContact.name)
        .put("simMotion", s.simMotion.name)
        .put("imuChoice", s.imuChoice.name)
        .put("imuInvert", s.imuInvert)

    private fun fromJson(o: JSONObject): DevSettings {
        val d = defaults
        return DevSettings(
            devUnlocked = o.optBoolean("devUnlocked", d.devUnlocked),
            probeChoice = enumOr(o.optString("probeChoice"), d.probeChoice),
            analysisSource = enumOr(o.optString("analysisSource"), d.analysisSource),
            maxFrameRate = o.optInt("maxFrameRate", d.maxFrameRate),
            sdkShowButtons = o.optBoolean("sdkShowButtons", d.sdkShowButtons),
            sdkShowInfo = o.optBoolean("sdkShowInfo", d.sdkShowInfo),
            autoExamPreset = o.optBoolean("autoExamPreset", d.autoExamPreset),
            autoDepthFromProfile = o.optBoolean("autoDepthFromProfile", d.autoDepthFromProfile),
            showLiveImageInPatientScan = o.optBoolean("showLiveImageInPatientScan", d.showLiveImageInPatientScan),
            recordDuringScan = o.optBoolean("recordDuringScan", d.recordDuringScan),
            recordFormat = enumOr(o.optString("recordFormat"), d.recordFormat),
            recordFps = o.optInt("recordFps", d.recordFps),
            contactGood = o.optDouble("contactGood", d.contactGood.toDouble()).toFloat(),
            motionStill = o.optDouble("motionStill", d.motionStill.toDouble()).toFloat(),
            motionFast = o.optDouble("motionFast", d.motionFast.toDouble()).toFloat(),
            tiltMaxDeg = o.optDouble("tiltMaxDeg", d.tiltMaxDeg.toDouble()).toFloat(),
            timeScale = o.optDouble("timeScale", d.timeScale.toDouble()).toFloat(),
            tissueLevel = o.optDouble("tissueLevel", d.tissueLevel.toDouble()).toFloat(),
            demoMode = o.optBoolean("demoMode", d.demoMode),
            simContact = enumOr(o.optString("simContact"), d.simContact),
            simMotion = enumOr(o.optString("simMotion"), d.simMotion),
            imuChoice = enumOr(o.optString("imuChoice"), d.imuChoice),
            imuInvert = o.optBoolean("imuInvert", d.imuInvert),
        )
    }

    private companion object {
        const val KEY = "settings_json"
    }
}

/** Enum constant called [name], or [fallback] when there is none (older saved settings). */
inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: fallback
