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

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*

@Composable
internal fun rememberApps(): MutableState<List<AppItem>?> {
    val ctx = LocalContext.current
    val st = remember { mutableStateOf<List<AppItem>?>(null) }
    LaunchedEffect(Unit) { st.value = withContext(Dispatchers.IO) { Apps.load(ctx) } }
    return st
}

@Composable
internal fun AppHead(app: AppItem, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.pkg, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(app.name, color = TextHi, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (app.guarded) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Outlined.Shield, "Protected", tint = TextLo, modifier = Modifier.size(14.dp))
                }
            }
            Text(app.pkg, color = TextLo, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/** A switch bound to a preference. Shared by several tabs. */
@Composable
internal fun PrefSwitch(
    key: String, def: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, grad: Grad,
    title: String, sub: String, onChange: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(LockStore.bool(ctx, key, def)) }
    SwitchRow(icon, grad, title, sub, on) {
        on = it
        LockStore.setBool(ctx, key, it)
        onChange()
    }
}
