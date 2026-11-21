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
import io.github.matguitarist.orchard.system.GestureNavContract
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

    /** Stopped since Orchard last showed: an app or the lock screen was in front. */
    private var away = false

    override fun onResume() {
        super.onResume()
        away = false
        model.refresh()
    }

    override fun onStop() {
        super.onStop()
        away = true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Swiping home from an app: answer with the app's icon, so its window shrinks into it (S-009).
        GestureNavContract.from(intent)?.let(model::swipedHome)
        // From an app, Home comes back to the page you left; on the Home Screen, it goes to the first page.
        // Android pauses Orchard before delivering the intent even when it's in front, so "away" means stopped.
        if (away) model.cameHome() else model.homePressed()
    }
}
