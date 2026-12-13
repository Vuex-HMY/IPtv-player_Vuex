package com.iptv.player

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.iptv.player.ui.IptvApp
import com.iptv.player.ui.IptvTheme
import com.iptv.player.ui.resolveDark

/** Picture-in-picture (PiP) state shared between the player screen and the Activity. */
object PipState {
    @Volatile
    var canEnter: Boolean = false

    @Volatile
    var aspect: Rational = Rational(16, 9)

    var inPip: Boolean by mutableStateOf(false)

    fun setAspect(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        val ratio = (width.toFloat() / height.toFloat()).coerceIn(0.45f, 2.3f)
        aspect = Rational((ratio * 1000).toInt(), 1000)
    }
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val mode by viewModel.themeMode.collectAsStateWithLifecycle()
            val dark = resolveDark(mode)

            // Status and navigation bar icons follow the theme (light/dark)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose { }
            }

            IptvTheme(dark = dark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    IptvApp(viewModel)
                }
            }
        }
    }

    // Before Android 12, enter PiP when leaving to the home screen
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && PipState.canEnter) {
            enterPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        PipState.inPip = isInPictureInPictureMode
    }

    fun enterPip() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(PipState.aspect).build()
            )
        } catch (e: Exception) {
            // PiP is currently unavailable; ignore silently
        }
    }

    /** Updates the PiP parameters (and Android 12+ auto-enter) based on the playback state. */
    fun updatePipParams() {
        try {
            val builder = PictureInPictureParams.Builder().setAspectRatio(PipState.aspect)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(PipState.canEnter)
            }
            setPictureInPictureParams(builder.build())
        } catch (e: Exception) {
            // ignore
        }
    }
}
