package com.group12.vela.imaging

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.group12.vela.core.EventLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

/**
 * The box the SDK's screen lives in. While it is parked behind the app it ignores touches, so
 * a tap on an empty part of a Vela screen can never press one of the SDK's hidden buttons.
 */
class StageFrame(context: Context) : FrameLayout(context) {
    var touchEnabled: Boolean = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean =
        if (touchEnabled) super.dispatchTouchEvent(ev) else false
}

/**
 * Hosts the SonoStar SDK's own screen (USFragment).
 *
 * WHY THIS EXISTS: the SDK only talks to the probe while its USFragment is part of the
 * activity (that is how the vendor demo works). Vela therefore keeps ONE USFragment for the
 * whole app, in a plain Android view that sits in the activity next to the Compose UI:
 *
 *   - "parked"  full size, drawn BEHIND the Compose screens. Nobody sees it, but the SDK
 *               stays connected and keeps delivering frames to the callback. This is the
 *               state during a patient's guided scan.
 *   - "shown"   moved and resized to cover a slot on screen and lifted in FRONT of Compose.
 *               This is Developer options > Imaging > "SDK view", where you get the vendor's
 *               own image, text overlay and buttons.
 *
 * Because the fragment is never destroyed when you change screens, the probe does not have to
 * reconnect every time.
 */
class SdkStage(
    private val scope: CoroutineScope,
    private val probes: ProbeManager,
) {
    data class Status(
        /** MainActivity has handed us its container view. */
        val hostReady: Boolean = false,
        /** The USFragment is added to the activity. */
        val fragmentAttached: Boolean = false,
        /** The SDK screen is currently visible in a slot. */
        val shown: Boolean = false,
        val note: String = "Not started",
    )

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    /** Becomes true once the permission question has been answered (either way). */
    private val permissionsSettled = MutableStateFlow(false)

    private var activity: WeakReference<AppCompatActivity>? = null
    private var frame: WeakReference<StageFrame>? = null
    private var job: Job? = null

    /** Called once from MainActivity.onCreate. Main thread. */
    fun attach(host: AppCompatActivity, container: StageFrame) {
        activity = WeakReference(host)
        frame = WeakReference(container)
        park(container)
        _status.value = Status(hostReady = true, note = "Waiting")
        job?.cancel()
        job = scope.launch(Dispatchers.Main) {
            combine(probes.active, permissionsSettled) { probe, settled ->
                probe.kind == ProbeKind.SONOSTAR && settled
            }.collect { wanted -> sync(wanted) }
        }
    }

    /** Called from MainActivity.onDestroy. */
    fun detach(host: AppCompatActivity) {
        if (activity?.get() !== host) return
        job?.cancel()
        job = null
        activity = null
        frame = null
        probes.sonostar.onHostRemoved()
        _status.value = Status()
    }

    /** The app calls this after asking for the probe permissions, whatever the answer was. */
    fun onPermissionsSettled() {
        permissionsSettled.value = true
    }

    /** Remove the SDK screen and add a fresh one (Developer options > SDK > Restart). */
    fun restart() {
        sync(false)
        sync(probes.active.value.kind == ProbeKind.SONOSTAR && permissionsSettled.value)
    }

    private fun sync(wanted: Boolean) {
        val host = activity?.get() ?: return
        val container = frame?.get() ?: return
        if (host.isFinishing || host.isDestroyed) return
        val manager = host.supportFragmentManager
        val existing = manager.findFragmentByTag(TAG)

        if (wanted && SonoStarSdk.isPresent) {
            if (existing != null) return
            // Same order as the vendor demo: register the callback first, then add the fragment.
            if (!probes.sonostar.prepare()) {
                _status.update { it.copy(fragmentAttached = false, note = "Could not register the SDK callback (see Log)") }
                return
            }
            val fragment = SonoStarSdk.newFragment()
            if (fragment == null) {
                _status.update { it.copy(fragmentAttached = false, note = "Could not create the SDK's USFragment") }
                EventLog.add("SDK", "USFragment could not be created")
                return
            }
            try {
                container.visibility = View.VISIBLE
                manager.beginTransaction().replace(container.id, fragment, TAG).commitNowAllowingStateLoss()
                _status.update { it.copy(fragmentAttached = true, note = "SDK screen running") }
                EventLog.add("SDK", "USFragment added")
            } catch (t: Throwable) {
                container.visibility = View.GONE
                _status.update { it.copy(fragmentAttached = false, note = "Adding the SDK screen failed: $t") }
                EventLog.add("SDK", "Adding USFragment failed: $t")
            }
        } else {
            if (existing != null) {
                try {
                    manager.beginTransaction().remove(existing).commitNowAllowingStateLoss()
                    EventLog.add("SDK", "USFragment removed")
                } catch (t: Throwable) {
                    EventLog.add("SDK", "Removing USFragment failed: $t")
                }
                probes.sonostar.onHostRemoved()
            }
            container.visibility = View.GONE
            val note = when {
                !SonoStarSdk.isPresent -> "SDK library not in this build"
                probes.active.value.kind != ProbeKind.SONOSTAR -> "Simulated probe in use"
                else -> "Waiting for permissions"
            }
            _status.update { it.copy(fragmentAttached = false, note = note) }
        }
    }

    // ------------------------------------------------------------------ where it is on screen

    /**
     * Show the SDK screen over the rectangle ([left], [top], [width], [height]), in pixels
     * measured from the top-left corner of the app's content. Main thread.
     */
    fun setSlot(left: Int, top: Int, width: Int, height: Int) {
        val container = frame?.get() ?: return
        if (width <= 0 || height <= 0) return
        val current = container.layoutParams as? FrameLayout.LayoutParams
        if (current == null || current.width != width || current.height != height ||
            current.leftMargin != left || current.topMargin != top
        ) {
            val params = FrameLayout.LayoutParams(width, height)
            params.gravity = Gravity.TOP or Gravity.LEFT
            params.leftMargin = left
            params.topMargin = top
            container.layoutParams = params
        }
        container.translationZ = SHOWN_Z
        container.touchEnabled = true
        if (!_status.value.shown) _status.update { it.copy(shown = true) }
    }

    /** Put the SDK screen back behind the app. Main thread. */
    fun clearSlot() {
        val container = frame?.get() ?: return
        park(container)
        if (_status.value.shown) _status.update { it.copy(shown = false) }
    }

    private fun park(container: StageFrame) {
        val params = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        container.layoutParams = params
        container.translationZ = 0f
        container.touchEnabled = false
    }

    private companion object {
        const val TAG = "sonostar-sdk-screen"

        /** Any height above the Compose view's (which is 0) draws the SDK screen in front. */
        const val SHOWN_Z = 12f
    }
}
