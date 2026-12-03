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

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Opens when a widget is put on the home screen, and again from its Reconfigure entry.
 * The look: solid, liquid glass, transparent, gradient, or a rainbow that changes color by itself. Then what belongs to that
 * widget: seconds hand and numbers for the analog clocks, seconds for the digital ones, the words of a quote, the picture of a frame.
 */
class WidgetConfigActivity : ComponentActivity() {
    private var id = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out cancels the widget, as the launcher expects
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        Palette.load(this)
        setContent { AshuTheme { Aurora { Screen() } } }
    }

    @Composable
    private fun Screen() {
        val kind = remember { HomeWidgets.kindOf(this, id) ?: "" }
        val now = remember { HomeWidgets.style(this, id) }
        var bg by remember { mutableIntStateOf(now.bg) }
        var color by remember { mutableIntStateOf(now.color) }
        var text by remember { mutableIntStateOf(now.text) }
        var secs by remember { mutableStateOf(LockStore.bool(this, "w${id}_sec", kind in listOf("bold", "classic", "wide"))) }
        var nums by remember { mutableStateOf(LockStore.bool(this, "w${id}_num", true)) }
        var quote by remember { mutableStateOf(LockStore.str(this, "w${id}_q", "Your words, on your home screen")) }
        var author by remember { mutableStateOf(LockStore.str(this, "w${id}_qa", "")) }
        var photoMsg by remember { mutableStateOf(if (HomeWidgets.photoFile(this, id).exists()) "Photo chosen" else "No photo yet") }
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) Thread {
                val ok = HomeWidgets.savePhoto(this@WidgetConfigActivity, id, uri)
                runOnUiThread { photoMsg = if (ok) "Photo chosen" else "Could not read that picture" }
            }.start()
        }
        Page("Widget style", "How this widget looks", GTeal, Icons.Outlined.Widgets) {
            item {
                Glass {
                    SectionTitle("Background")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Solid", "Glass", "Transparent", "Gradient", "Rainbow").forEachIndexed { i, n ->
                            Chip(n, bg == i, GTeal) { bg = i; color = 0 }
                        }
                    }
                    if (bg == HomeWidgets.BG_SOLID) {
                        SubLabel("Color")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Dark", "Light", "Teal").forEachIndexed { i, n -> Chip(n, color == i, GTeal) { color = i } }
                        }
                    }
                    if (bg == HomeWidgets.BG_GLASS) {
                        SubLabel("Glass")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Clear", "Smoke", "Light", "Teal").forEachIndexed { i, n -> Chip(n, color == i, GTeal) { color = i } }
                        }
                    }
                    if (bg == HomeWidgets.BG_CLEAR) {
                        SubLabel("Text")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("White", "Black").forEachIndexed { i, n -> Chip(n, text == i, GTeal) { text = i } }
                        }
                    }
                }
            }
            if (kind in listOf("bold", "classic", "wide", "digital", "serif")) {
                item {
                    Glass {
                        SectionTitle("Clock")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Seconds", secs, GTeal) { secs = !secs }
                            if (kind == "bold" || kind == "classic") Chip("Numbers", nums, GTeal) { nums = !nums }
                        }
                    }
                }
            }
            if (kind == "quote") {
                item {
                    Glass {
                        SectionTitle("Your words")
                        OutlinedTextField(quote, { quote = it.take(240) }, Modifier.fillMaxWidth(), label = { Text("Quote") }, minLines = 2, maxLines = 5)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(author, { author = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Author, if you like") }, singleLine = true)
                    }
                }
            }
            if (kind == "photo") {
                item {
                    Glass {
                        SectionTitle("Picture", photoMsg)
                        GlassButton(Icons.Outlined.PhotoLibrary, "Choose a photo") { pick.launch("image/*") }
                    }
                }
            }
            item {
                GradButton("Done", GTeal, Icons.Outlined.DoneAll, Modifier.fillMaxWidth()) {
                    HomeWidgets.setStyle(this@WidgetConfigActivity, id, bg, color, text)
                    LockStore.setBool(this@WidgetConfigActivity, "w${id}_sec", secs)
                    LockStore.setBool(this@WidgetConfigActivity, "w${id}_num", nums)
                    if (kind == "quote") {
                        LockStore.setStr(this@WidgetConfigActivity, "w${id}_q", quote)
                        LockStore.setStr(this@WidgetConfigActivity, "w${id}_qa", author)
                    }
                    HomeWidgets.refreshOne(this@WidgetConfigActivity, id)
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    finish()
                }
            }
        }
    }
}
