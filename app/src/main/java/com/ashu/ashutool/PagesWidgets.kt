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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.unit.dp

/** Widgets for the home screen, the CPU readout, and the buttons of the live notification. */
@Composable
fun WidgetsPage() {
    val ctx = LocalContext.current
    var alpha by remember { mutableFloatStateOf(LockStore.int(ctx, "w_alpha", 70).toFloat()) }
    var scale by remember { mutableFloatStateOf(LockStore.int(ctx, "w_scale", 100).toFloat()) }
    var hour by remember { mutableIntStateOf(LockStore.int(ctx, "w_hour", 0)) }
    var z1 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 1)) }
    var z2 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 2)) }
    var cpuX by remember { mutableIntStateOf(LockStore.int(ctx, "cpu_x", 36)) }
    val slots = remember { mutableStateListOf<String>().apply { for (i in 0 until 6) add(HomeWidgets.slot(ctx, i)) } }
    val acts = remember {
        mutableStateListOf<String>().apply {
            val l = NoticeKit.list(ctx)
            for (i in 0 until 3) add(l.getOrElse(i) { "" })
        }
    }

    Page("Widgets", "Home screen and control center", GTeal, Icons.Outlined.Widgets) {
        item {
            Glass {
                SectionTitle("Home screen", "hold the home screen, tap Widgets")
                SectionTitle("Glass opacity", "${alpha.toInt()}%")
                StepSlider(alpha, 10f, 100f, { alpha = it }, {
                    LockStore.setInt(ctx, "w_alpha", alpha.toInt()); HomeWidgets.refreshAll(ctx)
                }, step = 5f)
                Spacer(Modifier.height(6.dp))
                SectionTitle("Text size", "${scale.toInt()}%")
                StepSlider(scale, 70f, 150f, { scale = it }, {
                    LockStore.setInt(ctx, "w_scale", scale.toInt()); HomeWidgets.refreshAll(ctx)
                }, step = 5f)
                SubLabel("Clock")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Like phone", "12 hour", "24 hour").forEachIndexed { i, n ->
                        Chip(n, hour == i, GTeal) { hour = i; LockStore.setInt(ctx, "w_hour", i); HomeWidgets.refreshAll(ctx) }
                    }
                }
            }
        }
        item {
            PrefSwitch("w_sec", false, Icons.Outlined.Schedule, GTeal, "Seconds", "On the big digital clock") { HomeWidgets.refreshAll(ctx) }
        }
        item {
            Glass {
                SectionTitle("World clock")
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
                SectionTitle("Tool buttons", "tap to change")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 6) {
                        val a = HomeWidgets.action(slots[i]) ?: HomeWidgets.POOL[0]
                        Chip("${i + 1}  ${a.label}", true, GTeal) {
                            val idx = HomeWidgets.POOL.indexOfFirst { it.key == slots[i] }
                            val next = HomeWidgets.POOL[(idx + 1) % HomeWidgets.POOL.size].key
                            slots[i] = next
                            LockStore.setStr(ctx, "w_t$i", next)
                            HomeWidgets.refreshTools(ctx)
                        }
                    }
                }
            }
        }
        item {
            PrefSwitch("cpu_ov", false, Icons.Outlined.Memory, GCyan, "CPU usage on screen", "See-through CPU and temperature at the top. Also a tile and a tool button") {
                MonitorService.instance?.wakeSpeed()
            }
        }
        item {
            Glass {
                SectionTitle("CPU readout place")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Left" to 22, "Left of camera" to 36, "Center" to 50, "Right" to 66).forEach { (n, v) ->
                        Chip(n, cpuX == v, GCyan) { cpuX = v; LockStore.setInt(ctx, "cpu_x", v); MonitorService.instance?.wakeSpeed() }
                    }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Buttons on the live notification")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until 3) {
                        val k = acts[i]
                        val a = HomeWidgets.action(k)
                        Chip("${i + 1}  " + (a?.label ?: "None"), a != null, GTeal) {
                            val seq = listOf("") + NoticeKit.CHOICES
                            val idx = seq.indexOf(k)
                            acts[i] = seq[(idx + 1) % seq.size]
                            LockStore.setStr(ctx, "na_list", acts.filter { it.isNotEmpty() }.joinToString(","))
                        }
                    }
                }
            }
        }
    }
}
