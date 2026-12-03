/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.geometry.Offset
import android.os.Build
import android.content.Intent
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.load(this)
        applyBars(this)
        // Without root nobody grants this for us: on Android 13 and newer the live notification needs it to show at all
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        NavRequest.take(intent)
        val modified = Integrity.tampered(this)
        setContent { AshuTheme { Aurora { if (modified) TamperedScreen() else AshuApp(P.HOME) } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        NavRequest.take(intent)
    }

    override fun onStart() {
        super.onStart()
        Monitor.uiVisible = true
        Monitor.kick(this)
    }

    override fun onStop() {
        Monitor.uiVisible = false
        super.onStop()
    }
}

private fun applyBars(a: ComponentActivity) {
    val dark = Palette.cur.dark
    val style = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
    a.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}

/** One entry per tab, in the order they appear in the bottom bar. */
enum class P(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    GAMES("Games", Icons.Outlined.SportsEsports),
    CALLS("Calls", Icons.Outlined.Call),
    CPU("CPU", Icons.Outlined.Memory),
    MEMORY("Memory", Icons.Outlined.DeveloperBoard),
    BATTERY("Battery", Icons.Outlined.BatteryChargingFull),
    THERMAL("Thermal", Icons.Outlined.Thermostat),
    USAGE("Usage", Icons.Outlined.QueryStats),
    MANAGER("Apps", Icons.Outlined.Apps),
    LOCK("Lock", Icons.Outlined.Lock),
    HIDE("Hide", Icons.Outlined.VisibilityOff),
    NETWORK("Network", Icons.Outlined.NetworkCheck),
    PROCESSES("Tasks", Icons.Outlined.Terminal),
    NOTIFY("Alerts", Icons.Outlined.Notifications),
    DISPLAY("Display", Icons.Outlined.PhoneAndroid),
    STORAGE("Storage", Icons.Outlined.SdStorage),
    POWER("Power", Icons.Outlined.PowerSettingsNew),
    DEVICE("Device", Icons.Outlined.Info),
    SETTINGS("Settings", Icons.Outlined.Settings),
    ISLAND("Island", Icons.Outlined.BlurOn),
    SOUND("Sound", Icons.Outlined.MusicNote),
    WIDGETS("Widgets", Icons.Outlined.Widgets)
}

/**
 * The bottom bar has six groups instead of nineteen tabs. Each group holds the tools that belong together,
 * and the pages of a group are chosen with the small tabs above the page.
 */
enum class G(val label: String, val icon: ImageVector, val pages: List<P>) {
    HOME("Home", Icons.Outlined.Home, listOf(P.HOME)),
    ISLAND("Island", Icons.Outlined.BlurOn, listOf(P.ISLAND, P.SOUND)),
    GAMES("Games", Icons.Outlined.SportsEsports, listOf(P.GAMES, P.CALLS, P.USAGE)),
    PHONE("Phone", Icons.Outlined.Memory, listOf(P.BATTERY, P.CPU, P.MEMORY)),
    MORE("More", Icons.Outlined.Apps, listOf(P.MANAGER, P.NOTIFY, P.WIDGETS, P.SETTINGS));

    companion object {
        fun of(p: P): G = entries.first { p.tab in it.pages }
    }
}

/**
 * Pages that belong together are one tab with small tabs inside, so nothing is scattered:
 * Apps (manage, lock, hide, network), Battery (battery, power), CPU (CPU, thermal), Memory (memory, tasks, storage),
 * Settings (settings, display, device).
 */
val P.tab: P
    get() = when (this) {
        P.POWER -> P.BATTERY
        P.THERMAL -> P.CPU
        P.PROCESSES, P.STORAGE -> P.MEMORY
        P.LOCK, P.HIDE, P.NETWORK -> P.MANAGER
        P.DISPLAY, P.DEVICE -> P.SETTINGS
        else -> this
    }

fun hubOf(tab: P): List<P> = when (tab) {
    P.MANAGER -> listOf(P.MANAGER, P.LOCK, P.HIDE, P.NETWORK)
    P.BATTERY -> listOf(P.BATTERY, P.POWER)
    P.CPU -> listOf(P.CPU, P.THERMAL)
    P.MEMORY -> listOf(P.MEMORY, P.PROCESSES, P.STORAGE)
    P.SETTINGS -> listOf(P.SETTINGS, P.DISPLAY, P.DEVICE)
    else -> listOf(tab)
}

