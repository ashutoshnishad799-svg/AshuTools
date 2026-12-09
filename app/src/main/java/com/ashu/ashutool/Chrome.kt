/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** The one font of the app: Inter, kept to the letters and signs the app uses, so it adds very little to the size. */
val AppFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

/** A widget tap can ask the app to open on a page. */
object NavRequest {
    var page by mutableStateOf<P?>(null)

    fun take(i: Intent?) {
        val n = i?.getStringExtra("page") ?: return
        page = P.entries.firstOrNull { it.name == n }
        i.removeExtra("page")
    }
}

/** Opens the side menu. Provided by the app, used by the menu button wherever it sits. */
val LocalMenu = compositionLocalOf<() -> Unit> { {} }

/** Goes up one screen. Null on a main screen, so the screen shows the menu button instead of a back arrow. */
val LocalUp = compositionLocalOf<(() -> Unit)?> { null }

/** Opens any screen of the app. */
val LocalGo = compositionLocalOf<(P) -> Unit> { {} }

/** Height of the floating bottom bar, so lists can end above it. */
val LocalNavPad = compositionLocalOf { 0.dp }

/** Cards of a page that has just opened rise in one after the other. Cards that scroll in later just appear. */
class EntranceState(val born: Long = android.os.SystemClock.uptimeMillis()) { var count = 0 }

val LocalEntrance = compositionLocalOf<EntranceState?> { null }

/** A copy of what is on screen, so floating bars can show it blurred behind them. */
class Backdrop(val layer: GraphicsLayer) {
    var pos: Offset = Offset.Zero
}

val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

/**
 * Frosted glass for the bars and panels that float over the page. On Android 12 and newer it shows a blurred copy of the page
 * behind it. On older phones it is a calm, nearly solid surface.
 */
@Composable
fun Frost(modifier: Modifier = Modifier, shape: Shape, strength: Float = -1f, content: @Composable BoxScope.() -> Unit) {
    val pal = Palette.cur
    val bd = LocalBackdrop.current
    val blur = Build.VERSION.SDK_INT >= 31 && bd != null
    var mine by remember { mutableStateOf(Offset.Zero) }
    // strength is how solid the veil is, 0 to 1. Without a number the veil is light with blur and nearly solid without it.
    val a = if (strength >= 0f) strength else if (blur) (if (pal.liquid) 0.26f else if (pal.vivid) 0.34f else 0.55f) else 0.95f
    val veil = if (pal.dark) pal.bg1.copy(alpha = a) else Color.White.copy(alpha = a)
    val rim = if (pal.dark) Color.White.copy(alpha = if (pal.liquid) 0.34f else if (pal.vivid) 0.24f else 0.14f) else Color.White.copy(alpha = 0.85f)
    Box(modifier.clip(shape).onGloballyPositioned { mine = it.positionInRoot() }) {
        if (blur && bd != null) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer { renderEffect = BlurEffect(44f, 44f, TileMode.Clamp) }
                    .drawBehind { translate(bd.pos.x - mine.x, bd.pos.y - mine.y) { drawLayer(bd.layer) } }
            )
        }
        Box(Modifier.matchParentSize().background(veil).border(1.dp, rim, shape))
        content()
    }
}

@Composable
fun MenuButton(modifier: Modifier = Modifier) {
    val open = LocalMenu.current
    Box(modifier) { CircleBtn(Icons.Outlined.Menu, "Menu", open) }
}

/** The groups of the side menu. Each entry is a screen of the app. */
private val DRAWER: List<Pair<String, List<P>>> = listOf(
    "Overview" to listOf(P.HOME, P.FIND),
    "Apps" to listOf(P.MANAGER, P.APPREMOVE, P.APPCLEAN, P.LOCK, P.HIDE, P.NETWORK, P.USAGE),
    "System" to listOf(P.CPU, P.CPUCTRL, P.THERMAL, P.MEMORY, P.SWAP, P.PROCESSES, P.STORAGE, P.HEALTH, P.DISPLAY, P.DEVICE, P.LOGS, P.WAKE, P.WIFI),
    "Battery" to listOf(P.BATTERY, P.POWER, P.NOTIFY),
    "More" to listOf(P.GAMES, P.CALLS, P.ISLAND, P.SOUND, P.WIDGETS),
    "Customize" to listOf(P.EDITHOME, P.LOOK, P.SETTINGS)
)

/** A small round button, for the corner of a panel. */
@Composable
private fun MiniBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.bounceClick(onClick = onClick).size(36.dp).clip(CircleShape).background(Surf2).border(1.dp, Line, CircleShape),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = TextHi, modifier = Modifier.size(18.dp)) }
}

/**
 * The side menu. It opens and closes with one moving value, so the close is as visible as the open: the panel slides
 * back out to the left and the dim behind it fades away. It closes with the cross, a tap outside, or back.
 */
@Composable
fun SideMenu(open: Boolean, root: Boolean?, current: P, onGo: (P) -> Unit, onClose: () -> Unit) {
    val p by animateFloatAsState(
        if (open) 1f else 0f, tween(if (open) 320 else 260, easing = FastOutSlowInEasing), label = "drawer"
    )
    if (p <= 0.001f && !open) return
    val width = 304.dp
    val widthPx = with(LocalDensity.current) { width.toPx() }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = p }.background(Color.Black.copy(alpha = 0.50f))
                .pointerInput(Unit) { detectTapGestures { onClose() } }
        )
        Frost(
            Modifier.width(width).fillMaxHeight().offset { IntOffset((-(1f - p) * widthPx).roundToInt(), 0) },
            RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp), if (Palette.style >= 1) 0.66f else 0.90f
        ) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 16.dp)
            ) {
                // The name has a line of its own, so it never breaks into two lines. The root state sits under it.
                Row(Modifier.padding(start = 6.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    GradIcon(Icons.Outlined.Bolt, GTeal, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Credits.APP, color = TextHi, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Text("Version ${BuildConfig.VERSION_NAME}", color = TextLo, fontSize = 12.sp, maxLines = 1)
                    }
                    MiniBtn(Icons.Outlined.Close, "Close menu", onClose)
                }
                Row(Modifier.padding(start = 6.dp, top = 12.dp, bottom = 2.dp)) { RootChip(root) }
                var n = 0
                for ((title, items) in DRAWER) {
                    Text(
                        title.uppercase(), color = TextLo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 10.dp, top = 16.dp, bottom = 4.dp)
                    )
                    for (pg in items) MenuRow(pg, pg == current, n++, p) { onGo(pg) }
                }
                Spacer(Modifier.height(12.dp))
                CreditFooter()
            }
        }
    }
}

@Composable
private fun MenuRow(p: P, selected: Boolean, index: Int, progress: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(Palette.r(18.dp))
    // The rows come in a little after the panel, one after the other, and leave with it
    val start = (index * 0.012f).coerceAtMost(0.35f)
    val k = ((progress - start) / (1f - start)).coerceIn(0f, 1f)
    Row(
        Modifier.graphicsLayer { alpha = k; translationX = (1f - k) * -24f }
            .fillMaxWidth().bounceClick(onClick = onClick).clip(shape)
            .background(if (selected) (if (Palette.cur.vivid) Color.White.copy(alpha = 0.12f) else Accent.copy(alpha = 0.16f)) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val hot = if (Palette.cur.vivid) TextHi else Accent
        Icon(p.icon, null, tint = if (selected) hot else TextLo, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(p.label, color = if (selected) hot else TextHi, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
