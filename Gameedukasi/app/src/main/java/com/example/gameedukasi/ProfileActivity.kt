package com.example.gameedukasi

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class ProfileActivity : AppCompatActivity() {

    private lateinit var tvStatRank: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        findViewById<ImageButton>(R.id.btnBackProfile).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }

        tvStatRank = findViewById(R.id.tvStatRank)

        // Ikon pensil -> Edit Profil
        findViewById<ImageButton>(R.id.btnEditProfile).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, EditProfileActivity::class.java))
        }
        // Riwayat Misi
        findViewById<Button>(R.id.btnRiwayatMisi).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, RiwayatMisiActivity::class.java))
        }
    }

    // Data identitas dimuat di onResume agar ikut berubah setelah Edit Profil disimpan
    private fun renderIdentity() {
        AvatarHelper.applyFace(this, findViewById<ImageView>(R.id.imgProfileFace))
        val user = FirebaseAuth.getInstance().currentUser
        findViewById<TextView>(R.id.tvProfileName).text = ProgressManager.displayName()
        findViewById<TextView>(R.id.tvProfileEmail).text = user?.email ?: "-"
        findViewById<TextView>(R.id.tvProfileVerified).text =
            if (user?.isEmailVerified == true) "✔ Terverifikasi" else "Belum Diverifikasi"
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
        renderIdentity()
        renderProgress()
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }

    private fun renderProgress() {
        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        val points = prefs.getInt("TOTAL_POINTS", 0)
        val unlocked = prefs.getInt("UNLOCKED_LEVEL", 1).coerceIn(1, 6)

        var done = 0
        val chipIds = listOf(
            R.id.tvLevelChip1, R.id.tvLevelChip2, R.id.tvLevelChip3,
            R.id.tvLevelChip4, R.id.tvLevelChip5, R.id.tvLevelChip6
        )
        chipIds.forEachIndexed { i, id ->
            val level = i + 1
            val stars = prefs.getInt("LEVEL_${level}_STARS", 0)
            val chip = findViewById<TextView>(id)
            when {
                stars > 0 -> {           // selesai
                    done++
                    chip.setBackgroundColor(Color.parseColor("#16A34A"))
                    chip.text = "$level ✔"
                }
                level <= unlocked -> {   // terbuka
                    chip.setBackgroundColor(Color.parseColor("#2196F3"))
                    chip.text = "$level"
                }
                else -> {                // terkunci
                    chip.setBackgroundColor(Color.parseColor("#475569"))
                    chip.text = "🔒"
                }
            }
        }

        findViewById<TextView>(R.id.tvStatPoints).text = "$points"
        findViewById<TextView>(R.id.tvStatLevel).text = "$unlocked"
        findViewById<TextView>(R.id.tvStatProgress).text = "${done * 100 / 6}%"

        tvStatRank.text = "…"
        ProgressManager.fetchMyRank(points) { rank ->
            if (!isFinishing) tvStatRank.text = rank?.toString() ?: "-"
        }
    }
}
