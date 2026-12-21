package com.example.gameedukasi

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        hideSystemUI()
        SoundManager.init(this)

        val prefs = getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)

        val btnBack = findViewById<android.widget.ImageButton>(R.id.btnBackSettings)
        val switchMusic = findViewById<SwitchCompat>(R.id.switchMusic)
        val seekBarMusic = findViewById<SeekBar>(R.id.seekBarMusic)
        val switchSfx = findViewById<SwitchCompat>(R.id.switchSfx)
        val seekBarSfx = findViewById<SeekBar>(R.id.seekBarSfx)
        val spinnerSpeed = findViewById<Spinner>(R.id.spinnerSpeed)
        val btnResetProgress = findViewById<Button>(R.id.btnResetProgress)
        val btnAboutGame = findViewById<Button>(R.id.btnAboutGame)

        // 1. Muat status tersimpan
        val isMusicOn = prefs.getBoolean("MUSIC_ENABLED", true)
        val musicVol = prefs.getInt("MUSIC_VOLUME", 80)
        val isSfxOn = prefs.getBoolean("SFX_ENABLED", true)
        val sfxVol = prefs.getInt("SFX_VOLUME", 85)
        val speedIndex = prefs.getInt("PLAYER_SPEED_INDEX", 1) // 0=Lambat, 1=Normal, 2=Cepat

        switchMusic.isChecked = isMusicOn
        seekBarMusic.progress = musicVol
        seekBarMusic.isEnabled = isMusicOn

        switchSfx.isChecked = isSfxOn
        seekBarSfx.progress = sfxVol
        seekBarSfx.isEnabled = isSfxOn

        // 2. Listener Musik Latar (BGM)
        switchMusic.setOnCheckedChangeListener { _, isChecked ->
            seekBarMusic.isEnabled = isChecked
            prefs.edit().putBoolean("MUSIC_ENABLED", isChecked).apply()
            SoundManager.updateBgmSettings(this)
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
        }

        seekBarMusic.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                prefs.edit().putInt("MUSIC_VOLUME", progress).apply()
                if (fromUser) {
                    SoundManager.updateBgmSettings(this@SettingsActivity)
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // 3. Listener Efek Suara (SFX)
        switchSfx.setOnCheckedChangeListener { _, isChecked ->
            seekBarSfx.isEnabled = isChecked
            prefs.edit().putBoolean("SFX_ENABLED", isChecked).apply()
            if (isChecked) {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            }
        }

        seekBarSfx.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                prefs.edit().putInt("SFX_VOLUME", progress).apply()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                // Pratinjau suara efek saat slider dilepas
                SoundManager.playSfx(this@SettingsActivity, SoundManager.SfxType.CLICK)
            }
        })

        // 4. Spinner Kecepatan Karakter
        val speedOptions = arrayOf("Santai (Lambat)", "Normal (Default)", "Cepat")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, speedOptions)
        spinnerSpeed.adapter = adapter
        spinnerSpeed.setSelection(speedIndex)

        spinnerSpeed.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val speedValue = when (position) {
                    0 -> 4f
                    2 -> 9f
                    else -> 6f
                }
                prefs.edit()
                    .putInt("PLAYER_SPEED_INDEX", position)
                    .putFloat("PLAYER_BASE_SPEED", speedValue)
                    .apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        // 5. Reset Progress Level (Pop-up Kustom CardView)
        btnResetProgress.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            showResetConfirmationDialog()
        }

        // 6. Tentang Game (Pop-up Kustom CardView)
        btnAboutGame.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            showAboutDialog()
        }

        btnBack.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }
    }

    private fun showResetConfirmationDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_reset_progress, null)
        val dialog = AlertDialog.Builder(this)
            .setView(scrollable(dialogView))
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogView.findViewById<Button>(R.id.btnCancelReset).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnConfirmReset).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
            val prefs = getSharedPreferences("GamePrefs", Context.MODE_PRIVATE)
            prefs.edit().apply {
                putInt("UNLOCKED_LEVEL", 1)
                putInt("TOTAL_POINTS", 0)
                for (level in 1..6) {
                    putInt("LEVEL_${level}_STARS", 0)
                    putInt("LEVEL_${level}_POINTS", 0)
                    putLong("LEVEL_${level}_DONE_AT", 0L)
                    putInt("LEVEL_${level}_ATTEMPT", 0)
                }
                apply()
            }
            QuizReview.clearAll(this)      // hapus jawaban Tantangan (di HP dan di database)
            ProgressManager.syncUp(this)   // TAMBAHAN: kirim progres yang sudah direset ke Firestore
            dialog.dismiss()
            Toast.makeText(this, "Progress berhasil direset ke Level 1!", Toast.LENGTH_SHORT).show()
        }

        dialog.show()
        dialog.fitToScreen(this)
    }

    private fun showAboutDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_about_game, null)
        val dialog = AlertDialog.Builder(this)
            .setView(scrollable(dialogView))
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialogView.findViewById<Button>(R.id.btnCloseAbout).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
        }

        dialog.show()
        dialog.fitToScreen(this)
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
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
}