@Composable
fun AshuApp(start: P) {
    val ctx = LocalContext.current
    var root by remember { mutableStateOf<Boolean?>(null) }
    var page by remember { mutableStateOf(start) }
    // The page each group was on last, so coming back to a group lands where you left it
    val lastOf = remember { mutableStateMapOf<G, P>() }
    LaunchedEffect(page) { lastOf[G.of(page)] = page }

    LaunchedEffect(Unit) {
        val ok = withContext(Dispatchers.IO) { Root.isGranted().also { if (it) Root.bootstrap(ctx) } }
        root = ok
        Monitor.start(ctx)
        if (ok) ContextCompat.startForegroundService(ctx, Intent(ctx, MonitorService::class.java))
    }
    LaunchedEffect(Palette.mode) { (ctx as? ComponentActivity)?.let { applyBars(it) } }
    BackHandler(enabled = page != P.HOME) { page = P.HOME }
    val sysDark = isSystemInDarkTheme()
    LaunchedEffect(sysDark) { Palette.systemDark = sysDark }
    val protect = LockStore.bool(ctx, "protect_self", true) && LockStore.hasCred(ctx)
    var authed by remember { mutableStateOf(false) }
    val act = ctx as? ComponentActivity
    DisposableEffect(act) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_STOP) authed = false }
        act?.lifecycle?.addObserver(obs)
        onDispose { act?.lifecycle?.removeObserver(obs) }
    }

    if (protect && !authed) {
        LockPanel(null, 0f, onOk = { authed = true }, onCancel = { act?.finish() }, title = "Ashutool")
    } else {
        val group = G.of(page)
        // What is on screen is recorded once, so the bottom bar can show a blurred copy of what is behind it
        val layer = rememberGraphicsLayer()
        var contentPos by remember { mutableStateOf(Offset.Zero) }
        var navPx by remember { mutableIntStateOf(0) }
        var menu by remember { mutableStateOf(false) }
        val dens = LocalDensity.current
        LaunchedEffect(NavRequest.page) { NavRequest.page?.let { page = it; NavRequest.page = null } }
        BackHandler(enabled = menu) { menu = false }
        CompositionLocalProvider(LocalMenu provides { menu = true }, LocalNavPad provides with(dens) { navPx.toDp() }) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize()
                        .onGloballyPositioned { contentPos = it.positionInRoot() }
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        }
                ) {
                    // A group with several pages shows its small tabs under the status bar. The page below then
                    // does not add the status bar space a second time.
                    if (group.pages.size > 1) {
                        Box(Modifier.statusBarsPadding()) { GroupTabs(group, page) { page = it } }
                    }
                    Box(Modifier.weight(1f).then(if (group.pages.size > 1) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
                        AnimatedContent(
                            targetState = page,
                            modifier = Modifier.fillMaxSize(),
                            transitionSpec = {
                                fun order(x: P) = G.of(x).ordinal * 100 + G.of(x).pages.indexOf(x.tab) * 10 + hubOf(x.tab).indexOf(x)
                                val dir = if (order(targetState) > order(initialState)) 1 else -1
                                (slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it * dir / 3 } + fadeIn(tween(260))) togetherWith
                                    (slideOutHorizontally(tween(260)) { -it * dir / 4 } + fadeOut(tween(180)))
                            },
                            label = "tabs"
                        ) { p -> PageHost(p, root) { page = it } }
                    }
                }
                GlassNavBar(group, layer, contentPos, Modifier.align(Alignment.BottomCenter), { navPx = it }) { g ->
                    page = lastOf[g] ?: g.pages.first()
                }
                SideMenu(menu, root, page, { p -> menu = false; page = p }, { menu = false })
            }
        }
    }
}

@Composable
private fun PageHost(p: P, root: Boolean?, go: (P) -> Unit) {
    val hub = hubOf(p.tab)
    if (hub.size > 1) {
        Column(Modifier.fillMaxSize()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(hub) { q -> Chip(q.label, q == p, GBlue) { go(q) } }
            }
            Box(Modifier.weight(1f)) { PageBody(p, root, go) }
        }
    } else PageBody(p, root, go)
}

