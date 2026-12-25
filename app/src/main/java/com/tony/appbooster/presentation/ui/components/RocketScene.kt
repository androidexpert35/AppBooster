package com.tony.appbooster.presentation.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tony.appbooster.R
import com.tony.appbooster.presentation.ui.theme.AppBoosterTheme
import com.tony.appbooster.presentation.ui.theme.RocketColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** What the rocket is doing. Changing phase animates from the previous one. */
enum class RocketPhase {
    /** Bare hull: Shizuku still has to be installed. */
    SETUP_INSTALL,

    /** Fins attached: the Shizuku service has to be started. */
    SETUP_START,

    /** Pilot on board: permission still missing. */
    SETUP_ALLOW,

    /** Complete rocket standing on the planet. */
    READY,

    /** Engine on, stars streaming by. */
    FLYING,

    /** Engine off and copper sky: paused because the phone is hot. */
    COOLING,

    /** Work done: the rocket circles the planet. */
    ORBIT
}

/**
 * Illustration shared by every main screen: a morphing window on space with the rocket in front.
 *
 * All continuous motion is read while drawing, so frames never recompose. Nothing moves when
 * system animations are turned off.
 *
 * @param phase What the rocket is doing.
 * @param modifier Modifier that sets the size; the drawing is square.
 */
@Composable
fun RocketScene(phase: RocketPhase, modifier: Modifier = Modifier) {
    val animated = rememberAnimationsEnabled()
    val time = rememberSceneTime(animated)
    val art = remember { RocketArt() }

    val scheme = MaterialTheme.colorScheme
    val skyBase = if (scheme.surface.luminance() < 0.5f) RocketColors.SkyDark else RocketColors.SkyLight

    fun <T> bouncy(): AnimationSpec<T> = if (animated) spring(dampingRatio = 0.62f, stiffness = 180f) else snap()
    fun <T> smooth(ms: Int): AnimationSpec<T> = if (animated) tween(ms, easing = FastOutSlowInEasing) else snap()

    val flying = phase == RocketPhase.FLYING
    val airborne = flying || phase == RocketPhase.COOLING
    val orbiting = phase == RocketPhase.ORBIT

    val sky = animateColorAsState(if (phase == RocketPhase.COOLING) RocketColors.SkyHot else skyBase, smooth(900), label = "sky")
    val fins = animateFloatAsState(if (phase == RocketPhase.SETUP_INSTALL) 0f else 1f, bouncy(), label = "fins")
    val pilot = animateFloatAsState(
        if (phase == RocketPhase.SETUP_INSTALL || phase == RocketPhase.SETUP_START) 0f else 1f, bouncy(), label = "pilot"
    )
    val ground = animateFloatAsState(if (orbiting) -330f else if (airborne) 120f else 0f, smooth(700), label = "ground")
    val engine = animateFloatAsState(if (flying) 1f else 0f, smooth(350), label = "engine")
    val drift = animateFloatAsState(if (airborne) 1f else 0f, smooth(600), label = "drift")
    val orbit = animateFloatAsState(if (orbiting) 1f else 0f, smooth(700), label = "orbit")

    // The window outline blends from the previous phase to the current one.
    var from by remember { mutableStateOf(phase) }
    var to by remember { mutableStateOf(phase) }
    val blend = remember { Animatable(1f) }
    val liftOff = remember { Animatable(0f) }
    val squash = remember { Animatable(0f) }

    LaunchedEffect(phase, animated) {
        if (phase == to) return@LaunchedEffect
        from = to
        to = phase
        blend.snapTo(0f)
        blend.animateTo(1f, smooth(700))
    }
    LaunchedEffect(flying, animated) {
        if (!flying || !animated) {
            liftOff.snapTo(0f)
            return@LaunchedEffect
        }
        liftOff.animateTo(0f, keyframes {
            durationMillis = LIFT_OFF_MS
            16f at 320 using FastOutSlowInEasing
            -46f at 780 using FastOutSlowInEasing
        })
    }
    LaunchedEffect(flying, animated) {
        if (!flying || !animated) {
            squash.snapTo(0f)
            return@LaunchedEffect
        }
        squash.animateTo(0f, keyframes {
            durationMillis = LIFT_OFF_MS
            0.12f at 320 using FastOutSlowInEasing
            -0.09f at 780 using FastOutSlowInEasing
        })
    }

    val description = stringResource(R.string.scene_rocket_cd)
    val ringColor = scheme.primary

    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics {
                contentDescription = description
                role = Role.Image
            }
    ) {
        val t = time.value
        val orbitValue = orbit.value

        scale(size.width / SCENE, pivot = Offset.Zero) {
            // Window on space; when the job is done it shrinks and becomes the planet.
            scale(1f - 0.48f * orbitValue, pivot = CENTER) {
                art.updateWindow(from, to, blend.value, t)
                clipPath(art.window) {
                    drawRect(sky.value, size = Size(SCENE, SCENE))
                    drawStars(art, engine.value, t)
                    translate(top = ground.value) { drawPlanet() }
                }
            }

            if (orbitValue > 0f) {
                drawPath(art.ring, ringColor, alpha = orbitValue, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                withTransform({
                    rotate(-40f + t * 360f / ORBIT_SECONDS, CENTER)
                    translate(ORBIT_ROCKET_X, ORBIT_ROCKET_Y)
                    rotate(90f, Offset(30f, 50f))
                    scale(0.5f, 0.5f, Offset.Zero)
                }) { drawRocket(art, fins = 1f, pilot = 1f, engine = 0f, t = t, alpha = orbitValue) }
            }

            if (orbitValue < 1f) {
                val swayPeriod = 0.8f + 1.6f * (1f - engine.value)
                val sway = sin(t * PI.toFloat() / swayPeriod) * drift.value
                withTransform({
                    translate(ROCKET_X + 3f * sway, ROCKET_Y + liftOff.value - 5f * sway - 120f * orbitValue)
                    rotate(2f * sway, ROCKET_PIVOT)
                    scale(1f + squash.value, 1f - squash.value, ROCKET_FOOT)
                    scale(ROCKET_SCALE, ROCKET_SCALE, Offset.Zero)
                }) { drawRocket(art, fins.value, pilot.value, engine.value, t, alpha = 1f - orbitValue) }
            }
        }
    }
}

