package com.example.gameedukasi

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class InformasiUKDCActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_informasi_ukdc)

        hideSystemUI()
        SoundManager.init(this)

        findViewById<android.widget.ImageButton>(R.id.btnBackInfo).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }

    private fun hideSystemUI() = hideSystemUIFullscreen()   // satu aturan untuk semua versi Android (UiExt.kt)
}