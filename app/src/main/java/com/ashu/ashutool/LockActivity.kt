/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.content.Intent
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * A full lock screen of its own. It is used when the instant-lock accessibility service is off, and for the fingerprint:
 * the system fingerprint prompt can only be shown from a real screen, so the cover of the accessibility service opens this
 * one when you tap the fingerprint button (or at once, when the fingerprint is set to show by itself).
 */
class LockActivity : ComponentActivity() {
    private var pkg by mutableStateOf("")
    private var fpNow by mutableStateOf(false)

    companion object {
        /** The app this screen is unlocking right now, or null. The cover of the accessibility service waits while it is set. */
        @Volatile var active: String? = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Palette.load(this)
        val dark = Palette.cur.dark
        enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
            navigationBarStyle = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        )
        pkg = intent.getStringExtra("pkg") ?: run { finish(); return }
        fpNow = intent.getBooleanExtra("fp", false)
        setContent {
            AshuTheme {
                Aurora {
                    LockPanel(pkg, 0f, onOk = { unlocked() }, onCancel = { goHome() }, autoFp = if (fpNow) true else null)
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("pkg")?.let { pkg = it }
        fpNow = intent.getBooleanExtra("fp", false)
    }

    override fun onStart() {
        super.onStart()
        active = pkg
        // This screen is in front now, so the cover of the accessibility service steps aside
        AshuAccessibility.instance?.pauseLock()
    }

    override fun onStop() {
        if (active == pkg) active = null
        super.onStop()
    }

    private fun unlocked() {
        LockStore.unlocked = pkg
        AshuAccessibility.instance?.markUnlocked(pkg)
        finish()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
