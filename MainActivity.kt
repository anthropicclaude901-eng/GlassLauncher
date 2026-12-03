package com.glasslauncher

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.glasslauncher.core.UiBus
import com.glasslauncher.system.WidgetHostManager
import com.glasslauncher.ui.home.LauncherRoot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** FragmentActivity (not ComponentActivity) so BiometricPrompt works for the hidden-apps vault. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var widgets: WidgetHostManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent { LauncherRoot() }
    }

    override fun onStart() { super.onStart(); widgets.host.startListening() }
    override fun onStop() { widgets.host.stopListening(); super.onStop() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while we are already the foreground launcher.
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            UiBus.homePressed.tryEmit(Unit)
        }
    }
}
