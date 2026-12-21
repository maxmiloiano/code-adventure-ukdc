package com.example.gameedukasi

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainMenuActivity : AppCompatActivity() {

    private lateinit var btnToggleMusic: Button
    private lateinit var btnToggleSfx: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // TAMBAHAN 1: Penjaga login. Tanpa login, kembalikan ke halaman Login.
        if (!AuthManager.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        // 1. Panggil setContentView terlebih dahulu
        setContentView(R.layout.activity_main_menu)

        // 2. Aktifkan mode Fullscreen & Inisialisasi Audio
        hideSystemUI()
        SoundManager.init(this)

        btnToggleMusic = findViewById(R.id.btnToggleMusic)
        btnToggleSfx = findViewById(R.id.btnToggleSfx)

        val btnMulaiPermainan = findViewById<Button>(R.id.btnMulaiPermainan)
        val btnMateri = findViewById<Button>(R.id.btnMateri)
        val btnLeaderboard = findViewById<Button>(R.id.btnLeaderboard)   // TAMBAHAN
        val btnProfil = findViewById<Button>(R.id.btnProfil)             // TAMBAHAN
        val btnInformasiUKDC = findViewById<Button>(R.id.btnInformasiUKDC)
        val btnPengaturan = findViewById<Button>(R.id.btnPengaturan)
        val btnKeluar = findViewById<Button>(R.id.btnKeluar)

        val prefs = getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)

        // Toggle Musik Latar (BGM) langsung dari Menu Utama
        btnToggleMusic.setOnClickListener {
            val currentMusic = prefs.getBoolean("MUSIC_ENABLED", true)
            val newMusicState = !currentMusic
            prefs.edit().putBoolean("MUSIC_ENABLED", newMusicState).apply()

            SoundManager.updateBgmSettings(this)
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            updateAudioToggleButtons()

            val msg = if (newMusicState) "Musik Latar: Aktif" else "Musik Latar: Nonaktif"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        // Toggle Efek Suara (SFX) langsung dari Menu Utama
        btnToggleSfx.setOnClickListener {
            val currentSfx = prefs.getBoolean("SFX_ENABLED", true)
            val newSfxState = !currentSfx
            prefs.edit().putBoolean("SFX_ENABLED", newSfxState).apply()

            if (newSfxState) {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            }
            updateAudioToggleButtons()

            val msg = if (newSfxState) "Efek Suara: Aktif" else "Efek Suara: Nonaktif"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        // Klik Mulai Permainan -> Buka Halaman SelectLevelActivity
        btnMulaiPermainan.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            val intent = Intent(this, SelectLevelActivity::class.java)
            startActivity(intent)
        }

        btnMateri.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            val intent = Intent(this, MateriActivity::class.java)
            startActivity(intent)
        }

        // TAMBAHAN: Leaderboard (sinkronisasi otomatis lalu tampilkan peringkat dari server)
        btnLeaderboard.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, LeaderboardActivity::class.java))
        }

        // TAMBAHAN: Profil Pemain
        btnProfil.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        // Buka Halaman Informasi UKDC
        btnInformasiUKDC.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            val intent = Intent(this, InformasiUKDCActivity::class.java)
            startActivity(intent)
        }

        btnPengaturan.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            val intent = Intent(this, SettingsActivity::class.java)
            startActivity(intent)
        }

        btnKeluar.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            showExitDialog()
        }

        updateAudioToggleButtons()
    }

    override fun onResume() {
        super.onResume()
        updateAudioToggleButtons()
        SoundManager.startBgm(this)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }

    private fun updateAudioToggleButtons() {
        val prefs = getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
        val isMusicOn = prefs.getBoolean("MUSIC_ENABLED", true)
        val isSfxOn = prefs.getBoolean("SFX_ENABLED", true)

        if (isMusicOn) {
            btnToggleMusic.text = "🎵"
            btnToggleMusic.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0D47A1"))
            btnToggleMusic.alpha = 1.0f
        } else {
            btnToggleMusic.text = "🔇"
            btnToggleMusic.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#455A64"))
            btnToggleMusic.alpha = 0.75f
        }

        if (isSfxOn) {
            btnToggleSfx.text = "🔊"
            btnToggleSfx.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0D47A1"))
            btnToggleSfx.alpha = 1.0f
        } else {
            btnToggleSfx.text = "🔕"
            btnToggleSfx.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#455A64"))
            btnToggleSfx.alpha = 0.75f
        }
    }

    private fun hideSystemUI() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.insetsController?.let { controller ->
                    controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            } else {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = (
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showExitDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_exit_game, null)
        val dialog = AlertDialog.Builder(this)
            .setView(scrollable(dialogView))
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogView.findViewById<Button>(R.id.btnCancelExit).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnConfirmExit).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
            AuthManager.logout()   // TAMBAHAN 2: keluarkan sesi saat pemain keluar dari game
            SoundManager.stopBgm()
            finishAffinity()
        }

        dialog.show()
        dialog.fitToScreen(this)
    }
}