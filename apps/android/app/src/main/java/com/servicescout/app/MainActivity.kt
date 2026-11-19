package com.servicescout.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.servicescout.app.data.repository.AppearanceMode
import com.servicescout.app.data.repository.AppearanceRepository
import com.servicescout.app.push.PushRoute
import com.servicescout.app.ui.navigation.ServiceScoutNavGraph
import com.servicescout.app.ui.theme.AppColors
import com.servicescout.app.ui.theme.ServiceScoutTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var appearance: AppearanceRepository

    /** The last notification opened. Kept across rotation and process death, when Android hands back the same intent. */
    private var openedPushId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        openedPushId = savedInstanceState?.getString(PushRoute.EXTRA_PUSH_ID)
        openPush(intent)
        // One small local read so the first frame already has the right palette (no light flash in dark mode)
        val savedMode = runBlocking { appearance.mode.first() }
        setContent {
            val mode by appearance.mode.collectAsState(initial = savedMode)
            val dark = when (mode) {
                AppearanceMode.Light -> false
                AppearanceMode.Dark -> true
                AppearanceMode.System -> isSystemInDarkTheme()
            }
            // Transparent system bars; icons dark on the light palette, light on the dark one
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            ServiceScoutTheme(darkTheme = dark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Screens draw edge-to-edge and pad for system bars / IME themselves.
                    Box(Modifier.fillMaxSize()) {
                        ServiceScoutNavGraph()
                        // CanvasTop scrim so scrolled content doesn't show through the status bar
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .windowInsetsTopHeight(WindowInsets.statusBars)
                                .background(AppColors.CanvasTop.copy(alpha = 0.94f))
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openPush(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(PushRoute.EXTRA_PUSH_ID, openedPushId)
    }

    private fun openPush(intent: Intent?) {
        val id = intent?.getStringExtra(PushRoute.EXTRA_PUSH_ID) ?: return
        if (id == openedPushId) return
        openedPushId = id
        PushRoute.open(intent.getStringExtra(PushRoute.EXTRA_ROUTE))
    }
}
