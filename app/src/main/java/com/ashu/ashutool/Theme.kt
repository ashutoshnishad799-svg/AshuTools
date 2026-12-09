/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Look of the app, "Frost": one calm neutral surface, one accent colour you choose, frosted glass.
 * Colour is used for meaning only (the accent for what is active, green, amber and red for status).
 */

class Grad(val a: Color, val b: Color) {
    fun h() = Brush.horizontalGradient(listOf(a, b))
    fun d() = Brush.linearGradient(listOf(a, b))
}

/** One full look: background, glow, text, accent and glass strength. Built from the choices in Settings, Appearance. */
class Pal(
    val name: String, val dark: Boolean, val flat: Boolean,
    val textHi: Color, val textLo: Color, val dialog: Color, val accent: Color,
    val bg1: Color, val bg2: Color, val bg3: Color,
    val orb1: Color, val orb2: Color, val orb3: Color, val orbA: Float,
    val primary: Grad, val secondary: Grad,
    val glassTop: Float, val glassBottom: Float, val bA: Float, val bB: Float, val bC: Float,
    val shine: Boolean = false,
    /** The Glass style: livelier colours behind clearer glass. */
    val vivid: Boolean = false,
    /** The Liquid style: a colourful, soft glow behind bright clear glass with a glossy sheen. */
    val liquid: Boolean = false
) {
    val tint: Color get() = if (dark) Color.White else Color.Black
}

/** One accent colour, with a version for dark and one for light surfaces. */
class AccentDef(val name: String, val dark: Color, val light: Color)

object Palette {
    val accents: List<AccentDef> = listOf(
        AccentDef("Ice", Color(0xFF6AA9FF), Color(0xFF2563EB)),
        AccentDef("Teal", Color(0xFF35D0BA), Color(0xFF0F9F8B)),
        AccentDef("Violet", Color(0xFFA48BFA), Color(0xFF6D4AE0)),
        AccentDef("Rose", Color(0xFFFF7A93), Color(0xFFD8365A)),
        AccentDef("Amber", Color(0xFFF5B342), Color(0xFFC27803)),
        AccentDef("Green", Color(0xFF5AD68A), Color(0xFF16A34A)),
        AccentDef("Orange", Color(0xFFFF9150), Color(0xFFD9540A)),
        AccentDef("Mono", Color(0xFFE6E8EC), Color(0xFF2A2F38))
    )
    const val MONO = 7

    /** 0 follow the system, 1 dark, 2 light. */
    var mode by mutableIntStateOf(0)
    var accentIx by mutableIntStateOf(0)
    /** Pure black in dark mode, for OLED screens. */
    var amoled by mutableStateOf(false)
    /** 0 soft glow behind the glass, 1 plain. */
    var bgStyle by mutableIntStateOf(0)
    /** 0 Frost: calm and quiet. 1 Glass: dark frosted glass. 2 Liquid: bright clear glass over a colourful blurred glow. */
    var style by mutableIntStateOf(0)
    /** Corner size: 0 sharp, 1 soft, 2 round. */
    var round by mutableIntStateOf(1)
    var dense by mutableStateOf(false)
    var animated by mutableStateOf(true)
    /** Real blur of what is behind the floating panels, on Android 12 and newer. See [Glassy]. */
    var realBlur by mutableStateOf(false)
    /** Glass strength multiplier, 0.6 to 1.6 */
    var glass by mutableFloatStateOf(1f)
    var systemDark by mutableStateOf(true)

    /** Mono accent: no colour at all, black and white with grey. */
    val simple: Boolean get() = accentIx == MONO

    /** Following the system. */
    var auto: Boolean
        get() = mode == 0
        set(v) { mode = if (v) 0 else if (systemDark) 1 else 2 }

    /** The Glass and Liquid styles are always dark, like a night screen. Frost follows the mode. */
    val isDark: Boolean get() = if (style >= 1) true else when (mode) { 1 -> true; 2 -> false; else -> systemDark }

    /** Scales a corner radius to the chosen corner size. */
    fun r(radius: Dp): Dp = radius * (when (round) { 0 -> 0.5f; 2 -> 1.15f; else -> 0.85f })

    /** Scales a padding to the chosen density. */
    fun p(v: Dp): Dp = if (dense) v * 0.8f else v