@Composable
private fun PageBody(p: P, root: Boolean?, go: (P) -> Unit) {
    when (p) {
        P.HOME -> HomePage(root, go)
        P.GAMES -> GamesPage()
        P.CALLS -> CallsPage()
        P.CPU -> CpuPage()
        P.MEMORY -> MemoryPage()
        P.BATTERY -> BatteryPage()
        P.THERMAL -> ThermalPage()
        P.USAGE -> UsagePage()
        P.MANAGER -> ManagerPage()
        P.LOCK -> LockPage()
        P.HIDE -> HidePage()
        P.NETWORK -> NetworkPage()
        P.PROCESSES -> ProcessesPage()
        P.NOTIFY -> NotifyPage()
        P.DISPLAY -> DisplayPage()
        P.STORAGE -> StoragePage()
        P.POWER -> PowerPage()
        P.DEVICE -> DevicePage()
        P.SETTINGS -> SettingsPage()
        P.ISLAND -> IslandPage()
        P.SOUND -> SoundPage()
        P.WIDGETS -> WidgetsPage()
    }
}

/** The small tabs of a group, for example CPU, Memory and Thermal under Monitor. */
@Composable
private fun GroupTabs(g: G, page: P, onSelect: (P) -> Unit) {
    val state = rememberLazyListState()
    LaunchedEffect(page) { state.animateScrollToItem(g.pages.indexOf(page.tab).coerceAtLeast(0)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        MenuButton(Modifier.padding(start = 16.dp))
        LazyRow(
            state = state,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(g.pages) { p -> Chip(p.label, p == page.tab, GTeal) { onSelect(p) } }
        }
    }
}

/**
 * Floating glass bar with the groups. On Android 12 and newer it shows a blurred copy of the page behind it, like frosted glass;
 * on older phones it is a clear tinted bar. The group you are on is a lit pill with its name, the others are icons.
 */
@Composable
fun GlassNavBar(
    selected: G, layer: GraphicsLayer, contentPos: Offset, modifier: Modifier = Modifier,
    onHeight: (Int) -> Unit, onSelect: (G) -> Unit
) {
    val pal = Palette.cur
    val shape = RoundedCornerShape(28.dp)
    var barPos by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).onSizeChanged { onHeight(it.height + 0) }) {
        Box(Modifier.fillMaxWidth().clip(shape).onGloballyPositioned { barPos = it.positionInRoot() }) {
            if (Build.VERSION.SDK_INT >= 31) {
                Box(
                    Modifier.matchParentSize()
                        .graphicsLayer { renderEffect = BlurEffect(38f, 38f, TileMode.Clamp) }
                        .drawBehind { translate(contentPos.x - barPos.x, contentPos.y - barPos.y) { drawLayer(layer) } }
                )
            }
            Box(
                Modifier.matchParentSize()
                    .background(Brush.verticalGradient(listOf(pal.tint.copy(alpha = if (pal.dark) 0.14f else 0.30f), pal.tint.copy(alpha = if (pal.dark) 0.05f else 0.16f))))
                    .background(if (pal.dark) Color.Black.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.25f))
                    .border(1.dp, Brush.linearGradient(listOf(pal.tint.copy(alpha = 0.42f), pal.tint.copy(alpha = 0.06f), pal.tint.copy(alpha = 0.22f))), shape)
            )
            Row(
                Modifier.fillMaxWidth().padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                G.entries.forEach { g ->
                    key(g) {
                        val wt by animateFloatAsState(if (g == selected) 2.15f else 1f, spring(dampingRatio = 0.78f, stiffness = 420f), label = "navw")
                        NavItem(g, g == selected, Modifier.weight(wt)) { onSelect(g) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItem(g: G, sel: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val pal = Palette.cur
    val a by animateFloatAsState(if (sel) 1f else 0f, tween(260), label = "nav")
    val col = lerp(TextLo, TextHi, a)
    val shape = RoundedCornerShape(21.dp)
    Row(
        modifier.bounceClick(onClick = onClick).clip(shape)
            .background(pal.tint.copy(alpha = 0.16f * a))
            .border(1.dp, pal.tint.copy(alpha = 0.26f * a), shape)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(g.icon, g.label, tint = col, modifier = Modifier.size(24.dp))
        if (a > 0.45f) {
            Spacer(Modifier.width(5.dp))
            Text(g.label, color = col.copy(alpha = ((a - 0.45f) / 0.55f).coerceIn(0f, 1f)), fontSize = 12.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
        }
    }
}
