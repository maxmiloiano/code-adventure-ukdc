package com.example.gameedukasi

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Halaman tamat: ditampilkan setelah semua level (1-6) selesai. */
class GameFinishActivity : AppCompatActivity() {

    companion object {
        private val LEVEL_TITLES = listOf(
            "Petualangan Dimulai", "Mengenal Variabel", "Dunia Tipe Data",
            "Tantangan Operator", "Gerbang Percabangan", "Perulangan Tanpa Akhir"
        )
        private const val MAX_STARS = 18    // 6 level x 3 bintang
        private const val MAX_POINTS = 600  // 6 level x 100 poin

        private fun starsOf(ctx: Context, level: Int) =
            ctx.getSharedPreferences("GamePrefs", Context.MODE_PRIVATE).getInt("LEVEL_${level}_STARS", 0)

        /** Game tamat bila keenam level sudah punya bintang. */
        fun isGameFinished(ctx: Context) = (1..6).all { starsOf(ctx, it) > 0 }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game_finish)
        hideSystemUIFullscreen()
        SoundManager.init(this)
        findViewById<View>(R.id.cardGameFinish).capWidthToScreen()

        // Halaman Pilih Level masih ada di belakang halaman ini
        findViewById<Button>(R.id.btnFinishLevels).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }
        findViewById<Button>(R.id.btnFinishLeaderboard).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(Intent(this, LeaderboardActivity::class.java))
        }
        findViewById<Button>(R.id.btnFinishMenu).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            startActivity(
                Intent(this, MainMenuActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
            finish()
        }

        renderResult()
        if (savedInstanceState == null) SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }

    private fun renderResult() {
        val points = getSharedPreferences("GamePrefs", MODE_PRIVATE).getInt("TOTAL_POINTS", 0)
        val totalStars = (1..6).sumOf { starsOf(this, it) }

        AvatarHelper.applyFace(this, findViewById<ImageView>(R.id.imgFinishFace))
        findViewById<TextView>(R.id.tvFinishName).text = ProgressManager.displayName()
        findViewById<TextView>(R.id.tvFinishPredicate).text = when {
            totalStars == MAX_STARS -> "🥇 Predikat: Master Pemrograman"
            totalStars >= 14 -> "🥈 Predikat: Programmer Hebat"
            else -> "🥉 Predikat: Programmer Muda"
        }
        findViewById<TextView>(R.id.tvFinishPoints).text = "Total Poin\n$points / $MAX_POINTS"
        findViewById<TextView>(R.id.tvFinishStars).text = "Bintang\n$totalStars / $MAX_STARS"
        findViewById<TextView>(R.id.tvFinishTip).text = if (totalStars == MAX_STARS) {
            "Sempurna! Semua bintang sudah kamu kumpulkan."
        } else {
            "Ingin predikat lebih tinggi? Ulangi level yang belum ⭐⭐⭐ lewat Pilih Level."
        }

        val grid = findViewById<GridLayout>(R.id.gridFinishLevels)
        LEVEL_TITLES.forEachIndexed { i, title ->
            val stars = starsOf(this, i + 1).coerceIn(0, 3)
            val row = TextView(this).apply {
                text = "${i + 1}. $title  ${"⭐".repeat(stars)}${"☆".repeat(3 - stars)}"
                textSize = 12f
                setTextColor(Color.WHITE)
                setPadding(0, 6, 0, 6)
            }
            grid.addView(row, GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED),
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0 })
        }

        val tvRank = findViewById<TextView>(R.id.tvFinishRank)
        tvRank.text = "Peringkat\n…"
        ProgressManager.fetchMyRank(points) { rank ->
            if (!isFinishing) tvRank.text = "Peringkat\n${rank ?: "-"}"
        }
    }
}
