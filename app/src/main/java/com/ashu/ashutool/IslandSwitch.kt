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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * The one place that switches the Dynamic Island on or off.
 *
 * The island is off by default. It is drawn by the accessibility service, and an accessibility service that is always on
 * can use more memory and warm the phone. So switching it on asks first (see [IslandWarning]), and switching it off really
 * switches it off: the island window goes, the media and notification listener stop, and the accessibility service is
 * turned off too, unless the app lock, a time limit, the reels blocker or a vault shortcut still need it.
 */
object IslandSwitch {
    fun isOn(ctx: Context): Boolean = LockStore.bool(ctx, "isl_on", false)

    /** Switches the island. Safe to call from the main thread, the slow part runs on its own thread. */
    fun set(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        IslandCfg.putBool(app, "isl_on", on)
        AshuAccessibility.instance?.islandRefresh()
        CallNames.set(app, CallNames.wanted(app))
        Thread {
            try {
                if (on) {
                    // Switching it on is the wish to use it, so the automatic start is on again too
                    LockStore.setBool(app, "use_a11y", true)
                    Watchdog.syncFlags(app)
                    if (Root.isGranted()) Root.ensureA11y(app)
                } else {
                    Watchdog.syncFlags(app)
                    if (!Root.a11yWanted(app) && Root.isGranted()) Root.setA11y(app, false)
                }
            } catch (_: Exception) {}
        }.start()
    }
}

/** Asked before the island is switched on. */
@Composable
fun IslandWarning(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg, titleContentColor = TextHi, textContentColor = TextLo,
        title = { Text("Turn on the Dynamic Island?") },
        text = {
            Text(
                "The island is drawn by an accessibility service that stays on all the time. On some phones that can mean:\n\n" +
                    "\u2022 more RAM used in the background\n" +
                    "\u2022 a warmer phone and a little more battery use\n" +
                    "\u2022 banking and payment apps that refuse to open while it is on (Ashutool pauses it for them when it can)\n\n" +
                    "Switch it off again at any time. Everything it started then stops, and the accessibility service is turned off too."
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Turn on", color = Accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now", color = TextLo) } }
    )
}
