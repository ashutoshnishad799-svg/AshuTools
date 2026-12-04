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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
fun Frost(modifier: Modifier = Modifier, shape: Shape, content: @Composable BoxScope.() -> Unit) {
    val pal = Palette.cur
    val bd = LocalBackdrop.current
    val blur = Build.VERSION.SDK_INT >= 31 && bd != null
    var mine by remember { mutableStateOf(Offset.Zero) }
    val veil = if (pal.dark) {
        if (blur) pal.bg1.copy(alpha = 0.50f) else pal.bg2.copy(alpha = 0.95f)
    } else {
        if (blur) Color.White.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.94f)
    }
    val rim = if (pal.dark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f)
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
    "Overview" to listOf(P.HOME),
    "Apps" to listOf(P.MANAGER, P.APPREMOVE, P.APPCLEAN, P.LOCK, P.HIDE, P.NETWORK, P.USAGE),
    "System" to listOf(P.CPU, P.CPUCTRL, P.THERMAL, P.MEMORY, P.SWAP, P.PROCESSES, P.STORAGE, P.DISPLAY, P.DEVICE),
    "Battery" to listOf(P.BATTERY, P.POWER, P.NOTIFY),
    "More" to listOf(P.GAMES, P.CALLS, P.ISLAND, P.SOUND, P.WIDGETS),
    "Customize" to listOf(P.EDITHOME, P.LOOK, P.SETTINGS)
)

/** The side menu. Slides in from the left over frosted glass, closes on a tap outside or back. */
@Composable
fun SideMenu(open: Boolean, root: Boolean?, current: P, onGo: (P) -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).pointerInput(Unit) { detectTapGestures { onClose() } })
        }
        AnimatedVisibility(
            open,
            enter = slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(160))
        ) {
            Frost(Modifier.width(316.dp).fillMaxHeight(), RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)) {
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                        .verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 18.dp)
                ) {
                    // The name has a line of its own, so it never breaks into two lines. The root state sits under it.
                    Row(Modifier.padding(start = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GradIcon(Icons.Outlined.Bolt, GTeal, 46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Credits.APP, color = TextHi, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            Text("Version ${BuildConfig.VERSION_NAME}", color = TextLo, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Row(Modifier.padding(start = 6.dp, top = 12.dp, bottom = 4.dp)) { RootChip(root) }
                    var n = 0
                    for ((title, items) in DRAWER) {
                        Text(
                            title.uppercase(), color = TextLo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp,
                            modifier = Modifier.padding(start = 10.dp, top = 18.dp, bottom = 6.dp)
                        )
                        for (p in items) MenuRow(p, p == current, n++, open) { onGo(p) }
                    }
                    Spacer(Modifier.height(16.dp))
                    CreditFooter()
                }
            }
        }
    }
}

@Composable
private fun MenuRow(p: P, selected: Boolean, index: Int, open: Boolean, onClick: () -> Unit) {
    val a by animateFloatAsState(if (open) 1f else 0f, tween(300, delayMillis = 60 + index * 18, easing = FastOutSlowInEasing), label = "menurow")
    val shape = RoundedCornerShape(Palette.r(18.dp))
    Row(
        Modifier.graphicsLayer { alpha = a; translationX = (1f - a) * -28f }
            .fillMaxWidth().bounceClick(onClick = onClick).clip(shape)
            .background(if (selected) Accent.copy(alpha = 0.16f) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(p.icon, null, tint = if (selected) Accent else TextLo, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(p.label, color = if (selected) Accent else TextHi, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
