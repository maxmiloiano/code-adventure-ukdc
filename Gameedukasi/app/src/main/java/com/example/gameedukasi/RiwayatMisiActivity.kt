package com.example.gameedukasi

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Riwayat Misi Pemain (mockup 16B): daftar level dengan status, waktu selesai, dan poin. */
class RiwayatMisiActivity : AppCompatActivity() {

    private enum class Status { DONE, PROGRESS, LOCKED }

    private data class Item(
        val level: Int,
        val title: String,
        val sub: String,
        val status: Status,
        val doneAt: Long,
        val points: Int,
        val stars: Int
    )

    private val titles = listOf(
        "Petualangan Dimulai" to "Menjelajahi Ruangan Kampus",
        "Mengenal Variabel" to "Konsep variabel",
        "Dunia Tipe Data" to "Integer, Float, String, Boolean",
        "Tantangan Operator" to "Aritmetika, Perbandingan, Logika",
        "Gerbang Percabangan" to "Struktur If - Else",
        "Perulangan Tanpa Akhir" to "Perulangan For dan While"
    )

    private lateinit var listRiwayat: LinearLayout
    private lateinit var chips: List<TextView>
    private var filter = 0   // 0 = semua, 1 = selesai, 2 = progres

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_riwayat_misi)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        findViewById<ImageButton>(R.id.btnBackRiwayat).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }

        listRiwayat = findViewById(R.id.listRiwayat)
        chips = listOf(
            findViewById(R.id.chipAll),
            findViewById(R.id.chipDone),
            findViewById(R.id.chipProgress)
        )
        chips.forEachIndexed { i, c ->
            c.setOnClickListener {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                filter = i
                render()
            }
        }
        render()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun loadItems(): List<Item> {
        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        val unlocked = prefs.getInt("UNLOCKED_LEVEL", 1).coerceIn(1, 6)
        val fmt = SimpleDateFormat("dd MMM yyyy, HH.mm", Locale("id", "ID"))
        return (1..6).map { level ->
            val stars = prefs.getInt("LEVEL_${level}_STARS", 0)
            val points = prefs.getInt("LEVEL_${level}_POINTS", 0)
            val doneAt = prefs.getLong("LEVEL_${level}_DONE_AT", 0L)
            val name = titles[level - 1].first
            when {
                stars > 0 -> Item(
                    level, name,
                    if (doneAt > 0L) "Selesai – ${fmt.format(Date(doneAt))}" else "Selesai",
                    Status.DONE, doneAt, points, stars
                )
                level <= unlocked -> Item(level, name, "Dalam Progres", Status.PROGRESS, 0L, 0, 0)
                else -> Item(level, name, "Terkunci", Status.LOCKED, 0L, 0, 0)
            }
        }
    }

    private fun render() {
        // Gaya chip filter
        chips.forEachIndexed { i, c ->
            if (i == filter) {
                c.setBackgroundResource(R.drawable.bg_chip_filter_on)
                c.setTextColor(Color.WHITE)
            } else {
                c.setBackgroundResource(R.drawable.bg_chip_filter)
                c.setTextColor(Color.parseColor("#0D47A1"))
            }
        }

        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        findViewById<TextView>(R.id.tvTotalRiwayat).text =
            "🏆 Total Poin Diperoleh :  ${prefs.getInt("TOTAL_POINTS", 0)}"

        listRiwayat.removeAllViews()
        val items = loadItems().filter {
            when (filter) {
                1 -> it.status == Status.DONE
                2 -> it.status == Status.PROGRESS
                else -> true
            }
        }
        if (items.isEmpty()) {
            listRiwayat.addView(TextView(this).apply {
                text = if (filter == 1) "Belum ada misi yang selesai." else "Tidak ada misi dalam progres."
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(40), 0, 0)
            })
            return
        }
        items.forEach { listRiwayat.addView(row(it)) }
    }

    private fun actionChip(label: String, colorHex: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 11.5f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(colorHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener {
                SoundManager.playSfx(this@RiwayatMisiActivity, SoundManager.SfxType.CLICK)
                onClick()
            }
        }

    private fun row(item: Item): LinearLayout {
        val (statusColor, iconText) = when (item.status) {
            Status.DONE -> "#16A34A" to "✔"
            Status.PROGRESS -> "#F59E0B" to "⏳"
            Status.LOCKED -> "#94A3B8" to "🔒"
        }
        val subColor = when (item.status) {
            Status.DONE -> "#15803D"
            Status.PROGRESS -> "#B45309"
            Status.LOCKED -> "#64748B"
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(4) }

            addView(TextView(context).apply {
                text = iconText
                setTextColor(Color.WHITE)
                textSize = 16f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(statusColor))
                }
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            })

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(12)
                }
                addView(TextView(context).apply {
                    text = "Level ${item.level} – ${item.title}"
                    setTextColor(Color.parseColor("#0F172A"))
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                })
                addView(TextView(context).apply {
                    text = item.sub + if (item.status == Status.DONE) "   " + "⭐".repeat(item.stars) else ""
                    setTextColor(Color.parseColor(subColor))
                    textSize = 11.5f
                })
                // Level 2-6 yang sudah selesai: akses ulang Materi & Pembahasan soal
                if (item.status == Status.DONE && item.level >= 2) {
                    addView(LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(6) }
                        addView(actionChip("📖 Buka Materi", "#0284C7") {
                            startActivity(
                                Intent(this@RiwayatMisiActivity, MateriActivity::class.java)
                                    .putExtra("INITIAL_TOPIC_INDEX", item.level - 2)
                            )
                        })
                        addView(actionChip("📝 Lihat Pembahasan", "#16A34A") {
                            startActivity(
                                Intent(this@RiwayatMisiActivity, ReviewJawabanActivity::class.java)
                                    .putExtra("LEVEL", item.level)
                            )
                        })
                    })
                }
            })

            addView(TextView(context).apply {
                text = if (item.status == Status.DONE) "+${item.points} Poin" else "–"
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            })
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
}
