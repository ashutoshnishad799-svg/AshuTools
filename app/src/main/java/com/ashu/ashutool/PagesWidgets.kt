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
    var alpha by remember { mutableFloatStateOf(LockStore.int(ctx, "w_alpha", 100).toFloat()) }
    var scale by remember { mutableFloatStateOf(LockStore.int(ctx, "w_scale", 100).toFloat()) }
    var hour by remember { mutableIntStateOf(LockStore.int(ctx, "w_hour", 0)) }
    var z1 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 1)) }
    var z2 by remember { mutableStateOf(HomeWidgets.zoneId(ctx, 2)) }
    var cpuSide by remember { mutableIntStateOf(LockStore.int(ctx, "cpu_side", 1)) }
    var cpuOn by remember { mutableStateOf(CpuOv.on(ctx)) }
    val slots = remember { mutableStateListOf<String>().apply { for (i in 0 until 6) add(HomeWidgets.slot(ctx, i)) } }
    val acts = remember {
        mutableStateListOf<String>().apply {
            val l = NoticeKit.list(ctx)
            for (i in 0 until 3) add(l.getOrElse(i) { "" })
        }
    }

    Page("Widgets and tiles", "Home screen and control center", GTeal, Icons.Outlined.Widgets) {
        item { WeatherSetupCard() }
        item { MusicSetupCard() }
        item {
            Glass {
                SectionTitle("One-tap tools", "home screen and control center")
                Hint("Tools, Tools bar, Screen off, Torch, Auto-rotate and Boost. Tap a button to add it to the home screen as a widget, or to the quick settings panel as a tile. In the launcher these widgets are first in the Ashutool list.")
                SubLabel("Home screen widgets")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Tools" to ToolsWidget::class.java, "Tools bar" to ToolsBarWidget::class.java,
                        "Screen off" to ScreenOffWidget::class.java, "Torch" to TorchWidget::class.java,
                        "Rotate" to RotateWidget::class.java, "Boost" to BoostWidget::class.java
                    ).forEach { (n, c) ->
                        GlassButton(Icons.Outlined.Add, n) {
                            if (!Pinning.widget(ctx, c)) toast(ctx, "Hold the home screen, open Widgets and find Ashutool")
                        }
                    }
                }
                SubLabel("Control center tiles")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("Screen off", ScreenOffTile::class.java, R.drawable.ic_tile_screenoff),
                        Triple("Torch", TorchTile::class.java, R.drawable.ic_tile_torch),
                        Triple("Auto-rotate", RotateTile::class.java, R.drawable.ic_tile_rotate),
                        Triple("5G / 4G", NetTileService::class.java, R.drawable.ic_tile_5g),
                        Triple("Sound", RingerTile::class.java, R.drawable.ic_tile_ring),
                        Triple("Volume", VolumeTile::class.java, R.drawable.ic_tile_volume),
                        Triple("CPU usage", CpuTile::class.java, R.drawable.ic_tile_cpu),
                        Triple("Clean RAM", RamTile::class.java, R.drawable.ic_tile_ram),
                        Triple("Show touches", TouchTile::class.java, R.drawable.ic_tile_touch)
                    ).forEach { (n, c, ic) ->
                        GlassButton(Icons.Outlined.Add, n) {
                            if (!Pinning.tile(ctx, c, n, ic)) toast(ctx, "Swipe down twice, tap the pencil and drag \"$n\" into the panel")
                        }
                    }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Home screen widgets", "hold the home screen")
                SectionTitle("Glass strength", "${alpha.toInt()}%")
                StepSlider(alpha, 30f, 100f, { alpha = it }, {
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
            SwitchRow(Icons.Outlined.Memory, GCyan, "CPU usage on screen", "Every core, heat and load in a see-through panel", cpuOn) { on ->
                CpuOv.set(ctx, on)
                cpuOn = CpuOv.on(ctx)
            }
        }
        item {
            Glass {
                SectionTitle("CPU panel side")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Left" to 0, "Right" to 1).forEach { (n, v) ->
                        Chip(n, cpuSide == v, GCyan) {
                            cpuSide = v; LockStore.setInt(ctx, "cpu_side", v)
                            if (CpuOv.on(ctx)) CpuPanel.apply(ctx)
                        }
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
