package com.example.gameedukasi

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MateriActivity : AppCompatActivity() {

    private data class MateriItem(
        val title: String,
        val description: String,
        val codeExample: String,
        val notes: String
    )

    private val materiList = listOf(
        MateriItem(
            title = "1. Variabel",
            description = "Variabel digunakan untuk menyimpan data atau nilai yang dapat digunakan dan diubah selama program berjalan, layaknya sebuah kotak penyimpanan berlabel.",
            codeExample = "int umur = 18;\nString nama = \"Mahasiswa UKDC\";\ndouble tinggi = 170.5;",
            notes = "• Setiap variabel memiliki nama unik sebagai identitas.\n• Setiap variabel memiliki tipe data sesuai jenis nilai yang disimpan.\n• Nilai di dalam variabel dapat diperbarui saat program dijalankan."
        ),
        MateriItem(
            title = "2. Tipe Data",
            description = "Tipe data menentukan jenis nilai apa yang boleh disimpan oleh sebuah variabel serta operasi apa yang dapat dilakukan terhadap nilai tersebut.",
            codeExample = "int jumlahSks = 20;          // Bilangan bulat\nfloat ipk = 3.85f;           // Bilangan desimal\nString prodi = \"Informatika\"; // Teks / Kalimat\nboolean lulus = true;        // Nilai benar/salah",
            notes = "• Integer (int): Untuk angka bulat tanpa koma.\n• Float / Double: Untuk angka pecahan atau desimal.\n• String: Untuk teks yang diapit tanda kutip ganda (\"...\").\n• Boolean: Hanya bernilai true (benar) atau false (salah)."
        ),
        MateriItem(
            title = "3. Operator",
            description = "Operator adalah simbol khusus yang digunakan untuk melakukan perhitungan matematika, membandingkan dua nilai, maupun menggabungkan kondisi logika.",
            codeExample = "int total = 10 + 5 * 2;        // Aritmetika (hasil: 20)\nboolean isDewasa = umur >= 17; // Perbandingan (true)\nboolean lolos = isDewasa && lulus; // Logika AND",
            notes = "• Operator Aritmetika: + (tambah), - (kurang), * (kali), / (bagi), % (sisa bagi).\n• Operator Perbandingan: == (sama dengan), != (tidak sama), >, <, >=, <=.\n• Operator Logika: && (DAN), || (ATAU), ! (BUKAN)."
        ),
        MateriItem(
            title = "4. Percabangan (If - Else)",
            description = "Percabangan memungkinkan program mengambil keputusan dan menjalankan blok kode yang berbeda berdasarkan suatu kondisi bernilai benar (true) atau salah (false).",
            codeExample = "int nilai = 85;\n\nif (nilai >= 75) {\n    println(\"Selamat, Anda Lulus!\");\n} else {\n    println(\"Silakan Ulangi Tantangan.\");\n}",
            notes = "• Blok 'if' dijalankan hanya jika kondisi di dalam kurung bernilai true.\n• Blok 'else' menjadi jalur alternatif jika kondisi 'if' bernilai false.\n• Gunakan 'else if' jika terdapat lebih dari dua pilihan kondisi."
        ),
        MateriItem(
            title = "5. Perulangan (For & While)",
            description = "Perulangan (Looping) digunakan untuk menjalankan blok kode yang sama secara berulang-ulang selama kondisi tertentu masih terpenuhi, sehingga kode lebih ringkas.",
            codeExample = "// Perulangan For (1 sampai 5)\nfor (i in 1..5) {\n    println(\"Langkah ke-\" + i)\n}\n\n// Perulangan While\nwhile (energi > 0) {\n    energi--\n}",
            notes = "• For Loop: Cocok digunakan jika jumlah perulangan sudah diketahui pasti.\n• While Loop: Mengulang terus selama syarat kondisi bernilai true.\n• Pastikan kondisi berhenti tercapai agar tidak terjadi infinite loop."
        )
    )

    private var currentIndex = 0
    private var isMissionMode = false
    private var lifeHud: LifeHud? = null
    private lateinit var topicButtons: List<Button>
    private lateinit var tvTitle: TextView
    private lateinit var tvDesc: TextView
    private lateinit var tvCode: TextView
    private lateinit var tvNotes: TextView
    private lateinit var btnPrev: Button
    private lateinit var btnNext: Button
    private lateinit var btnFinishMissionMateri: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_materi)

        hideSystemUI()
        SoundManager.init(this)

        isMissionMode = intent.getBooleanExtra("MISSION_MODE", false)
        val initialTopicIndex = intent.getIntExtra("INITIAL_TOPIC_INDEX", 0)

        tvTitle = findViewById(R.id.tvMateriTitle)
        tvDesc = findViewById(R.id.tvMateriDesc)
        tvCode = findViewById(R.id.tvMateriCode)
        tvNotes = findViewById(R.id.tvMateriNotes)
        btnPrev = findViewById(R.id.btnPrevMateri)
        btnNext = findViewById(R.id.btnNextMateri)
        btnFinishMissionMateri = findViewById(R.id.btnFinishMissionMateri)

        topicButtons = listOf(
            findViewById(R.id.btnTopic0),
            findViewById(R.id.btnTopic1),
            findViewById(R.id.btnTopic2),
            findViewById(R.id.btnTopic3),
            findViewById(R.id.btnTopic4)
        )

        topicButtons.forEachIndexed { index, button ->
            button.setOnClickListener {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                selectMateri(index)
            }
        }

        btnPrev.setOnClickListener {
            if (currentIndex > 0) {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                selectMateri(currentIndex - 1)
            }
        }

        btnNext.setOnClickListener {
            if (currentIndex < materiList.size - 1) {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                selectMateri(currentIndex + 1)
            }
        }

        if (isMissionMode) {
            btnFinishMissionMateri.visibility = View.VISIBLE
            btnFinishMissionMateri.setOnClickListener {
                SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                setResult(RESULT_OK)
                finish()
            }
        }

        findViewById<android.widget.ImageButton>(R.id.btnBackMateri).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            if (isMissionMode) {
                setResult(RESULT_CANCELED)
            }
            finish()
        }

        // HUD nyawa tetap tampil & berjalan saat membaca materi di dalam misi
        if (isMissionMode && LifeManager.running) {
            val header = findViewById<LinearLayout>(R.id.topBarMateri)
            lifeHud = LifeHud(this) {
                setResult(RESULT_CANCELED)
                finish()
            }
            lifeHud?.attach(header, 0, header.getChildAt(header.childCount - 1))
        }

        selectMateri(initialTopicIndex.coerceIn(0, materiList.size - 1))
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

    private fun selectMateri(index: Int) {
        currentIndex = index
        val item = materiList[index]

        tvTitle.text = item.title
        tvDesc.text = item.description
        tvCode.text = item.codeExample
        tvNotes.text = item.notes

        topicButtons.forEachIndexed { i, btn ->
            if (i == index) {
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFC107"))
                btn.setTextColor(Color.parseColor("#000000"))
            } else {
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1E3A5F"))
                btn.setTextColor(Color.parseColor("#FFFFFF"))
            }
        }

        btnPrev.isEnabled = index > 0
        btnPrev.alpha = if (index > 0) 1.0f else 0.4f

        btnNext.isEnabled = index < materiList.size - 1
        btnNext.alpha = if (index < materiList.size - 1) 1.0f else 0.4f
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