    /** The same colour with its hue turned by [deg] degrees and kept lively. Liquid uses it for the neighbouring glows. */
    private fun hueShift(c: Color, deg: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hsv[0] = (hsv[0] + deg + 360f) % 360f
        hsv[1] = hsv[1].coerceIn(0.5f, 0.95f)
        hsv[2] = hsv[2].coerceIn(0.75f, 1f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun build(dark: Boolean, ax: AccentDef, black: Boolean, plain: Boolean, name: String, glassy: Boolean = false, liquid: Boolean = false): Pal {
        val acc = if (dark) ax.dark else ax.light
        val cool = if (dark) Color(0xFF3A4766) else Color(0xFFB4C2E2)
        if (liquid) {
            // Liquid: a deep night blue, glows of the accent and its two neighbours, bright clear glass with a glossy edge
            val o2 = if (ax === accents[MONO]) acc else hueShift(acc, 75f)
            val o3 = if (ax === accents[MONO]) acc else hueShift(acc, -75f)
            return Pal(
                name, true, plain, Color(0xFFF8F9FF), Color(0xFFB0B5D0), Color(0xFF15172B), acc,
                Color(0xFF080A1C), Color(0xFF0B0E2A), Color(0xFF080A1A),
                acc, o2, o3, 0.5f,
                Grad(acc, acc), Grad(acc, acc),
                0.17f, 0.07f, 0.55f, 0.08f, 0.30f, true, true, true
            )
        }
        if (glassy) {
            // MeeTube style: nearly black, a soft glow of the accent in the upper left, thin bright edges, white icons
            val deep = Color(acc.red * 0.32f, acc.green * 0.32f, acc.blue * 0.32f, 1f)
            return Pal(
                name, true, plain, Color(0xFFF5F5F7), Color(0xFF9B9BA3), Color(0xFF17171A), acc,
                Color(0xFF050506), Color(0xFF09080A), Color(0xFF050506),
                acc, deep, deep, 0.34f,
                Grad(acc, acc), Grad(acc, acc),
                0.075f, 0.030f, 0.28f, 0.05f, 0.14f, true, true
            )
        }
        return if (dark) Pal(
            name, true, plain, Color(0xFFF3F5F8), Color(0xFF8E97A6), Color(0xFF161A21), acc,
            if (black) Color(0xFF000000) else Color(0xFF090B0F), if (black) Color(0xFF020305) else Color(0xFF0D1117), if (black) Color(0xFF000000) else Color(0xFF0A0D12),
            acc, cool, acc, 0.26f,
            Grad(acc, acc), Grad(acc, acc),
            0.10f, 0.045f, 0.22f, 0.05f, 0.12f, true
        ) else Pal(
            name, false, plain, Color(0xFF0E1218), Color(0xFF5E6877), Color(0xFFFFFFFF), acc,
            Color(0xFFF3F5F8), Color(0xFFECEFF4), Color(0xFFF4F6F9),
            acc, cool, acc, 0.20f,
            Grad(acc, acc), Grad(acc, acc),
            0.07f, 0.03f, 0.20f, 0.05f, 0.10f, true
        )
    }

    /** Fixed looks for code that needs a given one, such as the game panel, which is always dark. */
    val themes: List<Pal> = listOf(
        build(true, accents[0], false, false, "Dark"),
        build(true, accents[0], true, true, "Pure black"),
        build(false, accents[0], false, true, "Pure white"),
        build(true, accents[MONO], true, true, "Simple dark"),
        build(false, accents[MONO], false, true, "Simple light")
    )
    const val PURE_BLACK = 1
    const val PURE_WHITE = 2

    private var cached: Pal? = null
    private var cachedKey = -1

    /** The look in use now. Built again only when a choice changes. */
    val cur: Pal get() {
        val dark = isDark
        val key = (if (dark) 1 else 0) or (accentIx shl 1) or (if (amoled) 1 shl 8 else 0) or (if (bgStyle == 1) 1 shl 9 else 0) or (style shl 10)
        val c = cached
        if (c != null && cachedKey == key) return c
        val ax = accents[accentIx.coerceIn(0, accents.size - 1)]
        val p = build(
            dark, ax, dark && amoled && style == 0, bgStyle == 1,
            when (style) { 2 -> "Liquid"; 1 -> "Glass dark"; else -> if (dark) "Frost dark" else "Frost light" },
            style >= 1, style == 2
        )
        cached = p
        cachedKey = key
        return p
    }

    fun load(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        mode = LockStore.int(ctx, "ui_mode", 0).coerceIn(0, 2)
        val legacyMono = LockStore.bool(ctx, "ui_simple", false)
        accentIx = LockStore.int(ctx, "ui_accent", if (legacyMono) MONO else 0).coerceIn(0, accents.size - 1)
        amoled = LockStore.bool(ctx, "ui_black", false)
        bgStyle = LockStore.int(ctx, "ui_bg", 0).coerceIn(0, 1)
        style = LockStore.int(ctx, "ui_style", 1).coerceIn(0, 2)
        round = LockStore.int(ctx, "ui_round", 1).coerceIn(0, 2)
        dense = LockStore.bool(ctx, "ui_dense", false)
        animated = LockStore.bool(ctx, "anim_bg", true)
        realBlur = LockStore.bool(ctx, "glass_blur", false)
        glass = LockStore.int(ctx, "glass_x", 100).coerceIn(60, 160) / 100f
    }
}

val TextHi: Color get() = Palette.cur.textHi
val TextLo: Color get() = Palette.cur.textLo
val Tint: Color get() = Palette.cur.tint
val Accent: Color get() = Palette.cur.accent
val DialogBg: Color get() = Palette.cur.dialog
val Line: Color get() = Tint.copy(alpha = if (Palette.cur.dark) 0.12f else 0.10f)
val Surf2: Color get() = Tint.copy(alpha = if (Palette.cur.dark) 0.07f else 0.05f)

/** Text and icons that sit on the accent colour. */
val Ink: Color get() = if (Palette.cur.dark) Color(0xFF07111C) else Color.White
val Accent2: Color get() = Palette.cur.accent
val Warn = Color(0xFFF2B35E)
val Danger = Color(0xFFF0788A)

/** Brand colours follow the accent. Only status colours (green, amber, red) stay fixed. */
val GTeal: Grad get() = Palette.cur.primary
val GViolet: Grad get() = Palette.cur.primary
val GGreen: Grad get() = if (Palette.simple) Palette.cur.primary else Grad(Color(0xFF5FD39A), Color(0xFF5FD39A))
val GFire: Grad get() = if (Palette.simple) Palette.cur.primary else Grad(Color(0xFFF2B35E), Color(0xFFF2B35E))
val GPink: Grad get() = Palette.cur.primary
val GBlue: Grad get() = Palette.cur.primary
val GCyan: Grad get() = Palette.cur.primary
val GRed: Grad get() = if (Palette.simple) Palette.cur.primary else Grad(Color(0xFFF0788A), Color(0xFFF0788A))

/** Backdrop for every screen: a calm base with a few soft glows that drift slowly. Plain style has none. */
@Composable
fun Aurora(content: @Composable BoxScope.() -> Unit) {
    val pal = Palette.cur
    val p: State<Float> = if (!pal.flat && Palette.animated) {
        rememberInfiniteTransition(label = "aurora").animateFloat(
            0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing), RepeatMode.Reverse), label = "p"
        )
    } else remember { mutableFloatStateOf(0.5f) }
    val base = if (pal.flat) Modifier.background(pal.bg1)
    else Modifier.background(Brush.verticalGradient(listOf(pal.bg1, pal.bg2, pal.bg3)))
    Box(Modifier.fillMaxSize().then(base)) {
        if (!pal.flat) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val t = p.value
                fun orb(col: Color, a: Float, cx: Float, cy: Float, r: Float) {
                    drawCircle(
                        Brush.radialGradient(listOf(col.copy(alpha = a), Color.Transparent), center = Offset(cx, cy), radius = r),
                        radius = r, center = Offset(cx, cy)
                    )
                }
                val k = (if (pal.dark) 1f else 0.8f) * (if (pal.vivid) 1.15f else 1f)
                orb(pal.orb1, (0.30f * k).coerceAtMost(0.85f), w * (0.05f + 0.30f * t), h * 0.04f, w * 0.85f)
                orb(pal.orb2, (0.34f * k).coerceAtMost(0.85f), w * (1.00f - 0.30f * t), h * 0.44f, w * 0.75f)
                orb(pal.orb3, (0.22f * k).coerceAtMost(0.85f), w * (0.10f + 0.25f * t), h * (0.98f - 0.08f * t), w * 0.9f)
                if (pal.liquid) {
                    // Liquid: two more glows that drift the other way, and a soft light from the top edge, so the glass has colour to catch
                    orb(pal.orb2, 0.30f, w * (0.20f + 0.45f * (1f - t)), h * (0.30f + 0.10f * t), w * 0.60f)
                    orb(pal.orb3, 0.28f, w * (0.85f - 0.40f * t), h * (0.72f - 0.10f * t), w * 0.65f)
                    orb(Color.White, 0.07f, w * 0.5f, -h * 0.05f, w * 1.1f)
                }
            }
        }
        content()
    }
}

@Composable
fun AshuTheme(content: @Composable () -> Unit) {
    val pal = Palette.cur
    val scheme = if (pal.dark) darkColorScheme(
        primary = Accent, onPrimary = Ink, secondary = Accent2, background = Color.Transparent, onBackground = TextHi,
        surface = DialogBg, onSurface = TextHi, surfaceVariant = Surf2, onSurfaceVariant = TextLo, error = Danger, outline = Line
    ) else lightColorScheme(
        primary = Accent, onPrimary = Color.White, secondary = Accent2, background = Color.Transparent, onBackground = TextHi,
        surface = DialogBg, onSurface = TextHi, surfaceVariant = Surf2, onSurfaceVariant = TextLo, error = Danger, outline = Line
    )
    MaterialTheme(colorScheme = scheme) {
        ProvideTextStyle(LocalTextStyle.current.copy(fontFamily = AppFont)) { content() }
    }
}
