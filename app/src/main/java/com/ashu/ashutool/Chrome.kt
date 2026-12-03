/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import android.content.Intent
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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

/** Height of the floating bottom bar, so lists can end above it. */
val LocalNavPad = compositionLocalOf { 0.dp }

/** Cards of a page that has just opened rise in one after the other. Cards that scroll in later just appear. */
class EntranceState(val born: Long = android.os.SystemClock.uptimeMillis()) { var count = 0 }

val LocalEntrance = compositionLocalOf<EntranceState?> { null }

@Composable
fun MenuButton(modifier: Modifier = Modifier) {
    val open = LocalMenu.current
    Box(
        modifier.bounceClick(onClick = open).size(42.dp).clip(RoundedCornerShape(14.dp)).background(Surf2).border(1.dp, Line, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Outlined.Menu, "Menu", tint = TextHi, modifier = Modifier.size(22.dp)) }
}

private class Entry(val page: P, val title: String, val line: String)

private val SECTIONS: List<Pair<String, List<Entry>>> = listOf(
    "Monitor" to listOf(
        Entry(P.HOME, "Home", "Quick actions and the live state of your phone"),
        Entry(P.BATTERY, "Battery and power", "Health, drain, charging and power tools"),
        Entry(P.CPU, "CPU and heat", "Speed, governor, cores and temperature"),
        Entry(P.MEMORY, "Memory and tasks", "RAM, running apps and storage")
    ),
    "Control" to listOf(
        Entry(P.MANAGER, "Apps", "Manage, lock, hide and block network"),
        Entry(P.GAMES, "Games", "Game mode, sidebar and performance"),
        Entry(P.CALLS, "Calls", "A small floating call control"),
        Entry(P.USAGE, "Usage", "Screen time and what used your battery")
    ),
    "Style" to listOf(
        Entry(P.ISLAND, "Island", "Notifications and media on the top"),
        Entry(P.SOUND, "Volume", "A clean volume panel and sound modes"),
        Entry(P.NOTIFY, "Alerts", "The live notification and its lines"),
        Entry(P.WIDGETS, "Widgets", "Home screen widgets, tiles and tools"),
        Entry(P.SETTINGS, "Settings", "Look, permissions, display and device")
    )
)

/** The side menu: every part of the app with one line about it. Slides in from the left, closes on a tap outside or back. */
@Composable
fun SideMenu(open: Boolean, root: Boolean?, current: P, onGo: (P) -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).pointerInput(Unit) { detectTapGestures { onClose() } })
        }
        AnimatedVisibility(
            open,
            enter = slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(200)),
            exit = slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(160))
        ) {
            val shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            Column(
                Modifier.width(312.dp).fillMaxHeight().clip(shape).background(DialogBg).border(1.dp, Line, shape)
                    .statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 16.dp)
            ) {
                Row(Modifier.padding(start = 6.dp, end = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    GradIcon(Icons.Outlined.Bolt, GTeal, 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Credits.APP, color = TextHi, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Version ${BuildConfig.VERSION_NAME}", color = TextLo, fontSize = 12.sp)
                    }
                    RootChip(root)
                }
                var n = 0
                for ((title, items) in SECTIONS) {
                    Text(
                        title.uppercase(), color = TextLo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 6.dp)
                    )
                    for (e in items) {
                        MenuRow(e, e.page.tab == current.tab, n++, open) { onGo(e.page) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                CreditFooter()
            }
        }
    }
}

@Composable
private fun MenuRow(e: Entry, selected: Boolean, index: Int, open: Boolean, onClick: () -> Unit) {
    val a by animateFloatAsState(if (open) 1f else 0f, tween(300, delayMillis = 70 + index * 28, easing = FastOutSlowInEasing), label = "menurow")
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.graphicsLayer { alpha = a; translationX = (1f - a) * -36f }
            .fillMaxWidth().bounceClick(onClick = onClick).clip(shape)
            .background(if (selected) Accent.copy(alpha = 0.14f) else Color.Transparent)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GradIcon(e.page.icon, GTeal, 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, color = if (selected) Accent else TextHi, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(e.line, color = TextLo, fontSize = 11.sp, maxLines = 2)
        }
    }
}
