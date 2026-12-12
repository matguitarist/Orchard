package io.github.matguitarist.orchard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

/**
 * Edit Stack sheet: lets the person reorder or remove individual widgets in a stack, and toggle Smart Rotate.
 */
@Composable
fun EditStackSheet(c: HomeController, look: GlassLook, metrics: HomeMetrics) {
    val key = c.editingStack
    val widget = key?.let { c.layout.widgets[it] }
    val visible = key != null && widget != null && widget.stack.isNotEmpty()
    GlassSheet(visible, look, metrics, onClose = { c.editingStack = null }) { ink, s ->
        if (key != null && widget != null) {
            val members = widget.members
            Column(
                Modifier.fillMaxWidth().heightIn(max = (480 * s).dp).padding((16 * s).dp),
                verticalArrangement = Arrangement.spacedBy((10 * s).dp),
            ) {
                SheetHeader(stringResource(R.string.widget_edit_stack), ink, s)
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy((6 * s).dp),
                ) {
                    members.forEachIndexed { i, member ->
                        val label = widgetLabel(c, member).ifEmpty { member.provider.substringAfterLast('.') }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape((12 * s).dp))
                                .background(ink.copy(alpha = 0.08f))
                                .padding(horizontal = (12 * s).dp, vertical = (8 * s).dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((8 * s).dp),
                        ) {
                            Text(
                                label,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(color = ink, fontSize = sheetSp(15f, s), fontWeight = FontWeight.Medium),
                            )
                            StackIconButton("↑", enabled = i > 0, ink = ink, s = s, description = stringResource(R.string.move_earlier)) {
                                c.actions.reorderStack(key, i, i - 1)
                            }
                            StackIconButton("↓", enabled = i < members.lastIndex, ink = ink, s = s, description = stringResource(R.string.move_later)) {
                                c.actions.reorderStack(key, i, i + 1)
                            }
                            StackIconButton("×", enabled = true, ink = Color(0xFFFF453A), s = s, description = stringResource(R.string.widget_remove_button)) {
                                c.actions.removeFromStack(key, i)
                                if (members.size <= 2) c.editingStack = null
                            }
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape((12 * s).dp))
                        .background(ink.copy(alpha = 0.08f))
                        .clickable(role = Role.Switch) { c.actions.setSmartRotate(key, !widget.smartRotate) }
                        .padding(horizontal = (14 * s).dp, vertical = (6 * s).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.widget_smart_rotate),
                        modifier = Modifier.weight(1f),
                        style = TextStyle(color = ink, fontSize = sheetSp(15f, s), fontWeight = FontWeight.Medium),
                    )
                    Switch(checked = widget.smartRotate, onCheckedChange = { c.actions.setSmartRotate(key, it) })
                }
            }
        }
    }
}

@Composable
private fun StackIconButton(symbol: String, enabled: Boolean, ink: Color, s: Float, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size((34 * s).dp)
            .clip(CircleShape)
            .background(ink.copy(alpha = if (enabled) 0.12f else 0.04f))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = TextStyle(color = ink.copy(alpha = if (enabled) 1f else 0.3f), fontSize = sheetSp(16f, s), fontWeight = FontWeight.SemiBold),
        )
    }
}
