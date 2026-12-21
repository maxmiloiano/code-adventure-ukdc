package com.example.gameedukasi

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController

fun Activity.hideSystemUIFullscreen() {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { c ->
                c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                c.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        }
    } catch (e: Exception) { e.printStackTrace() }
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
