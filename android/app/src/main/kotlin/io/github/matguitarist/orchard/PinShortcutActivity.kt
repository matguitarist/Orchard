package io.github.matguitarist.orchard


import io.github.matguitarist.orchard.ui.theme.LocalOrchardTheme
import android.content.pm.LauncherApps
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.data.AppsRepository
import io.github.matguitarist.orchard.data.PinInbox

/**
 * What Android opens when an app asks to pin a shortcut to the Home Screen (S-018): a card over the app with
 * the shortcut, Add and Cancel. Add accepts the request; the Home Screen places it in the first free cell.
 */
class PinShortcutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launcherApps = getSystemService(LauncherApps::class.java)
        val request = launcherApps.getPinItemRequest(intent)
        val info = request?.shortcutInfo
        if (request == null || !request.isValid || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT || info == null) {
            finish()
            return
        }
        val repository = AppsRepository(this)
        val entry = repository.entry(info)
        repository.close()
        setContent {
            val dark = isSystemInDarkTheme()
            val ink = if (dark) Color.White else Color.Black
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.3f))
                    .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 300.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(if (dark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7))
                        .clickable(remember { MutableInteractionSource() }, indication = null) {}
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    entry.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(64.dp).clip(LocalOrchardTheme.current.shapes.icon)) }
                    Text(
                        entry.label,
                        modifier = Modifier.padding(top = 12.dp),
                        textAlign = TextAlign.Center,
                        style = TextStyle(color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    )
                    // Stacked, so the French fits: the main action on top, as in an iOS sheet.
                    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardButton(stringResource(R.string.pin_add), ink, Modifier.fillMaxWidth(), bold = true) {
                            if (request.isValid && request.accept()) PinInbox.add(this@PinShortcutActivity, entry.key)
                            finish()
                        }
                        CardButton(stringResource(R.string.cancel), ink, Modifier.fillMaxWidth(), bold = false) { finish() }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun CardButton(label: String, ink: Color, modifier: Modifier, bold: Boolean, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (bold) Color(0xFF0A84FF) else ink.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = TextStyle(color = if (bold) Color.White else ink, fontSize = 17.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        )
    }
}
