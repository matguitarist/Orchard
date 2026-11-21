package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
            layout = state.layout,
            apps = state.apps,
            editing = state.editing,
            homePresses = state.homePresses,
            wallpaper = state.wallpaper,
            frostedGlass = !state.powerSave,
            actions = remember(model) {
                HomeActions(
                    open = model::open,
                    move = model::move,
                    startEditing = model::startEditing,
                    finishEditing = model::finishEditing,
                    removeFromHome = model::removeFromHome,
                    uninstall = model::uninstall,
                    openSettings = null,
                )
            },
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
