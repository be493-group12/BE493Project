package com.group12.vela.core

import android.content.Context
import com.group12.vela.data.AuthStore
import com.group12.vela.data.ProfileStore
import com.group12.vela.data.SessionRepository
import com.group12.vela.imaging.FrameRecorder
import com.group12.vela.imaging.ProbeManager
import com.group12.vela.imaging.SdkStage
import com.group12.vela.imu.ImuManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The app's long-lived objects, created once in MainActivity. Screens reach them as
 * `AppGraph.probes`, `AppGraph.settings` and so on.
 */
object AppGraph {
    /** Background scope that lives as long as the app process. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var settings: SettingsStore
        private set
    lateinit var auth: AuthStore
        private set
    lateinit var profile: ProfileStore
        private set
    lateinit var sessions: SessionRepository
        private set
    lateinit var probes: ProbeManager
        private set
    lateinit var imu: ImuManager
        private set
    lateinit var recorder: FrameRecorder
        private set

    /** Keeps the SonoStar SDK's own screen (USFragment) alive behind the app. */
    lateinit var stage: SdkStage
        private set

    private var ready = false

    @Synchronized
    fun init(context: Context) {
        if (ready) return
        val app = context.applicationContext
        settings = SettingsStore(app)
        auth = AuthStore(app)
        profile = ProfileStore(app)
        sessions = SessionRepository(app)
        probes = ProbeManager(scope, settings)
        imu = ImuManager(scope, settings)
        recorder = FrameRecorder(app, scope, probes, imu)
        stage = SdkStage(scope, probes)
        ready = true

        profile.load(auth.currentEmail.value)
        scope.launch { auth.currentEmail.collect { email -> profile.load(email) } }
        probes.start()
        imu.start()
        EventLog.add("APP", "Vela started")
    }

    /** Called by MainActivity when the app goes to the background / comes back. */
    fun setForeground(visible: Boolean) {
        if (!ready) return
        probes.simulated.suspended = !visible
    }
}
