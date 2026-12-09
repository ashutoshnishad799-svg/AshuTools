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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Swatch(def: AccentDef, selected: Boolean, onClick: () -> Unit) {
    val c = if (Palette.cur.dark) def.dark else def.light
    Box(
        Modifier.bounceClick(onClick = onClick).size(42.dp).clip(CircleShape).background(c)
            .then(if (selected) Modifier.border(2.5.dp, TextHi, CircleShape) else Modifier.border(1.dp, Line, CircleShape)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) Icon(Icons.Outlined.Check, def.name, tint = Ink, modifier = Modifier.size(20.dp))
    }
}

/** A small picture of the app that follows every change at once, so you see the result before you leave the page. */
@Composable
private fun LookPreview() {
    Glass(radius = 24.dp, pad = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Gauge(0.72f, "72%", "Battery", Icons.Outlined.BatteryChargingFull, GGreen, dia = 92.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Selected", true) {}
                    Chip("Chip", false) {}
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradButton("Button", GTeal) {}
                    Switch(checked = true, onCheckedChange = {}, colors = glassSwitchColors())
                }
                Bar(0.6f, GTeal)
            }
        }
    }
}

/** Everything that changes the look of the app. Each choice is saved at once and applies at once. */
@Composable
fun LookPage() {
    val ctx = LocalContext.current
    var glass by remember { mutableFloatStateOf(LockStore.int(ctx, "glass_x", 100).toFloat()) }
    var anim by remember { mutableStateOf(Palette.animated) }
    var blur by remember { mutableStateOf(Palette.realBlur) }
    Page("Appearance", "Make the app look the way you like", GTeal, Icons.Outlined.Palette) {
        item { LookPreview() }

        item { GroupLabel("Style") }
        item {
            Glass {
                SectionTitle(
                    "Look",
                    when (Palette.style) {
                        2 -> "Liquid: bright clear glass over a colourful, softly blurred glow"
                        1 -> "Glass: dark frosted glass with thin bright edges, like MeeTube"
                        else -> "Frost: calm and quiet, light or dark"
                    }
                )
                Segmented(listOf("Frost", "Glass", "Liquid"), Palette.style) {
                    Palette.style = it
                    LockStore.setInt(ctx, "ui_style", it)
                }
            }
        }

        item { GroupLabel("Colour") }
        item {
            Glass {
                SectionTitle("Mode")
                if (Palette.style >= 1) Hint("Glass and Liquid are always dark. Choose Frost for a light look.")
                else Segmented(listOf("System", "Dark", "Light"), Palette.mode) {
                    Palette.mode = it
                    LockStore.setInt(ctx, "ui_mode", it)
                }
                if (Palette.isDark && Palette.style == 0) {
                    Spacer(Modifier.size(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Pure black", color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Deepest black, best for OLED screens", color = TextLo, fontSize = 12.sp)
                        }
                        Switch(
                            checked = Palette.amoled, onCheckedChange = { Palette.amoled = it; LockStore.setBool(ctx, "ui_black", it) },
                            colors = glassSwitchColors()
                        )
                    }
                }
            }
        }
        item {
            Glass {
                SectionTitle("Accent", Palette.accents[Palette.accentIx.coerceIn(0, Palette.accents.size - 1)].name)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Palette.accents.forEachIndexed { i, a ->
                        Swatch(a, i == Palette.accentIx) {
                            Palette.accentIx = i
                            LockStore.setInt(ctx, "ui_accent", i)
                        }
                    }
                }
                Text(
                    "Mono has no colour at all. It also colours the game panel and the island in black and white.",
                    color = TextLo, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)
                )
            }
        }

        item { GroupLabel("Glass") }
        item {
            Glass {
                SectionTitle("Glass strength", "${glass.toInt()}%")
                Slider(
                    value = glass, onValueChange = { glass = it; Palette.glass = it / 100f }, valueRange = 60f..160f,
                    onValueChangeFinished = { LockStore.setInt(ctx, "glass_x", glass.toInt()) },
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Tint.copy(alpha = 0.15f))
                )
            }
        }
        item {
            SwitchRow(
                Icons.Outlined.BlurOn, GTeal, "Blur behind panels",
                "Real blur behind the game panel and the island. Needs Android 12 or newer", blur
            ) {
                blur = it
                Palette.realBlur = it
                LockStore.setBool(ctx, "glass_blur", it)
            }
        }

        item { GroupLabel("Shape and space") }
        item {
            Glass {
                SectionTitle("Corners")
                Segmented(listOf("Sharp", "Soft", "Round"), Palette.round) {
                    Palette.round = it
                    LockStore.setInt(ctx, "ui_round", it)
                }
                SubLabel("Spacing")
                Segmented(listOf("Comfortable", "Compact"), if (Palette.dense) 1 else 0) {
                    Palette.dense = it == 1
                    LockStore.setBool(ctx, "ui_dense", it == 1)
                }
            }
        }

        item { GroupLabel("Background") }
        item {
            Glass {
                Segmented(listOf("Soft glow", "Plain"), Palette.bgStyle) {
                    Palette.bgStyle = it
                    LockStore.setInt(ctx, "ui_bg", it)
                }
            }
        }
        item {
            SwitchRow(Icons.Outlined.AutoAwesome, GTeal, "Move the glow", "A slow drift behind the glass. Only runs while the app is open", anim) {
                anim = it
                Palette.animated = it
                LockStore.setBool(ctx, "anim_bg", it)
            }
        }

        item { GroupLabel("Behaviour") }
        item { PrefSwitch("boot", true, Icons.Outlined.PowerSettingsNew, GTeal, "Start on boot", "Keeps lock, vault and sidebar active after a restart") }
        item {
            ActionRow(Icons.Outlined.Restore, GTeal, "Reset appearance", "Back to the default look", {
                Palette.style = 1; Palette.mode = 0; Palette.accentIx = 0; Palette.amoled = false; Palette.bgStyle = 0
                Palette.round = 1; Palette.dense = false; Palette.glass = 1f; Palette.animated = true; Palette.realBlur = false
                glass = 100f; anim = true; blur = false
                LockStore.setInt(ctx, "ui_style", 1); LockStore.setInt(ctx, "ui_mode", 0); LockStore.setInt(ctx, "ui_accent", 0); LockStore.setBool(ctx, "ui_black", false)
                LockStore.setInt(ctx, "ui_bg", 0); LockStore.setInt(ctx, "ui_round", 1); LockStore.setBool(ctx, "ui_dense", false)
                LockStore.setInt(ctx, "glass_x", 100); LockStore.setBool(ctx, "anim_bg", true); LockStore.setBool(ctx, "glass_blur", false)
            })
        }
    }
}


