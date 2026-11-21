package io.github.matguitarist.orchard.ui

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.matguitarist.orchard.ui.theme.HasCornerRadius
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Liquid Glass lensing (S-036). The shader paints the platter from the frosted wallpaper copy: inside a band
 * along the rounded edge it samples farther out, so the wallpaper bends into the rim as through a thick lens, and it adds
 * a thin specular rim, brightest on the edges facing [TiltLight].
 */
private const val LENS_SKSL = """
uniform shader wallpaper;  // the frosted wallpaper copy (GlassBlur), small
uniform float2 origin;     // the platter's top-left on screen
uniform float2 size;       // the platter's size
uniform float2 cropOrigin; // where the wallpaper's top-left lands on screen
uniform float imageScale;  // frosted-copy px per screen px
uniform float radius;      // the platter's corner radius
uniform float band;        // how far in from the edge the lens bends
uniform float depth;       // how far out the edge samples
uniform float rimWidth;
uniform float rimStrength;
uniform float2 light;      // unit vector toward the light, in screen coordinates

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half3 sampleAt(float2 screen) {
    half3 c = wallpaper.eval((screen - cropOrigin) * imageScale).rgb;
    half luma = dot(c, half3(0.213, 0.715, 0.072));
    return clamp(mix(half3(luma), c, 1.4), 0.0, 1.0);
}

half4 main(float2 coord) {
    float2 half_ = size * 0.5;
    float2 p = coord - half_;
    float r = min(radius, min(half_.x, half_.y));
    float d = min(sdRoundRect(p, half_, r), 0.0);
    float2 n = float2(
        sdRoundRect(p + float2(1.0, 0.0), half_, r) - sdRoundRect(p - float2(1.0, 0.0), half_, r),
        sdRoundRect(p + float2(0.0, 1.0), half_, r) - sdRoundRect(p - float2(0.0, 1.0), half_, r));
    float len = length(n);
    n = len > 0.0001 ? n / len : float2(0.0);
    // 0 deep inside, 1 at the edge; a circular profile, like the side of a rounded slab of glass.
    float t = clamp(1.0 + d / band, 0.0, 1.0);
    float bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float2 at = origin + coord + n * depth * bend;
    // A little dispersion where it bends most.
    float2 spread = n * depth * bend * 0.08;
    half3 c = half3(sampleAt(at + spread).r, sampleAt(at).g, sampleAt(at - spread).b);
    // The rim: lit on the side facing the light, and a weaker glint on the opposite side.
    float edge = smoothstep(-rimWidth, 0.0, d);
    float facing = dot(n, light);
    float lit = max(facing, 0.0) + 0.45 * max(-facing, 0.0);
    float spec = edge * rimStrength * (0.25 + 0.75 * lit * lit);
    c = mix(c, half3(1.0), clamp(spec, 0.0, 1.0));
    return half4(c, 1.0);
}
"""

/** One shader per platter: each holds its own uniforms. */
fun lensShader(): RuntimeShader = RuntimeShader(LENS_SKSL)

/** The corner radius the lens follows, in px: the shape's own when it says so, else from its outline. */
fun lensCorner(shape: Shape, size: Size, density: Density): Float {
    if (shape is HasCornerRadius) return shape.cornerPx(size, density)
    return when (val o = shape.createOutline(size, LayoutDirection.Ltr, density)) {
        is Outline.Rounded -> o.roundRect.topLeftCornerRadius.x
        is Outline.Rectangle -> 0f
        is Outline.Generic -> min(size.width, size.height) * 0.25f
    }
}

/**
 * Where the light comes from, as a unit vector in screen coordinates (y down): straight above when the phone is
 * upright, and it swings as the phone tilts. Read only while drawing, so a tilt redraws the glass, nothing else.
 */
@Stable
class TiltLight {
    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(-1f)
        private set
    private var angle = atan2(-1f, 0f)
    private var shown = angle

    /** Feeds a gravity reading (m/s², device axes). Small changes are dropped so a still phone draws nothing. */
    fun feed(gx: Float, gy: Float) {
        angle += turn(angle, lightAngle(gx, gy)) * SMOOTHING
        if (abs(turn(shown, angle)) > STEP) {
            shown = angle
            x = cos(angle)
            y = sin(angle)
        }
    }

    companion object {
        private const val SMOOTHING = 0.2f
        /** About 1.5°. */
        private const val STEP = 0.026f

        /**
         * The light's angle for a gravity reading. Upright, the reading points up the screen (gy = +9.8), so the
         * light sits above. Lying flat, a little tilt swings it a long way, as iOS's highlight does.
         */
        /** The shortest signed turn from [from] to [to], in radians. */
        fun turn(from: Float, to: Float): Float {
            var d = (to - from) % TWO_PI
            if (d > PI) d -= TWO_PI
            if (d < -PI) d += TWO_PI
            return d
        }
        private const val PI = Math.PI.toFloat()
        private const val TWO_PI = 2 * PI

        fun lightAngle(gx: Float, gy: Float): Float = atan2(-gy / SensorManager.GRAVITY_EARTH - 0.35f, gx / SensorManager.GRAVITY_EARTH)
    }
}

/** The glass strength slider's value, 0 Clear to 1 Tinted (S-037). */
val LocalGlassStrength = staticCompositionLocalOf { io.github.matguitarist.orchard.data.GlassStrength.DEFAULT }

/** The light the glass draws with; a fixed one above when no sensor feeds it. */
val LocalTiltLight = staticCompositionLocalOf { TiltLight() }

/** A [TiltLight] fed by the gravity sensor while the screen is resumed. */
@Composable
fun rememberTiltLight(): TiltLight {
    val light = remember { TiltLight() }
    val context = LocalContext.current
    LifecycleResumeEffect(light) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = light.feed(event.values[0], event.values[1])
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        gravity?.let { sensors.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onPauseOrDispose { sensors.unregisterListener(listener) }
    }
    return light
}
