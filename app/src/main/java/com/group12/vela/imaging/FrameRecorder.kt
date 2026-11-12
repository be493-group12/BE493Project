package com.group12.vela.imaging

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import com.group12.vela.core.EventLog
import com.group12.vela.core.RecordFormat
import com.group12.vela.imu.ImuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A finished recording on disk. */
class RecordingInfo(
    val name: String,
    val dir: File,
    val frames: Int,
    val bytes: Long,
    val modifiedMs: Long,
)

/**
 * Saves ultrasound frames to the tablet.
 *
 * A recording is a folder under
 *   Android/data/com.group12.vela/files/recordings/<date>_<label>/
 * holding frame_000001.jpg ... and frames.csv, one row per image with its timestamp, the
 * imaging settings, the frame statistics and (when an IMU is running) the orientation
 * quaternion at that moment. That CSV is the "synchronized IMU-image recording" the 3D
 * reconstruction work needs. Pull the folder off the tablet with Android Studio's
 * Device Explorer.
 */
class FrameRecorder(
    private val context: Context,
    private val scope: CoroutineScope,
    private val probes: ProbeManager,
    private val imu: ImuManager,
) {
    data class State(
        val recording: Boolean = false,
        val name: String? = null,
        val frames: Int = 0,
        /** Frames skipped because the tablet could not write fast enough. */
        val dropped: Int = 0,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Written into the "region" column of frames recorded from now on (the guided-scan step). */
    @Volatile
    var regionTag: String = ""

    private class Item(val index: Int, val bitmap: Bitmap, val csvLine: String)

    private var collectJob: Job? = null
    private var channel: Channel<Item>? = null

    fun root(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(base, "recordings")
        dir.mkdirs()
        return dir
    }

    /** Start recording. Returns the recording's folder name, or null if it could not start. */
    @Synchronized
    fun start(label: String, format: RecordFormat, fps: Int): String? {
        if (_state.value.recording) return _state.value.name
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeLabel = label.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
        val name = if (safeLabel.isEmpty()) stamp else "${stamp}_$safeLabel"
        val dir = File(root(), name)
        if (!dir.mkdirs() && !dir.isDirectory) {
            EventLog.add("REC", "Cannot create ${dir.absolutePath}")
            return null
        }

        val queue = Channel<Item>(capacity = 8)
        channel = queue
        _state.value = State(recording = true, name = name)
        val minIntervalNanos = 1_000_000_000L / fps.coerceIn(1, 30)
        val startNanos = SystemClock.elapsedRealtimeNanos()

        // Writer: compresses and writes one image at a time on the IO dispatcher.
        scope.launch(Dispatchers.IO) {
            val csv = File(dir, "frames.csv").bufferedWriter()
            try {
                csv.write(CSV_HEADER)
                csv.newLine()
                for (item in queue) {
                    try {
                        val fileName = String.format(Locale.US, "frame_%06d.%s", item.index, format.extension)
                        FileOutputStream(File(dir, fileName)).use { out ->
                            if (format == RecordFormat.PNG) {
                                item.bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                            } else {
                                item.bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            }
                        }
                        csv.write(fileName + "," + item.csvLine)
                        csv.newLine()
                    } catch (t: Throwable) {
                        EventLog.add("REC", "Could not write frame ${item.index}: $t")
                    }
                    item.bitmap.recycle()
                }
            } finally {
                csv.close()
            }
        }

        // Collector: picks frames at the requested rate and queues a private copy of each.
        collectJob = scope.launch(Dispatchers.Default) {
            var index = 0
            var lastNanos = 0L
            probes.active.collectLatest { probe ->
                probe.frame.collect { frame ->
                    if (frame != null && frame.timeNanos - lastNanos >= minIntervalNanos) {
                        lastNanos = frame.timeNanos
                        val copy: Bitmap? = safeCopy(frame.bitmap)
                        if (copy != null) {
                            val line = csvLine(frame, startNanos, probe.params.value)
                            if (queue.trySend(Item(index + 1, copy, line)).isSuccess) {
                                index++
                                _state.update { it.copy(frames = it.frames + 1) }
                            } else {
                                copy.recycle()
                                _state.update { it.copy(dropped = it.dropped + 1) }
                            }
                        }
                    }
                }
            }
        }
        EventLog.add("REC", "Recording to ${dir.absolutePath}")
        return name
    }

    /** Stop recording. Returns the final counts. */
    @Synchronized
    fun stop(): State {
        val final = _state.value
        if (!final.recording) return final
        collectJob?.cancel()
        collectJob = null
        channel?.close() // the writer finishes what is queued, then closes the CSV
        channel = null
        regionTag = ""
        _state.value = State()
        EventLog.add("REC", "Stopped: ${final.frames} frames, ${final.dropped} dropped (${final.name})")
        return final.copy(recording = false)
    }

    /** A private copy of a pooled frame bitmap, or null if it cannot be copied. */
    private fun safeCopy(bitmap: Bitmap): Bitmap? = try {
        bitmap.copy(Bitmap.Config.ARGB_8888, false)
    } catch (t: Throwable) {
        null
    }

    private fun csvLine(frame: UsFrame, startNanos: Long, p: ProbeParams): String {
        val live = probes.metrics.value
        val m = live?.metrics
        val q = imu.sample.value?.orientation
        val wall = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS", Locale.US).format(Date(frame.wallClockMs))
        val parts = listOf(
            String.format(Locale.US, "%.1f", (frame.timeNanos - startNanos) / 1e6),
            wall,
            frame.source.label,
            frame.bitmap.width.toString(),
            frame.bitmap.height.toString(),
            String.format(Locale.US, "%.4f", frame.mmPerPixel),
            p.gain.toString(),
            p.depthIndex.toString(),
            String.format(Locale.US, "%.1f", p.depthMm),
            p.dynamicRange.toString(),
            p.enhance.toString(),
            p.focus.toString(),
            p.harmonic.toString(),
            p.mode,
            if (m != null) String.format(Locale.US, "%.2f", m.mean) else "",
            m?.min?.toString() ?: "",
            m?.max?.toString() ?: "",
            if (m != null) String.format(Locale.US, "%.3f", m.contact) else "",
            if (m != null) String.format(Locale.US, "%.2f", m.motion) else "",
            if (q != null) String.format(Locale.US, "%.6f", q.x) else "",
            if (q != null) String.format(Locale.US, "%.6f", q.y) else "",
            if (q != null) String.format(Locale.US, "%.6f", q.z) else "",
            if (q != null) String.format(Locale.US, "%.6f", q.w) else "",
            regionTag,
        )
        return parts.joinToString(",")
    }

    // ------------------------------------------------------------------ browsing recordings

    fun list(): List<RecordingInfo> {
        val dirs = root().listFiles() ?: return emptyList()
        return dirs.filter { it.isDirectory }
            .map { dir ->
                val files = dir.listFiles() ?: emptyArray<File>()
                RecordingInfo(
                    name = dir.name,
                    dir = dir,
                    frames = files.count { it.name.startsWith("frame_") },
                    bytes = files.sumOf { it.length() },
                    modifiedMs = dir.lastModified(),
                )
            }
            .sortedByDescending { it.name }
    }

    /** Image files of a recording, in order. */
    fun frameFiles(name: String): List<File> {
        val files = File(root(), name).listFiles() ?: return emptyList()
        return files.filter { it.name.startsWith("frame_") }.sortedBy { it.name }
    }

    fun loadFrame(file: File): Bitmap? = try {
        BitmapFactory.decodeFile(file.absolutePath)
    } catch (t: Throwable) {
        null
    }

    fun delete(name: String) {
        if (name.isEmpty() || name.contains("/") || name.contains("..")) return
        File(root(), name).deleteRecursively()
        EventLog.add("REC", "Deleted recording $name")
    }

    /**
     * Save one frame as a PNG in the tablet's photo library (Pictures/Vela), where the Photos
     * app shows it. Returns where it went, or null on failure.
     */
    fun saveSnapshot(frame: UsFrame): String? {
        val copy: Bitmap = safeCopy(frame.bitmap) ?: return null
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(frame.wallClockMs))
        val name = "vela_$stamp.png"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues()
                values.put(MediaStore.Images.Media.DISPLAY_NAME, name)
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Vela")
                values.put(MediaStore.Images.Media.IS_PENDING, 1)
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri == null) {
                    null
                } else {
                    resolver.openOutputStream(uri)?.use { out -> copy.compress(Bitmap.CompressFormat.PNG, 100, out) }
                    val done = ContentValues()
                    done.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, done, null, null)
                    "Pictures/Vela/$name"
                }
            } else {
                val base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val dir = File(base, "Vela")
                dir.mkdirs()
                val file = File(dir, name)
                FileOutputStream(file).use { out -> copy.compress(Bitmap.CompressFormat.PNG, 100, out) }
                file.absolutePath
            }
        } catch (t: Throwable) {
            EventLog.add("REC", "Snapshot failed: $t")
            null
        } finally {
            copy.recycle()
        }
    }

    private companion object {
        const val CSV_HEADER =
            "file,t_ms,wall_time,source,width,height,mm_per_px,gain,depth_index,depth_mm,dynamic_range," +
                "enhance,focus,harmonic,mode,mean,min,max,contact,motion,imu_qx,imu_qy,imu_qz,imu_qw,region"
    }
}
