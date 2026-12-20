package com.example.gameedukasi

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class TantanganActivity : AppCompatActivity() {

    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvQuestionTimer: TextView
    private lateinit var tvQuestionProgress: TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var tvQuestionHint: TextView
    private lateinit var optionButtons: List<Button>
    private lateinit var btnCheckAnswer: Button

    // Overlay Hasil Tantangan
    private lateinit var resultOverlay: FrameLayout
    private lateinit var tvResultBanner: TextView
    private lateinit var tvResultExplanation: TextView
    private lateinit var btnNextQuestion: Button

    // Overlay Memuat Soal dari database
    private lateinit var loadingOverlay: FrameLayout
    private lateinit var progressLoading: ProgressBar
    private lateinit var tvLoadingText: TextView
    private lateinit var btnLoadingBack: Button

    private var selectedLevel = 2
    private var questions: List<QuizQuestion> = emptyList()
    private var currentQuestionIndex = 0
    private var selectedOptionIndex = -1
    private var correctCount = 0
    private var answers = IntArray(0)          // jawaban pemain per soal (-1 = tidak dijawab)

    private var questionTimer: CountDownTimer? = null
    private var isTimeUp = false
    private var lifeHud: LifeHud? = null
    private val questionDurationMillis = 60_000L // 1 menit per soal

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tantangan)

        hideSystemUI()
        SoundManager.init(this)

        selectedLevel = intent.getIntExtra("SELECTED_LEVEL", 2)

        tvHeaderTitle = findViewById(R.id.tvHeaderTantanganTitle)
        tvQuestionTimer = findViewById(R.id.tvQuestionTimer)
        tvQuestionProgress = findViewById(R.id.tvQuestionProgress)
        tvQuestionText = findViewById(R.id.tvQuestionText)
        tvQuestionHint = findViewById(R.id.tvQuestionHint)
        btnCheckAnswer = findViewById(R.id.btnCheckAnswer)

        optionButtons = listOf(
            findViewById(R.id.btnOption0),
            findViewById(R.id.btnOption1),
            findViewById(R.id.btnOption2),
            findViewById(R.id.btnOption3)
        )

        resultOverlay = findViewById(R.id.resultOverlay)
        tvResultBanner = findViewById(R.id.tvResultBanner)
        tvResultExplanation = findViewById(R.id.tvResultExplanation)
        btnNextQuestion = findViewById(R.id.btnNextQuestion)

        loadingOverlay = findViewById(R.id.loadingOverlay)
        progressLoading = findViewById(R.id.progressLoading)
        tvLoadingText = findViewById(R.id.tvLoadingText)
        btnLoadingBack = findViewById(R.id.btnLoadingBack)
        btnLoadingBack.setOnClickListener {
            setResult(RESULT_CANCELED)
            finish()
        }

        findViewById<ImageButton>(R.id.btnBackTantangan).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            questionTimer?.cancel()
            setResult(RESULT_CANCELED)
            finish()
        }

        // HUD nyawa tetap tampil & berjalan saat mengerjakan soal tantangan
        if (LifeManager.running) {
            val header = findViewById<LinearLayout>(R.id.headerTantangan)
            lifeHud = LifeHud(this) {
                questionTimer?.cancel()
                setResult(RESULT_CANCELED)
                finish()
            }
            lifeHud?.attach(header, header.indexOfChild(tvQuestionTimer))
        }

        optionButtons.forEachIndexed { idx, btn ->
            btn.setOnClickListener {
                if (isTimeUp || questions.isEmpty()) return@setOnClickListener
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                selectOption(idx)
            }
        }

        btnCheckAnswer.setOnClickListener {
            if (questions.isEmpty()) return@setOnClickListener
            if (isTimeUp) {
                Toast.makeText(this, "Waktu soal sudah habis!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (selectedOptionIndex == -1) {
                Toast.makeText(this, "Pilih salah satu jawaban terlebih dahulu!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            questionTimer?.cancel()
            checkCurrentAnswer()
        }

        btnNextQuestion.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            resultOverlay.visibility = View.GONE

            if (currentQuestionIndex < questions.size - 1) {
                currentQuestionIndex++
                renderCurrentQuestion()
            } else {
                questionTimer?.cancel()
                QuizReview.save(this, selectedLevel, questions, answers)   // untuk halaman Pembahasan
                QuizReview.syncUp(selectedLevel, questions, answers, correctCount) // simpan ke database
                intent.putExtra("QUIZ_CORRECT_COUNT", correctCount)
                intent.putExtra("QUIZ_TOTAL_COUNT", questions.size)
                setResult(RESULT_OK, intent)
                finish()
            }
        }

        // Khusus admin: tekan lama judul untuk mengisi database soal dari assets/quiz_seed.json
        tvHeaderTitle.setOnLongClickListener {
            QuizRepository.seedFromAssets(this) { ok, msg ->
                Toast.makeText(this, if (ok) msg else "Seed gagal: $msg", Toast.LENGTH_LONG).show()
            }
            true
        }

        loadQuestions()
    }

    /** Ambil soal level ini dari database (Firestore), dengan cadangan cache lokal bila offline. */
    private fun loadQuestions() {
        loadingOverlay.visibility = View.VISIBLE
        progressLoading.visibility = View.VISIBLE
        btnLoadingBack.visibility = View.GONE
        tvLoadingText.text = "Memuat soal tantangan..."

        // Tiap Game Over di level ini menaikkan LEVEL_n_ATTEMPT -> pemain mendapat set soal berikutnya
        val attempt = getSharedPreferences("GamePrefs", MODE_PRIVATE).getInt("LEVEL_${selectedLevel}_ATTEMPT", 0)
        QuizRepository.load(this, selectedLevel, attempt) { result ->
            if (isFinishing || isDestroyed) return@load
            if (result.questions.isEmpty()) {
                progressLoading.visibility = View.GONE
                tvLoadingText.text = "Soal untuk level ini belum tersedia.\nPeriksa koneksi internet lalu coba lagi."
                btnLoadingBack.visibility = View.VISIBLE
                return@load
            }
            questions = result.questions
            answers = IntArray(questions.size) { -1 }
            currentQuestionIndex = 0
            correctCount = 0
            loadingOverlay.visibility = View.GONE
            if (result.source != QuizSource.SERVER && result.reason != QuizReason.NONE) {
                val msg = when (result.reason) {
                    QuizReason.EMPTY ->
                        if (result.detail.contains("PERMISSION_DENIED", ignoreCase = true))
                            "Soal belum ada di database. Login sekali dengan akun admin agar soal terisi otomatis."
                        else
                            "Soal belum ada di database. Memakai soal cadangan di aplikasi."
                    QuizReason.TIMEOUT ->
                        "Koneksi ke database lambat. Memakai soal tersimpan di perangkat."
                    QuizReason.ERROR ->
                        if (result.detail.contains("PERMISSION_DENIED", ignoreCase = true))
                            "Akses database ditolak: Firestore Rules belum dipublish / belum memuat quiz_questions."
                        else
                            "Gagal membaca database: ${result.detail.take(80)}"
                    QuizReason.NONE -> "Memakai soal tersimpan di perangkat."
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            }
            renderCurrentQuestion()
        }
    }

    private fun startQuestionTimer() {
        questionTimer?.cancel()
        isTimeUp = false
        setAnswerControlsEnabled(true)
        updateTimerLabel(questionDurationMillis)

        questionTimer = object : CountDownTimer(questionDurationMillis, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                updateTimerLabel(millisUntilFinished)
            }

            override fun onFinish() {
                isTimeUp = true
                updateTimerLabel(0L)
                setAnswerControlsEnabled(false)

                val q = questions[currentQuestionIndex]
                SoundManager.playSfx(this@TantanganActivity, SoundManager.SfxType.CLICK)
                tvResultBanner.text = "Waktu Habis!"
                tvResultBanner.setBackgroundColor(Color.parseColor("#64748B"))
                tvResultExplanation.text = "Waktu pengerjaan 1 menit untuk soal ini telah berakhir sehingga jawaban dikunci.\n\n${q.explanation}"
                btnNextQuestion.text = if (currentQuestionIndex == questions.size - 1) "Selesai & Kembali" else "Lanjut"
                resultOverlay.visibility = View.VISIBLE
            }
        }.start()
    }

    private fun updateTimerLabel(millisUntilFinished: Long) {
        val totalSeconds = (millisUntilFinished / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        tvQuestionTimer.text = String.format("⏱ %02d:%02d", minutes, seconds)

        when {
            totalSeconds <= 10L -> {
                tvQuestionTimer.setTextColor(Color.parseColor("#F87171"))
                tvQuestionTimer.setBackgroundColor(Color.parseColor("#450A0A"))
            }
            totalSeconds <= 20L -> {
                tvQuestionTimer.setTextColor(Color.parseColor("#FACC15"))
                tvQuestionTimer.setBackgroundColor(Color.parseColor("#422006"))
            }
            else -> {
                tvQuestionTimer.setTextColor(Color.parseColor("#4ADE80"))
                tvQuestionTimer.setBackgroundColor(Color.parseColor("#0F172A"))
            }
        }
    }

    private fun setAnswerControlsEnabled(enabled: Boolean) {
        optionButtons.forEach { btn ->
            btn.isEnabled = enabled
            btn.alpha = if (enabled) 1.0f else 0.55f
        }
        btnCheckAnswer.isEnabled = enabled
        btnCheckAnswer.alpha = if (enabled) 1.0f else 0.55f
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
        lifeHud?.start()
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
        lifeHud?.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        questionTimer?.cancel()
    }

    private fun renderCurrentQuestion() {
        val q = questions[currentQuestionIndex]
        selectedOptionIndex = -1

        tvHeaderTitle.text = "Tantangan ${currentQuestionIndex + 1} — ${getTopicTitle(selectedLevel)}"
        tvQuestionProgress.text = "Soal ${currentQuestionIndex + 1}/${questions.size}"
        tvQuestionText.text = q.question
        tvQuestionHint.text = q.hint

        optionButtons.forEachIndexed { idx, btn ->
            if (idx < q.options.size) {
                btn.visibility = View.VISIBLE
                btn.text = "○  ${q.options[idx]}"
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E2E8F0"))
                btn.setTextColor(Color.parseColor("#0F172A"))
            } else {
                btn.visibility = View.GONE
            }
        }

        startQuestionTimer()
    }

    private fun selectOption(index: Int) {
        if (isTimeUp) return
        selectedOptionIndex = index
        val q = questions[currentQuestionIndex]

        optionButtons.forEachIndexed { idx, btn ->
            if (idx >= q.options.size) return@forEachIndexed
            if (idx == index) {
                btn.text = "✔  ${q.options[idx]}"
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#4ADE80"))
                btn.setTextColor(Color.parseColor("#052E16"))
            } else {
                btn.text = "○  ${q.options[idx]}"
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#E2E8F0"))
                btn.setTextColor(Color.parseColor("#0F172A"))
            }
        }
    }

    private fun checkCurrentAnswer() {
        val q = questions[currentQuestionIndex]
        val isCorrect = (selectedOptionIndex == q.correctIndex)
        answers[currentQuestionIndex] = selectedOptionIndex

        if (isCorrect) {
            correctCount++
            SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
            tvResultBanner.text = "Jawaban Benar!"
            tvResultBanner.setBackgroundColor(Color.parseColor("#16A34A"))
        } else {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            tvResultBanner.text = "Jawaban Kurang Tepat!"
            tvResultBanner.setBackgroundColor(Color.parseColor("#DC2626"))
        }

        tvResultExplanation.text = q.explanation
        btnNextQuestion.text = if (currentQuestionIndex == questions.size - 1) "Selesai & Kembali" else "Lanjut"
        resultOverlay.visibility = View.VISIBLE
    }

    private fun getTopicTitle(level: Int): String {
        return when (level) {
            2 -> "Mengenal Variabel"
            3 -> "Dunia Tipe Data"
            4 -> "Tantangan Operator"
            5 -> "Gerbang Percabangan"
            6 -> "Perulangan Tanpa Akhir"
            else -> "Dasar Pemrograman"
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
}