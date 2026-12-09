/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

package com.ashu.ashutool

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/**
 * Fingerprint unlock for the app lock, through the system prompt (Android 9 and newer).
 *
 * The system prompt only works from a real screen of the app, so it is always shown by an activity: the lock screen of
 * Ashutool itself, the vault, or [LockActivity]. The cover that sits over a locked app (a window of the accessibility service)
 * opens [LockActivity] for it. The PIN or pattern always stays available as well, and a fingerprint can never replace it:
 * the lock only counts as set when a PIN or a pattern exists.
 *
 * Two switches: "lock_fp" turns it on, "lock_fp_auto" shows the prompt by itself the moment a locked app opens.
 * With the second one off a fingerprint button is shown and the prompt comes only when you tap it.
 */
object FingerAuth {
    /** The phone has a fingerprint sensor and the system prompt exists. */
    fun available(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 28 && ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)

    fun enabled(ctx: Context): Boolean = available(ctx) && LockStore.bool(ctx, "lock_fp", true)

    /** The prompt appears by itself when a locked app opens. */
    fun auto(ctx: Context): Boolean = enabled(ctx) && LockStore.bool(ctx, "lock_fp_auto", true)

    /**
     * Shows the system prompt over [act]. [onOk] when a finger matched. [onEnd] when the prompt ended without a match,
     * with the reason, or an empty text when you chose the PIN. Returns what closes the prompt, or null when it could not be shown.
     */
    fun prompt(act: Activity, title: String, onOk: () -> Unit, onEnd: (String) -> Unit): CancellationSignal? {
        if (Build.VERSION.SDK_INT < 28) return null
        return try {
            val ex = act.mainExecutor
            val signal = CancellationSignal()
            val bp = BiometricPrompt.Builder(act)
                .setTitle(title)
                .setSubtitle("Touch the fingerprint sensor")
                .setNegativeButton("Use PIN", ex) { _, _ -> onEnd("") }
                .build()
            bp.authenticate(signal, ex, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onOk() }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { onEnd(errString?.toString() ?: "") }
            })
            signal
        } catch (e: Exception) { null }
    }
}
