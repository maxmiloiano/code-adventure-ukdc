package com.example.gameedukasi

import android.animation.ArgbEvaluator
import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout

/**
 * HUD nyawa (foto wajah + 4 hati) yang ditempel ke header layar Materi/Tantangan.
 * Nyawa terus berkurang dan berubah merah -> putih sama seperti di layar game.
 */
class LifeHud(private val activity: Activity, private val onExhausted: () -> Unit) {

    private val handler = Handler(Looper.getMainLooper())
    private val hearts = mutableListOf<ImageView>()
    private val eval = ArgbEvaluator()
    private var fired = false

    private val ticker = object : Runnable {
        override fun run() {
            LifeManager.tick()
            render()
            if (LifeManager.exhausted && !fired) {
                fired = true
                onExhausted()
                return
            }
            handler.postDelayed(this, 100L)
        }
    }

    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

    /** Tempel HUD ke [header]; bila [replace] diberikan, view itu diganti HUD, kalau tidak HUD disisipkan di [index]. */
    fun attach(header: LinearLayout, index: Int, replace: View? = null) {
        val hud = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_hud_panel)
            setPadding(dp(5), dp(3), dp(8), dp(3))
        }
        val face = ImageView(activity).apply {
            setBackgroundResource(R.drawable.bg_avatar_ring)
            setPadding(dp(2), dp(2), dp(2), dp(2))
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        AvatarHelper.applyFace(activity, face)
        hud.addView(face, LinearLayout.LayoutParams(dp(32), dp(32)))
        for (i in 0 until LifeManager.MAX_LIVES) {
            val h = ImageView(activity).apply { setImageResource(R.drawable.ic_heart) }
            val lp = LinearLayout.LayoutParams(dp(20), dp(20))
            lp.marginStart = if (i == 0) dp(8) else dp(2)
            hud.addView(h, lp)
            hearts.add(h)
        }
        val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.marginStart = dp(6)
        lp.marginEnd = dp(6)
        if (replace != null) {
            val pos = header.indexOfChild(replace)
            header.removeView(replace)
            header.addView(hud, pos.coerceAtLeast(0), lp)
        } else {
            header.addView(hud, index.coerceIn(0, header.childCount), lp)
        }
        render()
    }

    private fun render() {
        hearts.forEachIndexed { i, v ->
            v.setColorFilter(eval.evaluate(LifeManager.heartFraction(i), Color.WHITE, Color.parseColor("#EF4444")) as Int)
        }
    }

    fun start() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    fun stop() {
        handler.removeCallbacks(ticker)
    }
}