package com.example.gameedukasi

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Pembahasan Tantangan per level: tiap soal menampilkan jawaban pemain, jawaban yang benar,
 * dan penjelasannya. Data dari QuizReview (hasil pengerjaan terakhir).
 */
class ReviewJawabanActivity : AppCompatActivity() {

    private val titles = mapOf(
        2 to "Mengenal Variabel",
        3 to "Dunia Tipe Data",
        4 to "Tantangan Operator",
        5 to "Gerbang Percabangan",
        6 to "Perulangan Tanpa Akhir"
    )

    private lateinit var content: LinearLayout
    private lateinit var tvSummary: TextView
    private var level = 2

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SoundManager.init(this)
        level = intent.getIntExtra("LEVEL", 2)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0D47A1"))
        }

        // Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#082F6E"))
            setPadding(dp(16), 0, dp(16), 0)
        }
        header.addView(ImageButton(this).apply {
            setBackgroundResource(R.drawable.bg_back_button)
            setImageResource(R.drawable.ic_arrow_back_clean)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            setPadding(dp(9), dp(9), dp(9), dp(9))
            contentDescription = "Kembali"
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            setOnClickListener {
                SoundManager.playSfx(this@ReviewJawabanActivity, SoundManager.SfxType.CLICK)
                finish()
            }
        })
        header.addView(TextView(this).apply {
            text = "📝 Pembahasan Level $level – ${titles[level] ?: ""}"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginStart = dp(12) }
        })
        root.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(56)))

        // Isi
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        hideSystemUIFullscreen()   // harus SESUDAH setContentView agar bilah status benar-benar tersembunyi

        tvSummary = TextView(this).apply {
            setTextColor(Color.parseColor("#FFC107"))
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(10))
        }
        content.addView(tvSummary)

        val saved = QuizReview.load(this, level)
        if (saved != null) {
            show(saved, hasAnswers = true)
        } else {
            tvSummary.text = "Memuat jawabanmu dari database..."
            QuizReview.fetchRemote(this, level) { remote ->
                if (isFinishing || isDestroyed) return@fetchRemote
                if (remote != null) {
                    show(remote, hasAnswers = true)
                } else {
                    // Belum pernah mengerjakan / tidak ada koneksi: tampilkan soal + kunci jawaban saja
                    tvSummary.text = "Memuat soal..."
                    QuizRepository.load(this, level) { result ->
                        if (isFinishing || isDestroyed) return@load
                        if (result.questions.isEmpty()) {
                            tvSummary.text = "Pembahasan belum tersedia. Kerjakan Tantangan level ini terlebih dahulu."
                        } else {
                            show(result.questions.map { QuizReview.Entry(it, -1) }, hasAnswers = false)
                        }
                    }
                }
            }
        }
    }

    private fun show(entries: List<QuizReview.Entry>, hasAnswers: Boolean) {
        tvSummary.text = if (hasAnswers) {
            "Hasil terakhir: benar ${entries.count { it.isCorrect }} dari ${entries.size} soal"
        } else {
            "Jawabanmu belum tersimpan. Berikut kunci jawaban dan pembahasan (${entries.size} soal)."
        }
        entries.forEachIndexed { i, e -> content.addView(card(i + 1, e, hasAnswers)) }
    }

    private fun card(no: Int, e: QuizReview.Entry, hasAnswers: Boolean): LinearLayout {
        val q = e.question
        val verdict = when {
            !hasAnswers -> null
            e.chosen < 0 -> "⏱ Tidak dijawab" to "#64748B"
            e.isCorrect -> "✔ Benar" to "#16A34A"
            else -> "✘ Salah" to "#DC2626"
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }

            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(context).apply {
                    text = "Soal $no"
                    setTextColor(Color.parseColor("#0D47A1"))
                    textSize = 12.5f
                    setTypeface(typeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                if (verdict != null) {
                    addView(TextView(context).apply {
                        text = verdict.first
                        setTextColor(Color.WHITE)
                        textSize = 11.5f
                        setTypeface(typeface, Typeface.BOLD)
                        setPadding(dp(10), dp(3), dp(10), dp(3))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(10).toFloat()
                            setColor(Color.parseColor(verdict.second))
                        }
                    })
                }
            })

            addView(TextView(context).apply {
                text = q.question
                setTextColor(Color.parseColor("#0F172A"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(6), 0, dp(8))
            })

            q.options.forEachIndexed { idx, opt ->
                val isCorrect = idx == q.correctIndex
                val isChosenWrong = hasAnswers && idx == e.chosen && !isCorrect
                val (bg, fg, mark) = when {
                    isCorrect -> Triple("#DCFCE7", "#14532D", "✔")
                    isChosenWrong -> Triple("#FEE2E2", "#7F1D1D", "✘")
                    else -> Triple("#E2E8F0", "#334155", "○")
                }
                val tag = when {
                    isCorrect && hasAnswers && e.chosen == idx -> "   (jawabanmu – benar)"
                    isCorrect -> "   (jawaban benar)"
                    isChosenWrong -> "   (jawabanmu)"
                    else -> ""
                }
                addView(TextView(context).apply {
                    text = "$mark  $opt$tag"
                    setTextColor(Color.parseColor(fg))
                    textSize = 12.5f
                    typeface = Typeface.create(Typeface.MONOSPACE, if (isCorrect || isChosenWrong) Typeface.BOLD else Typeface.NORMAL)
                    setBackgroundColor(Color.parseColor(bg))
                    setPadding(dp(10), dp(7), dp(10), dp(7))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(4) }
                })
            }

            if (q.explanation.isNotBlank()) {
                addView(TextView(context).apply {
                    text = "Pembahasan:\n${q.explanation}"
                    setTextColor(Color.parseColor("#0369A1"))
                    textSize = 12f
                    setBackgroundColor(Color.parseColor("#E0F2FE"))
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4) }
                })
            }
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
