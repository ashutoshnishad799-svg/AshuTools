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
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Opens when a widget is put on the home screen, and again from its Reconfigure entry.
 * One screen: the background (solid, glass, transparent, gradient, rainbow that changes color by itself),
 * the color, and the text color for the transparent one.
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
        val now = remember { HomeWidgets.style(this, id) }
        var bg by remember { mutableIntStateOf(now.bg) }
        var color by remember { mutableIntStateOf(now.color) }
        var text by remember { mutableIntStateOf(now.text) }
        Page("Widget style", "How this widget looks", GTeal, Icons.Outlined.Widgets) {
            item {
                Glass {
                    SectionTitle("Background")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Solid", "Glass", "Transparent", "Gradient", "Rainbow").forEachIndexed { i, n ->
                            Chip(n, bg == i, GTeal) { bg = i }
                        }
                    }
                    if (bg == HomeWidgets.BG_SOLID || bg == HomeWidgets.BG_GLASS) {
                        SubLabel("Color")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Dark", "Light", "Teal").forEachIndexed { i, n -> Chip(n, color == i, GTeal) { color = i } }
                        }
                    }
                    if (bg == HomeWidgets.BG_CLEAR) {
                        SubLabel("Text")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("White", "Black").forEachIndexed { i, n -> Chip(n, text == i, GTeal) { text = i } }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GradButton("Done", GTeal, Icons.Outlined.DoneAll) {
                        HomeWidgets.setStyle(this@WidgetConfigActivity, id, bg, color, text)
                        HomeWidgets.refreshOne(this@WidgetConfigActivity, id)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                        finish()
                    }
                }
            }
        }
    }
}
