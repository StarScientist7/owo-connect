package com.owo.connect

// LOCK (STAR's planner, 2026-12-23: "CONNECT needs security like biometrics").
// Uses the phone's OWN lock: fingerprint / face, with the phone's PIN, pattern or password as the way in when that fails.
// CONNECT never sees or keeps any of it. Locks on open and after 30 s away; the swipe bar and other apps' notifications keep working.
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

object Lock {
    private const val AWAY_MS = 30_000L
    private var unlockedAt = 0L          // in memory only: a fresh start of the app is always locked
    private var leftAt = 0L

    private fun p(c: Context) = c.getSharedPreferences("lock", Context.MODE_PRIVATE)
    fun on(c: Context) = p(c).getBoolean("on", false)
    /** the phone has a screen lock at all (no PIN/pattern/password = nothing to check against) */
    fun possible(c: Context) = c.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    fun locked(c: Context): Boolean {
        if (!on(c) || !possible(c)) return false
        if (unlockedAt == 0L) return true
        return leftAt > 0 && System.currentTimeMillis() - leftAt > AWAY_MS
    }
    fun left() { if (unlockedAt > 0) leftAt = System.currentTimeMillis() }
    fun back() { leftAt = 0 }
    private fun ok() { unlockedAt = System.currentTimeMillis(); leftAt = 0 }

    /** turning it on or off asks too: someone holding the phone can't just switch it off */
    fun set(a: Activity, want: Boolean, done: (Boolean) -> Unit) {
        if (want && !possible(a)) { done(false); return }
        ask(a, if (want) "Lock OWO CONNECT" else "Unlock to switch the lock off") { yes ->
            if (yes) { p(a).edit().putBoolean("on", want).apply(); ok() }
            done(yes)
        }
    }

    /** the system's own unlock sheet. Android 10+: fingerprint/face OR the phone's PIN in one sheet; Android 9: PIN screen */
    fun ask(a: Activity, title: String = "Unlock OWO CONNECT", done: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 29) {
            val i = a.getSystemService(KeyguardManager::class.java)?.createConfirmDeviceCredentialIntent(title, "Your messages are behind your phone's lock")
            if (i == null) { ok(); done(true); return }
            pending = done
            @Suppress("DEPRECATION") a.startActivityForResult(i, REQ)
            return
        }
        val b = BiometricPrompt.Builder(a).setTitle(title).setSubtitle("Your messages are behind your phone's lock")
        if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        else @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
        try {
            b.build().authenticate(CancellationSignal(), a.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult?) { ok(); done(true) }
                override fun onAuthenticationError(code: Int, msg: CharSequence?) { done(false) }
            })
        } catch (_: Exception) { done(false) }
    }

    const val REQ = 4711
    private var pending: ((Boolean) -> Unit)? = null
    /** Android 9's PIN screen answers through onActivityResult */
    fun result(req: Int, res: Int): Boolean {
        if (req != REQ) return false
        val d = pending; pending = null
        if (res == Activity.RESULT_OK) ok()
        d?.invoke(res == Activity.RESULT_OK); return true
    }
}
