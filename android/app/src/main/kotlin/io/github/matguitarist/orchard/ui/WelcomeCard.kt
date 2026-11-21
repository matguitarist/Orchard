package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R

/** The two first-run cards of S-001, styled like an iOS alert sheet. */
object WelcomeCard {
    private val blue = Color(0xFF0A84FF)

    @Composable
    fun Home(refused: Boolean, onSetHome: () -> Unit) = Card(
        title = stringResource(R.string.welcome_home_title),
        body = stringResource(R.string.welcome_home_body),
        note = if (refused) stringResource(R.string.welcome_home_refused) else null,
        primary = stringResource(R.string.welcome_home_button) to onSetHome,
        secondary = null,
    )

    @Composable
    fun Glass(onAllow: () -> Unit, onNotNow: () -> Unit) = Card(
        title = stringResource(R.string.welcome_glass_title),
        body = stringResource(R.string.welcome_glass_body),
        note = null,
        primary = stringResource(R.string.welcome_glass_allow) to onAllow,
        secondary = stringResource(R.string.welcome_not_now) to onNotNow,
    )

    @Composable
    private fun Card(
        title: String,
        body: String,
        note: String?,
        primary: Pair<String, () -> Unit>,
        secondary: Pair<String, () -> Unit>?,
    ) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .background(Color(0xF21C1C1E), RoundedCornerShape(34.dp))
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() },
                )
                Text(body, color = Color(0xB3FFFFFF), fontSize = 15.sp, textAlign = TextAlign.Center)
                if (note != null) Text(note, color = Color(0xFFFF9F0A), fontSize = 14.sp, textAlign = TextAlign.Center)
                Button(
                    onClick = primary.second,
                    colors = ButtonDefaults.buttonColors(containerColor = blue, contentColor = Color.White),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 8.dp),
                ) { Text(primary.first, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
                if (secondary != null) TextButton(
                    onClick = secondary.second,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(secondary.first, color = blue, fontSize = 17.sp) }
            }
        }
    }
}
