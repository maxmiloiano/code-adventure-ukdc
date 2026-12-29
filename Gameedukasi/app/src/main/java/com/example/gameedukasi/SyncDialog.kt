package com.example.gameedukasi

import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog

/**
 * Dialog "Sinkronisasi Data" (mockup no. 17): bar progres terisi sambil mengirim data ke server,
 * lalu muncul "Sinkronisasi Berhasil!" (tercentang) dan otomatis memanggil [onFinished].
 */
object SyncDialog {

    fun show(activity: Activity, onFinished: () -> Unit) {
        Runner(activity, onFinished).start()
    }

    private class Runner(private val activity: Activity, private val onFinished: () -> Unit) {
        private val handler = Handler(Looper.getMainLooper())
        private lateinit var dialog: AlertDialog
        private lateinit var progress: ProgressBar
        private lateinit var box: LinearLayout
        private lateinit var imgResult: ImageView
        private lateinit var tvResultTitle: TextView
        private lateinit var tvResultSub: TextView
        private lateinit var tvTitle: TextView
        private lateinit var tvSub: TextView

        private var animDone = false
        private var result: Boolean? = null
        private var finished = false

        fun start() {
            val view = activity.layoutInflater.inflate(R.layout.dialog_sync, null)
            progress = view.findViewById(R.id.progressSyncDialog)
            box = view.findViewById(R.id.boxSyncResult)
            imgResult = view.findViewById(R.id.imgSyncResult)
            tvResultTitle = view.findViewById(R.id.tvSyncResultTitle)
            tvResultSub = view.findViewById(R.id.tvSyncResultSub)
            tvTitle = view.findViewById(R.id.tvSyncDialogTitle)
            tvSub = view.findViewById(R.id.tvSyncDialogSub)

            dialog = AlertDialog.Builder(activity).setView(view).setCancelable(false).create()
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            dialog.showImmersive(activity)

            // Bar terisi pelan sampai 85% selama data dikirim
            ValueAnimator.ofInt(0, 85).apply {
                duration = 1800L
                addUpdateListener { progress.progress = it.animatedValue as Int }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        animDone = true
                        tryFinish()
                    }
                })
                start()
            }

            ProgressManager.syncUp(activity) { ok ->
                result = ok
                tryFinish()
            }
            // Jaga-jaga bila koneksi lambat/offline
            handler.postDelayed({
                if (result == null) {
                    result = false
                    tryFinish()
                }
            }, 7000L)
        }

        private fun tryFinish() {
            if (finished || !animDone) return
            val ok = result ?: return
            finished = true
            if (activity.isFinishing || activity.isDestroyed) return

            ValueAnimator.ofInt(progress.progress, 100).apply {
                duration = 400L
                addUpdateListener { progress.progress = it.animatedValue as Int }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        showResult(ok)
                    }
                })
                start()
            }
        }

        private fun showResult(ok: Boolean) {
            if (activity.isFinishing || activity.isDestroyed) return
            if (ok) {
                SoundManager.playSfx(activity, SoundManager.SfxType.SUCCESS)
            } else {
                imgResult.setColorFilter(Color.parseColor("#D97706"))
                tvResultTitle.text = "Belum Tersambung ke Server"
                tvResultTitle.setTextColor(Color.parseColor("#78350F"))
                tvResultSub.text = "Progres tersimpan di perangkat dan dikirim lagi saat kamu online."
                tvResultSub.setTextColor(Color.parseColor("#92400E"))
                box.setBackgroundColor(Color.parseColor("#FEF3C7"))
            }
            box.visibility = View.VISIBLE
            tvTitle.text = if (ok) "Progres tersimpan" else "Progres disimpan di perangkat"
            handler.postDelayed({
                if (!activity.isFinishing && !activity.isDestroyed) {
                    dialog.dismiss()
                    onFinished()
                }
            }, if (ok) 1400L else 2200L)
        }
    }
}
