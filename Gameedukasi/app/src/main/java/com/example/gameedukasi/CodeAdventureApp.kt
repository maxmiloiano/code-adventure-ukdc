package com.example.gameedukasi

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import java.util.Collections
import java.util.WeakHashMap

/**
 * Menjaga semua halaman tetap layar penuh. Di Android 10 ke bawah, header dan navigation bar
 * muncul lagi setelah ada dialog, keyboard, atau pindah halaman, jadi disembunyikan ulang di sini.
 */
class CodeAdventureApp : Application(), Application.ActivityLifecycleCallbacks {

    private val watched: MutableSet<Activity> =
        Collections.newSetFromMap(WeakHashMap<Activity, Boolean>())

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityResumed(activity: Activity) {
        // Halaman milik library (mis. Firebase) tidak diubah
        if (!activity.javaClass.name.startsWith("com.example.gameedukasi.")) return
        activity.hideSystemUIFullscreen()
        if (!watched.add(activity)) return

        val decor = activity.window.decorView
        decor.viewTreeObserver.addOnWindowFocusChangeListener(
            ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (hasFocus) activity.hideSystemUIFullscreen()
            }
        )
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            @Suppress("DEPRECATION")
            decor.setOnSystemUiVisibilityChangeListener { visibility ->
                if (visibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION == 0) {
                    decor.postDelayed({
                        if (decor.hasWindowFocus()) activity.hideSystemUIFullscreen()
                    }, 500L)
                }
            }
        }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) { watched.remove(activity) }
}