/**
 * Whether system animations are on. Previews are static.
 */
@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    return remember(context, preview) {
        !preview && Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/**
 * Seconds since the caller entered composition, updated every frame. Read it while drawing only.
 *
 * @param running When false the clock stands still at a pleasant frame.
 */
@Composable
internal fun rememberSceneTime(running: Boolean): State<Float> {
    val time = remember { mutableFloatStateOf(2.3f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val base = time.floatValue
        val start = withFrameNanos { it }
        while (true) withFrameNanos { time.floatValue = base + (it - start) / 1_000_000_000f }
    }
    return time
}

/**
 * Closed outline with [lobes] soft bumps, the signature shape of the design.
 *
 * @receiver Path that is cleared and refilled, so it can be reused across frames.
 */
internal inline fun Path.setLobed(center: Offset, points: Int = 180, radiusAt: (angle: Float) -> Float) {
    rewind()
    for (i in 0 until points) {
        val angle = i * 2f * PI.toFloat() / points
        val radius = radiusAt(angle)
        val x = center.x + radius * cos(angle)
        val y = center.y + radius * sin(angle)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun windowRadius(phase: RocketPhase, angle: Float, t: Float): Float {
    fun lobed(lobes: Int, amplitude: Float, turn: Float) = WINDOW_RADIUS + amplitude * cos(lobes * (angle - turn))
    return when (phase) {
        RocketPhase.SETUP_INSTALL -> lobed(4, 13f, t * 0.12f)
        RocketPhase.SETUP_START -> lobed(6, 13f, t * 0.12f)
        RocketPhase.SETUP_ALLOW -> lobed(8, 13f, t * 0.12f)
        RocketPhase.READY -> lobed(9, 9f, t * 0.1f)
        RocketPhase.COOLING -> lobed(6, 7f + 4f * sin(t * 1.6f), t * 0.1f)
        RocketPhase.ORBIT -> lobed(8, 14f, t * 0.25f)
        RocketPhase.FLYING -> {
            // The number of bumps changes only when they are flat, so the outline never jumps.
            val beat = t / 1.6f
            val lobes = FLYING_LOBES[floor(beat).toInt() % FLYING_LOBES.size]
            val height = if (lobes < 6) 16f else 11f
            lobed(lobes, height * abs(sin((beat % 1f) * PI.toFloat())), t * 0.6f)
        }
    }
}

/** Paths and star positions, created once and reused by every frame. */
private class RocketArt {
    val window = Path()
    val ring = Path().apply { setLobed(CENTER, points = 360) { 132f + 4f * cos(24 * it) } }

    val fins = parse("M34 108C14 118 6 136 10 158c10-8 22-10 32-10zM86 108c20 10 28 28 24 50-10-8-22-10-32-10z")
    val hull = parse("M60 6c26 18 36 48 34 82-1 26-8 48-20 62H46C34 136 27 114 26 88 24 54 34 24 60 6z")
    val shade = parse("M60 6c26 18 36 48 34 82-1 26-8 48-20 62H62c10-16 16-38 16-62 0-34-6-64-18-82z")
    val nose = parse("M60 6c14 10 24 23 29 40H31C36 29 46 16 60 6z")
    val flame = parse("M44 158h32c8 16 2 34-9 44a10 10 0 0 1-14 0c-11-10-17-28-9-44z")
    val flameCore = parse("M51 158h18c5 12 1 22-5 28a6 6 0 0 1-8 0c-6-6-10-16-5-28z")
    val droid = parse("M45.5 97a14.5 14.5 0 0 1 29 0z")

    /** x, y and thickness of each star. */
    val stars: List<Triple<Float, Float, Float>> = List(22) { i ->
        Triple(5f + noise(i) * 310f, noise(i + 90) * SCENE, if (i % 5 == 0) 4.5f else 3f)
    }

    fun updateWindow(from: RocketPhase, to: RocketPhase, blend: Float, t: Float) {
        window.setLobed(CENTER) { angle ->
            val target = windowRadius(to, angle, t)
            if (blend >= 1f) target else target * blend + windowRadius(from, angle, t) * (1f - blend)
        }
    }

    fun streak(index: Int) = 14f + noise(index + 50) * 22f

    private fun noise(seed: Int): Float {
        val x = sin(seed * 78.233 + 1) * 43758.5453
        return (x - floor(x)).toFloat()
    }

    private fun parse(data: String): Path = PathParser().parsePathString(data).toPath()
}

private fun DrawScope.drawStars(art: RocketArt, speed: Float, t: Float) {
    val fall = if (speed > 0f) (t * SCENE / 1.5f) % SCENE else 0f
    art.stars.forEachIndexed { index, (x, y, thickness) ->
        val length = thickness + (art.streak(index) - thickness) * speed
        val top = (y + fall) % SCENE
        drawRoundRect(Color.White, Offset(x, top), Size(thickness, length), CornerRadius(thickness / 2f))
    }
}

private fun DrawScope.drawPlanet() {
    drawCircle(RocketColors.Planet, 240f, Offset(160f, 490f))
    drawCircle(RocketColors.Crater, 30f, Offset(108f, 450f))
    drawCircle(RocketColors.Crater, 42f, Offset(218f, 510f))
    drawCircle(RocketColors.Crater, 18f, Offset(126f, 568f))
}

/** Draws the rocket in its own 120 × 200 space. */
private fun DrawScope.drawRocket(art: RocketArt, fins: Float, pilot: Float, engine: Float, t: Float, alpha: Float) {
    if (engine > 0f) {
        val flicker = 0.965f + 0.185f * sin(t * 21f)
        scale(1f, flicker * engine, Offset(60f, 158f)) {
            drawPath(art.flame, RocketColors.Nose, alpha = alpha)
            drawPath(art.flameCore, RocketColors.Flame, alpha = alpha)
        }
    }
    translate(top = 24f * (1f - fins)) {
        drawPath(art.fins, RocketColors.Fin, alpha = alpha * fins.coerceIn(0f, 1f))
    }
    drawRoundRect(RocketColors.Nose, Offset(44f, 142f), Size(32f, 18f), CornerRadius(8f), alpha = alpha)
    drawPath(art.hull, RocketColors.Hull, alpha = alpha)
    drawPath(art.shade, RocketColors.HullShade, alpha = alpha)
    drawPath(art.nose, RocketColors.Nose, alpha = alpha)
    drawCircle(RocketColors.WindowRim, 24f, Offset(60f, 88f), alpha = alpha)
    drawCircle(RocketColors.Window, 19.5f, Offset(60f, 88f), alpha = alpha)
    translate(top = 10f * (1f - pilot)) {
        val visible = alpha * pilot.coerceIn(0f, 1f)
        drawLine(RocketColors.Droid, Offset(51f, 83f), Offset(47f, 77f), 2.6f, StrokeCap.Round, alpha = visible)
        drawLine(RocketColors.Droid, Offset(69f, 83f), Offset(73f, 77f), 2.6f, StrokeCap.Round, alpha = visible)
        drawPath(art.droid, RocketColors.Droid, alpha = visible)
        drawCircle(RocketColors.Window, 1.9f, Offset(54f, 91f), alpha = visible)
        drawCircle(RocketColors.Window, 1.9f, Offset(66f, 91f), alpha = visible)
    }
}

private const val SCENE = 320f
private const val WINDOW_RADIUS = 142f
private const val ROCKET_X = 82f
private const val ROCKET_Y = 14f
private const val ROCKET_SCALE = 1.3f
private const val ORBIT_ROCKET_X = 130f
private const val ORBIT_ROCKET_Y = -22f
private const val ORBIT_SECONDS = 14f
private const val LIFT_OFF_MS = 1300
private val CENTER = Offset(160f, 160f)
private val ROCKET_PIVOT = Offset(78f, 130f)
private val ROCKET_FOOT = Offset(78f, 208f)
private val FLYING_LOBES = intArrayOf(4, 9, 6, 12, 5, 8)

@Preview(widthDp = 960, name = "Scene, dark")
@Composable
private fun RocketSceneDarkPreview() = ScenePreview(dark = true)

@Preview(widthDp = 960, name = "Scene, light")
@Composable
private fun RocketSceneLightPreview() = ScenePreview(dark = false)

@Composable
private fun ScenePreview(dark: Boolean) = AppBoosterTheme(darkTheme = dark) {
    Surface { Row { RocketPhase.entries.forEach { RocketScene(it, Modifier.size(130.dp)) } } }
}
