package io.github.matguitarist.orchard.ui

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.matguitarist.orchard.R
import io.github.matguitarist.orchard.data.WidgetSize
import io.github.matguitarist.orchard.ui.theme.HomeMetrics

private data class BatteryDevice(val name: String, val level: Int, val charging: Boolean = false)

/**
 * Orchard's offline Batteries widget (Small and Medium): phone battery plus any connected Bluetooth devices
 * that report a battery level when Bluetooth access is granted.
 */
@Composable
fun BatteryWidget(size: WidgetSize, dark: Boolean, clear: Boolean, metrics: HomeMetrics, modifier: Modifier) {
    val context = LocalContext.current
    val phoneName = stringResource(R.string.battery_phone)
    var devices by remember { mutableStateOf(readBatteries(context, phoneName)) }
    DisposableEffect(context, phoneName) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                devices = readBatteries(c, phoneName, intent)
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        devices = readBatteries(context, phoneName, sticky)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    val bg = when {
        clear -> Color.Transparent
        dark -> Color(0xFF1C1C1E)
        else -> Color(0xFFF7F7F7)
    }
    val ink = if (dark || clear) Color.White else Color.Black
    val s = metrics.scale
    val fontScale = LocalDensity.current.fontScale
    Box(modifier.background(bg).padding((14 * s).dp), contentAlignment = Alignment.Center) {
        if (size == WidgetSize.Small) {
            if (devices.size <= 1) {
                val phone = devices.firstOrNull() ?: BatteryDevice(phoneName, 100)
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((6 * s).dp)) {
                    BatteryRing(phone, (74 * s).dp, ink, clear, fontScale, s, showPercentInside = true)
                    Text(
                        phone.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = ink.copy(alpha = 0.7f), fontSize = (13 * s / fontScale).sp, fontWeight = FontWeight.Medium),
                    )
                }
            } else {
                val shown = devices.take(4)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                    shown.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { d -> BatteryRing(d, (54 * s).dp, ink, clear, fontScale, s, showPercentInside = true) }
                        }
                    }
                }
            }
        } else {
            val shown = devices.take(4)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                shown.forEach { d ->
                    Column(
                        Modifier.weight(1f).padding(horizontal = (4 * s).dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy((6 * s).dp),
                    ) {
                        BatteryRing(d, (64 * s).dp, ink, clear, fontScale, s, showPercentInside = true)
                        Text(
                            d.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = TextStyle(color = ink.copy(alpha = 0.72f), fontSize = (12 * s / fontScale).sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryRing(device: BatteryDevice, diameter: Dp, ink: Color, clear: Boolean, fontScale: Float, s: Float, showPercentInside: Boolean) {
    val pct = device.level.coerceIn(0, 100)
    val ringColor = when {
        clear -> Color.White
        device.charging -> Color(0xFF34C759)
        pct <= 10 -> Color(0xFFFF3B30)
        pct <= 20 -> Color(0xFFFFCC00)
        else -> Color(0xFF34C759)
    }
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.width * 0.11f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(ink.copy(alpha = 0.14f), 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(ringColor, -90f, 360f * (pct / 100f), false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (device.charging) {
                val cx = size.width / 2f
                val boltTop = size.height * 0.17f
                val boltH = size.height * 0.18f
                val bolt = Path().apply {
                    moveTo(cx + boltH * 0.12f, boltTop)
                    lineTo(cx - boltH * 0.28f, boltTop + boltH * 0.56f)
                    lineTo(cx + boltH * 0.04f, boltTop + boltH * 0.56f)
                    lineTo(cx - boltH * 0.12f, boltTop + boltH)
                    lineTo(cx + boltH * 0.28f, boltTop + boltH * 0.44f)
                    lineTo(cx - boltH * 0.04f, boltTop + boltH * 0.44f)
                    close()
                }
                drawPath(bolt, ringColor)
            }
        }
        if (showPercentInside) {
            Text(
                "$pct%",
                maxLines = 1,
                style = TextStyle(color = ink, fontSize = ((diameter.value * 0.24f) / fontScale).sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

private fun readBatteries(context: Context, phoneName: String, batteryIntent: Intent? = null): List<BatteryDevice> {
    val intent = batteryIntent ?: context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 100
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val out = mutableListOf(BatteryDevice(phoneName, pct, charging))
    if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
        val adapter = runCatching { context.getSystemService(BluetoothManager::class.java)?.adapter }.getOrNull()
        val bonded = runCatching { adapter?.bondedDevices }.getOrNull().orEmpty()
        for (dev in bonded) {
            val btLevel = runCatching { dev.javaClass.getMethod("getBatteryLevel").invoke(dev) as? Int }.getOrNull() ?: -1
            if (btLevel in 0..100) {
                val label = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: continue
                out += BatteryDevice(label, btLevel)
            }
        }
    }
    return out
}
