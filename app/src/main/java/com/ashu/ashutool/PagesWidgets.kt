/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

@file:OptIn(ExperimentalLayoutApi::class)

package com.ashu.ashutool

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Widgets for the home screen, the extra quick settings tiles, and the tools of the live notification. */
@Composable
fun WidgetsPage() {
    val ctx = LocalContext.current
    var theme by remember { mutableIntStateOf(LockStore.int(ctx, "w_theme", 0)) }
    var alpha by remember { mutableFloatStateOf(LockStore.int(ctx, "w_alpha", 78).toFloat()) }
    var scale by remember { mutableFloatStateOf(LockStore.int(ctx, "w_scale", 100).toFloat()) }
    var hour by remember { mutableIntStateOf(LockStore.int(ctx, "w_hour", 0)) }
    var z1 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 1)) }
    var z2 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 2)) }
    val slots = remember { mutableStateListOf<String>().apply { for (i in 0 until 6) add(HomeWidgets.slot(ctx, i)) } }
    val acts = remember {
        mutableStateListOf<String>().apply {
            val l = NoticeKit.list(ctx)
            for (i in 0 until 3) add(l.getOrElse(i) { "" })
        }
    }

    Page("Widgets", "Home screen, control center, notification", GTeal, Icons.Outlined.Widgets) {
        item {
            Glass {
                Text("Home screen widgets", color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Press and hold the home screen, tap Widgets and look for Ashutool. Nine to choose from: clock (digital, analog, " +
                        "stacked, date card, world clock), system stats, battery, a tools grid with six buttons and a tools bar with four. " +
                        "They add nothing to the background. The clocks are drawn by the launcher itself.",
                    color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        item {
            Glass {
                SectionTitle("Widget look")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Dark", "Light", "Teal", "Clear").forEachIndexed { i, n ->
                        Chip(n, theme == i, GTeal) { theme = i; LockStore.setInt(ctx, "w_theme", i); HomeWidgets.refreshAll(ctx) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                SectionTitle("Background opacity", "${alpha.toInt()}%")
                StepSlider(alpha, 0f, 100f, { alpha = it }, {
                    LockStore.setInt(ctx, "w_alpha", alpha.toInt()); HomeWidgets.refreshAll(ctx)
                }, step = 5f)
                Spacer(Modifier.height(6.dp))
                SectionTitle("Text size", "${scale.toInt()}%")
                StepSlider(scale, 70f, 150f, { scale = it }, {
                    LockStore.setInt(ctx, "w_scale", scale.toInt()); HomeWidgets.refreshAll(ctx)
                }, step = 5f)
                Text("Clear has no background at all, only the text.", color = TextLo, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        item {
            Glass {
                SectionTitle("Clock")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Like the phone", "12 hour", "24 hour").forEachIndexed { i, n ->
                        Chip(n, hour == i, GTeal) { hour = i; LockStore.setInt(ctx, "w_hour", i); HomeWidgets.refreshAll(ctx) }
                    }
                }
            }
        }
        item {
            PrefSwitch("w_sec", false, Icons.Outlined.Schedule, GTeal, "Show seconds", "On the big digital clock") { HomeWidgets.refreshAll(ctx) }
        }
        item {
            Glass {
                SectionTitle("World clock", "your time first")
                SubLabel("Second row")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeWidgets.ZONES.forEach { (n, id) ->
                        Chip(n, z1 == id, GTeal) { z1 = id; LockStore.setStr(ctx, "w_z1", id); HomeWidgets.refreshAll(ctx) }
                    }
                }
                SubLabel("Third row")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeWidgets.ZONES.forEach { (n, id) ->
                        Chip(n, z2 == id, GTeal) { z2 = id; LockStore.setStr(ctx, "w_z2", id); HomeWidgets.refreshAll(ctx) }
                    }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Tools widget buttons", "tap one to change it")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 6) {
                        val a = HomeWidgets.action(slots[i]) ?: HomeWidgets.POOL[0]
                        Chip("${i + 1}  ${a.emoji} ${a.label}", true, GTeal) {
                            val idx = HomeWidgets.POOL.indexOfFirst { it.key == slots[i] }
                            val next = HomeWidgets.POOL[(idx + 1) % HomeWidgets.POOL.size].key
                            slots[i] = next
                            LockStore.setStr(ctx, "w_t$i", next)
                            HomeWidgets.refreshTools(ctx)
                        }
                    }
                }
                Text("The tools bar uses buttons 1 to 4. Most tools need root.", color = TextLo, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            Glass {
                Text("Control center tiles", color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Pull down the quick settings, tap the pencil and add: CPU (temperature on the tile, tap for every core), Clean RAM, " +
                        "Torch, Stay awake, Dark mode, Refresh rate, Show touches and Animations, next to 5G / 4G, Sound and Volume. " +
                        "Stay awake keeps the screen on for 30 minutes. Refresh rate goes through Auto and every rate your screen has. " +
                        "Animations goes 1x, 0.5x, off.",
                    color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        item {
            PrefSwitch(
                "n_cpu", false, Icons.Outlined.Thermostat, GRed, "CPU temperature notification",
                "A second notification, in the way of the battery one: temperature and load, every core with its speed, the hottest sensors"
            ) { if (!LockStore.bool(ctx, "n_cpu", false)) CpuNotice.cancel(ctx) else Monitor.kick(ctx) }
        }
        item {
            Glass {
                SectionTitle("Buttons on the live notification", "up to three")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 3) {
                        val k = acts[i]
                        val a = HomeWidgets.action(k)
                        Chip("${i + 1}  " + if (a == null) "None" else "${a.emoji} ${a.label}", a != null, GTeal) {
                            val seq = listOf("") + HomeWidgets.POOL.map { it.key }.filter { it != "app" }
                            val idx = seq.indexOf(k)
                            acts[i] = seq[(idx + 1) % seq.size]
                            LockStore.setStr(ctx, "na_list", acts.filter { it.isNotEmpty() }.joinToString(","))
                        }
                    }
                }
                Text("They show under the live notification within a few seconds.", color = TextLo, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        item {
            PrefSwitch(
                "stats_keep", true, Icons.Outlined.BatteryChargingFull, GGreen, "Keep stats when charging changes",
                "Screen on and screen off totals no longer start again when you plug or unplug. Reset them below when you want."
            )
        }
        item {
            Glass {
                GlassButton(Icons.Outlined.Restore, "Reset stats now") {
                    Session.reset(ctx)
                    toast(ctx, "Stats start again from now")
                }
            }
        }
    }
}
