package com.group12.vela

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import com.group12.vela.core.AppGraph
import com.group12.vela.imaging.StageFrame
import com.group12.vela.ui.VelaApp
import com.group12.vela.ui.theme.VelaTheme

/**
 * The app's only activity. It stacks two things on top of each other:
 *
 *   1. [StageFrame]   an ordinary Android view that holds the SonoStar SDK's own screen
 *                     (see imaging/SdkStage.kt for why that has to exist),
 *   2. [ComposeView]  every Vela screen, written in Jetpack Compose (see ui/VelaApp.kt).
 *
 * Start reading the UI at ui/VelaApp.kt.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // null on purpose. After Android kills the app in the background it would otherwise
        // try to rebuild the SDK's fragment by itself, before our callback is registered.
        // Starting clean is simpler and safer for a prototype.
        super.onCreate(null)
        AppGraph.init(this)

        val root = FrameLayout(this)
        root.setBackgroundColor(0xFFF3F5F3.toInt())

        val stageFrame = StageFrame(this)
        stageFrame.id = R.id.sdk_stage_container
        stageFrame.visibility = View.GONE

        val composeView = ComposeView(this)
        composeView.setContent {
            VelaTheme {
                VelaApp()
            }
        }

        val fill = ViewGroup.LayoutParams.MATCH_PARENT
        root.addView(stageFrame, FrameLayout.LayoutParams(fill, fill))
        root.addView(composeView, FrameLayout.LayoutParams(fill, fill))
        setContentView(root)

        AppGraph.stage.attach(this, stageFrame)
    }

    override fun onStart() {
        super.onStart()
        AppGraph.setForeground(true)
    }

    override fun onStop() {
        AppGraph.setForeground(false)
        super.onStop()
    }

    override fun onDestroy() {
        AppGraph.stage.detach(this)
        super.onDestroy()
    }
}
