package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.matguitarist.orchard.HomeViewModel
import io.github.matguitarist.orchard.WelcomeStep

@Composable
fun OrchardRoot(model: HomeViewModel, onSetHome: () -> Unit, onAllowWallpaper: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            home = state.home,
            homePresses = state.homePresses,
            wallpaper = state.wallpaper,
            frostedGlass = !state.powerSave,
            onOpen = model::open,
            modifier = Modifier.fillMaxSize(),
        )
        when (state.step) {
            WelcomeStep.Home -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
                WelcomeCard.Home(refused = state.homeRefused, onSetHome = onSetHome)
            }
            WelcomeStep.Glass -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
                WelcomeCard.Glass(onAllow = onAllowWallpaper, onNotNow = model::skipGlass)
            }
            WelcomeStep.Done -> Unit
        }
    }
}
