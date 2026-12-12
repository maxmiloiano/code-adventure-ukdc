package com.example.gameedukasi

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SelectLevelActivity : AppCompatActivity() {

    private lateinit var tvStarsLevel1: TextView
    private lateinit var tvStarsLevel2: TextView
    private lateinit var tvStarsLevel3: TextView
    private lateinit var tvStarsLevel4: TextView
    private lateinit var tvStarsLevel5: TextView
    private lateinit var tvStarsLevel6: TextView
    private lateinit var tvTotalPoints: TextView

    // Default awal: hanya Level 1 yang terbuka; Level 2 terbuka setelah Level 1 selesai
    private var unlockedLevel = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_select_level)

        hideSystemUI()
        SoundManager.init(this)

        tvStarsLevel1 = findViewById(R.id.tvStarsLevel1)
        tvStarsLevel2 = findViewById(R.id.tvStarsLevel2)
        tvStarsLevel3 = findViewById(R.id.tvStarsLevel3)
        tvStarsLevel4 = findViewById(R.id.tvStarsLevel4)
        tvStarsLevel5 = findViewById(R.id.tvStarsLevel5)
        tvStarsLevel6 = findViewById(R.id.tvStarsLevel6)
        tvTotalPoints = findViewById(R.id.tvTotalPoints)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }

        findViewById<LinearLayout>(R.id.btnLevel1).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            openMapLevel(1)
        }

        setupLockedOrUnlockedLevelClick(R.id.btnLevel2, 2)
        setupLockedOrUnlockedLevelClick(R.id.btnLevel3, 3)
        setupLockedOrUnlockedLevelClick(R.id.btnLevel4, 4)
        setupLockedOrUnlockedLevelClick(R.id.btnLevel5, 5)
        setupLockedOrUnlockedLevelClick(R.id.btnLevel6, 6)

        refreshLevelProgress()
    }

    private fun setupLockedOrUnlockedLevelClick(cardId: Int, levelNumber: Int) {
        findViewById<LinearLayout>(cardId).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            if (unlockedLevel >= levelNumber) {
                openMapLevel(levelNumber)
            } else {
                Toast.makeText(
                    this,
                    "Level $levelNumber masih terkunci! Selesaikan Level ${levelNumber - 1} terlebih dahulu.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
        refreshLevelProgress()
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
    }

    private fun refreshLevelProgress() {
        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        val starsLevel1 = prefs.getInt("LEVEL_1_STARS", 0)
        val starsLevel2 = prefs.getInt("LEVEL_2_STARS", 0)
        val starsLevel3 = prefs.getInt("LEVEL_3_STARS", 0)
        val starsLevel4 = prefs.getInt("LEVEL_4_STARS", 0)
        val starsLevel5 = prefs.getInt("LEVEL_5_STARS", 0)
        val starsLevel6 = prefs.getInt("LEVEL_6_STARS", 0)
        val totalPoints = prefs.getInt("TOTAL_POINTS", 0)

        // Default awal hanya Level 1 terbuka; Level 2 terbuka jika Level 1 sudah selesai (starsLevel1 > 0)
        val savedUnlocked = prefs.getInt("UNLOCKED_LEVEL", 1)
        unlockedLevel = maxOf(1, savedUnlocked)
        if (starsLevel1 > 0 && unlockedLevel < 2) unlockedLevel = 2
        if (starsLevel2 > 0 && unlockedLevel < 3) unlockedLevel = 3
        if (starsLevel3 > 0 && unlockedLevel < 4) unlockedLevel = 4
        if (starsLevel4 > 0 && unlockedLevel < 5) unlockedLevel = 5
        if (starsLevel5 > 0 && unlockedLevel < 6) unlockedLevel = 6

        tvTotalPoints.text = "⭐ Total Poin: $totalPoints"
        applyStarDisplay(tvStarsLevel1, starsLevel1)

        updateDynamicLevelCard(
            levelNumber = 2,
            cardId = R.id.btnLevel2,
            badgeId = R.id.tvBadgeLevel2,
            titleId = R.id.tvTitleLevel2,
            subId = R.id.tvSubLevel2,
            starsTextView = tvStarsLevel2,
            stars = starsLevel2
        )
        updateDynamicLevelCard(
            levelNumber = 3,
            cardId = R.id.btnLevel3,
            badgeId = R.id.tvBadgeLevel3,
            titleId = R.id.tvTitleLevel3,
            subId = R.id.tvSubLevel3,
            starsTextView = tvStarsLevel3,
            stars = starsLevel3
        )
        updateDynamicLevelCard(
            levelNumber = 4,
            cardId = R.id.btnLevel4,
            badgeId = R.id.tvBadgeLevel4,
            titleId = R.id.tvTitleLevel4,
            subId = R.id.tvSubLevel4,
            starsTextView = tvStarsLevel4,
            stars = starsLevel4
        )
        updateDynamicLevelCard(
            levelNumber = 5,
            cardId = R.id.btnLevel5,
            badgeId = R.id.tvBadgeLevel5,
            titleId = R.id.tvTitleLevel5,
            subId = R.id.tvSubLevel5,
            starsTextView = tvStarsLevel5,
            stars = starsLevel5
        )
        updateDynamicLevelCard(
            levelNumber = 6,
            cardId = R.id.btnLevel6,
            badgeId = R.id.tvBadgeLevel6,
            titleId = R.id.tvTitleLevel6,
            subId = R.id.tvSubLevel6,
            starsTextView = tvStarsLevel6,
            stars = starsLevel6
        )
    }

    private fun updateDynamicLevelCard(
        levelNumber: Int,
        cardId: Int,
        badgeId: Int,
        titleId: Int,
        subId: Int,
        starsTextView: TextView,
        stars: Int
    ) {
        val card = findViewById<LinearLayout>(cardId)
        val badge = findViewById<TextView>(badgeId)
        val title = findViewById<TextView>(titleId)
        val sub = findViewById<TextView>(subId)

        if (unlockedLevel >= levelNumber) {
            card.setBackgroundColor(Color.WHITE)
            badge.setBackgroundColor(Color.parseColor("#2196F3"))
            badge.setTextColor(Color.WHITE)
            title.setTextColor(Color.BLACK)
            sub.setTextColor(Color.parseColor("#666666"))
            applyStarDisplay(starsTextView, stars)
        } else {
            card.setBackgroundColor(Color.parseColor("#B0BEC5"))
            badge.setBackgroundColor(Color.parseColor("#90A4AE"))
            badge.setTextColor(Color.parseColor("#37474F"))
            title.setTextColor(Color.parseColor("#37474F"))
            sub.setTextColor(Color.parseColor("#546E7A"))
            starsTextView.text = "🔒"
            starsTextView.setTextColor(Color.parseColor("#37474F"))
        }
    }

    private fun applyStarDisplay(textView: TextView, stars: Int) {
        when (stars) {
            3 -> {
                textView.text = "⭐⭐⭐"
                textView.setTextColor(Color.parseColor("#FFC107"))
            }
            2 -> {
                textView.text = "⭐⭐☆"
                textView.setTextColor(Color.parseColor("#FFC107"))
            }
            1 -> {
                textView.text = "⭐☆☆"
                textView.setTextColor(Color.parseColor("#FFC107"))
            }
            else -> {
                textView.text = "☆☆☆"
                textView.setTextColor(Color.parseColor("#9E9E9E"))
            }
        }
    }

    private fun openMapLevel(level: Int) {
        val intent = Intent(this, MapActivity::class.java)
        intent.putExtra("SELECTED_LEVEL", level)
        startActivity(intent)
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