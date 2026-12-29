package com.example.gameedukasi

import android.app.Activity
import android.app.Dialog
import android.os.Build
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog

/** Halaman yang punya kolom ketik: jangan digambar di belakang keyboard. */
private fun Activity.hasForm() = this is LoginActivity || this is RegisterActivity ||
        this is VerifyEmailActivity || this is EditProfileActivity

/**
 * Sembunyikan header (status bar) dan navigation bar di SEMUA versi Android (7 sampai terbaru).
 * Panggil sesudah setContentView. CodeAdventureApp memanggilnya lagi secara otomatis
 * setiap layar kembali aktif, karena Android lama memunculkan bilah lagi setelah dialog/keyboard.
 */
fun Activity.hideSystemUIFullscreen() {
    try {
        val drawBehind = !hasForm()
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && drawBehind) {
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
        window.hideBars(drawBehind)
    } catch (e: Exception) { e.printStackTrace() }
}

private fun Window.hideBars(drawBehind: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        insetsController?.let { c ->
            c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    } else {
        @Suppress("DEPRECATION")
        var flags = (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        if (drawBehind) {
            @Suppress("DEPRECATION")
            flags = (flags or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
        @Suppress("DEPRECATION")
        decorView.systemUiVisibility = flags
    }
}

/**
 * Pengganti dialog.show(): dialog tampil tanpa memunculkan navigation bar.
 * Jangan dipakai untuk dialog yang punya kolom ketik.
 */
fun Dialog.showImmersive(activity: Activity) {
    val w = window
    // Selama belum fokus, dialog tidak bisa memunculkan bilah sistem
    w?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    show()
    try { w?.hideBars(false) } catch (e: Exception) { e.printStackTrace() }
    w?.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    activity.hideSystemUIFullscreen()
}

fun AlertDialog.Builder.showImmersive(activity: Activity) {
    create().showImmersive(activity)
}

/** Kartu dengan lebar tetap (mis. 540dp) diperkecil bila layar HP lebih sempit. */
fun View.capWidthToScreen() {
    val max = (resources.displayMetrics.widthPixels * 0.96f).toInt()
    val lp = layoutParams ?: return
    if (lp.width > max) {
        lp.width = max
        layoutParams = lp
    }
}

/** Bungkus view dialog dengan ScrollView agar isinya bisa di-scroll di layar pendek (HP kecil). */
fun Activity.scrollable(content: View): View {
    (content.parent as? android.view.ViewGroup)?.removeView(content)
    return android.widget.ScrollView(this).apply {
        isFillViewport = false
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(content, android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT))
    }
}

/**
 * Atur ukuran jendela dialog: lebar maksimum [maxWidthDp] (rapi di tablet),
 * tinggi maksimum 96% layar (tombol tidak terpotong, sisanya bisa di-scroll).
 * Panggil SETELAH dialog.show().
 */
fun android.app.Dialog.fitToScreen(activity: Activity, maxWidthDp: Int = 440) {
    val w = window ?: return
    val dm = activity.resources.displayMetrics
    val maxW = (maxWidthDp * dm.density).toInt()
    val width = minOf(maxW, (dm.widthPixels * 0.94f).toInt())
    val height = (dm.heightPixels * 0.96f).toInt()
    w.setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
    val lp = w.attributes
    // batasi tinggi: jika konten lebih tinggi dari layar, ScrollView menyesuaikan
    w.decorView.post {
        if (w.decorView.height > height) w.setLayout(width, height)
    }
    lp.width = width
    w.attributes = lp
}
