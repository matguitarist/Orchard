package io.github.matguitarist.orchard

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.activity.viewModels
import androidx.activity.OnBackPressedCallback
import io.github.matguitarist.orchard.system.HomeRole
import io.github.matguitarist.orchard.system.WallpaperSource
import io.github.matguitarist.orchard.ui.OrchardRoot

/** The Home Screen. Android brings it back with the Home button, so it never finishes itself. */
class HomeActivity : ComponentActivity() {
    private val model: HomeViewModel by viewModels()

    private val roleRequest = registerForActivityResult(StartActivityForResult()) {
        model.homeRoleAnswered()
    }
    private val wallpaperAccessRequest = registerForActivityResult(StartActivityForResult()) {
        model.wallpaperAccessAnswered()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Back on the Home Screen does nothing, as on iOS.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            OrchardRoot(
                model = model,
                onSetHome = { HomeRole.requestIntent(this)?.let(roleRequest::launch) ?: model.homeRoleAnswered() },
                onAllowWallpaper = { wallpaperAccessRequest.launch(WallpaperSource.accessIntent(this)) },
                onHomeSettings = { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.homePressed()
    }
}
