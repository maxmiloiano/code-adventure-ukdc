package com.example.gameedukasi

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.AnimationDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import kotlin.math.abs

class MapActivity : AppCompatActivity() {

    private lateinit var mapLayout: ConstraintLayout
    private lateinit var roomLabelsContainer: FrameLayout
    private lateinit var imgPlayer: ImageView
    private lateinit var btnBackMap: ImageButton
    private lateinit var tvLocationTitle: TextView
    private lateinit var tvMissionStatus: TextView
    private lateinit var cardLevel1Mission: LinearLayout   // TAMBAHAN: kotak misi Lv.1 (foto karakter + status)
    private lateinit var imgHudFace: ImageView             // TAMBAHAN: foto wajah karakter di HUD
    private lateinit var tvStarCounter: TextView           // TAMBAHAN: bintang/poin di kanan atas
    private lateinit var heartViews: List<ImageView>        // TAMBAHAN: 4 ikon nyawa
    private lateinit var cardMainMission: LinearLayout
    private lateinit var imgMissionAvatar: ImageView
    private lateinit var tvMainMissionTitle: TextView
    private lateinit var tvMainMissionDesc: TextView
    private lateinit var npcContainer: LinearLayout
    private lateinit var tvNpcNameTag: TextView
    private lateinit var imgNpcDosen: ImageView
    private lateinit var btnTalkDosen: Button
    private lateinit var joystickView: JoystickView
    private lateinit var actionButtonsContainer: LinearLayout
    private lateinit var btnEnter: Button

    // Komponen Panel Dialog NPC Interaktif (Efek Typewriter + Pilihan Pertanyaan)
    private lateinit var dialogNpcContainer: ConstraintLayout
    private lateinit var dialogChoicesContainer: LinearLayout
    private lateinit var btnChoice1: Button
    private lateinit var btnChoice2: Button
    private lateinit var btnChoice3: Button
    private lateinit var btnChoice4: Button
    private lateinit var imgDialogSpeaker: ImageView
    private lateinit var tvDialogSpeakerName: TextView
    private lateinit var scrollDialogText: ScrollView
    private lateinit var tvDialogSpeechText: TextView
    private lateinit var btnCloseNpcDialog: Button
    private lateinit var btnDialogNextStep: Button

    // Komponen Overlay Detail Misi
    private lateinit var missionDetailOverlay: FrameLayout
    private lateinit var scrollMissionDetail: View
    private lateinit var btnBackMissionDetail: ImageButton
    private lateinit var tvDetailMissionTitle: TextView
    private lateinit var tvDetailMissionSub: TextView
    private lateinit var tvCheckTask1: TextView
    private lateinit var tvCheckTask2: TextView
    private lateinit var tvCheckTask3: TextView
    private lateinit var tvCheckTask4: TextView
    private lateinit var tvObjective1: TextView
    private lateinit var tvObjective2: TextView
    private lateinit var tvObjective3: TextView
    private lateinit var tvObjective4: TextView
    private lateinit var btnStartSubMission: Button

    // ===== SISTEM NYAWA (TAMBAHAN) =====
    // Nyawa berkurang 1 setiap interval waktu bermain. Waktu berhenti saat dialog/overlay terbuka,
    // saat layar tidak aktif (mis. di Materi/Tantangan), dan saat misi sudah selesai.
    private val maxLives = 4
    private var lives = maxLives
    private var isScreenActive = false
    private var levelFinished = false
    private var gameOverShown = false
    private val LIFE_TICK_MS = 100L
    private var awayInMission = false          // true saat membuka Materi/Tantangan: nyawa tetap jalan
    private val lifeHandler = Handler(Looper.getMainLooper())
    private val lifeRunnable = object : Runnable {
        override fun run() {
            tickLife()
            lifeHandler.postDelayed(this, LIFE_TICK_MS)
        }
    }

    private var moveX = 0f
    private var moveY = 0f
    private var baseSpeed = 6f
    private var speedMultiplier = 1.0f

    // Variabel untuk mengontrol status Animasi Frame-by-Frame
    private var currentAnimResId: Int = 0
    private var activeAnimation: AnimationDrawable? = null
    private var isWalking = false

    // Cooldown anti-lompat berantai saat pindah area
    private var areaTransitionCooldownUntil = 0L

    private var currentLevel = 1
    private var currentArea = 0
    private var currentFloor = 1
    private var activeKelasLt4Name = "VL 4C - Ruang Kelas Sedang"
    private var activeRoomLt5 = 0   // urutan di floor5Rooms, dipakai area 38
    private var activeRoomLt6 = 0   // urutan di floor6Rooms, dipakai area 39

    // Pelacakan Tugas Misi Level 1 (Kontrol + Jelajah Semua Lantai 1 s/d 9 UKDC)
    private var taskMoved = false
    private var taskActionUsed = false
    private val visitedFloors = mutableSetOf<Int>()
    private var walkedOnFloor9 = false
    private var level1MissionShown = false

    // Status percakapan & tahapan misi Level 2 - 6 serta NPC Staff PMB
    private var missionProgressStage = 0
    private var lastQuizCorrectCount = 5
    private var lastQuizTotalCount = 5          // jumlah soal diambil dari database
    private var activeDialogNpc: NpcInfo? = null
    private var activeDialogLines: List<DialogLine> = emptyList()
    private var currentDialogIndex = 0
    private var showChoicesAfterLines = true
    private var showMissionResultAfterDialog = false

    private val materiMissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            missionProgressStage = 2
            activeDialogNpc?.let { npc ->
                SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                showMissionDetailChecklist(npc)
            }
        }
    }

    private val tantanganMissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            missionProgressStage = 3
            lastQuizCorrectCount = result.data?.getIntExtra("QUIZ_CORRECT_COUNT", 5) ?: 5
            lastQuizTotalCount = (result.data?.getIntExtra("QUIZ_TOTAL_COUNT", 5) ?: 5).coerceAtLeast(1)
            activeDialogNpc?.let { npc ->
                SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                showMissionDetailChecklist(npc)
            }
        }
    }

    // Typewriter animation state
    private val typewriterHandler = Handler(Looper.getMainLooper())
    private var fullSpeechText = ""
    private var charIndex = 0
    private var isTyping = false

    private val typewriterRunnable = object : Runnable {
        override fun run() {
            if (charIndex < fullSpeechText.length) {
                charIndex++
                tvDialogSpeechText.text = fullSpeechText.substring(0, charIndex)
                scrollDialogText.post { scrollDialogText.fullScroll(View.FOCUS_DOWN) }
                typewriterHandler.postDelayed(this, 22L)
            } else {
                isTyping = false
                onSpeechTypingFinished()
            }
        }
    }

    private data class DialogLine(
        val speakerName: String,
        val speakerAvatarRes: Int,
        val text: String
    )

    private data class RoomSign(
        val code: String,
        val fullName: String,
        val xRatio: Float,
        val yRatio: Float
    )

    private data class NpcInfo(
        val name: String,
        val roleTitle: String,
        val roomCode: String,
        val roomName: String,
        val drawableRes: Int,
        val hasMission: Boolean,
        val topicLevel: Int,
        val materiTopicIndex: Int,
        val topicKeyword: String,
        val introGreeting: String,
        val choice1Label: String,
        val choice1Answer: String,
        val choice2Label: String,
        val choice2Answer: String,
        val choice3Label: String,
        val choice3Answer: String,
        val choice4Label: String,
        val choice4Answer: String,
        val missionTitle: String,
        val missionSubtitle: String,
        val objectiveLearnText: String
    )

    // NPC Staff PMB UKDC di Lobby Gedung UKDC (Lt. 1)
    private val staffPmbClara = NpcInfo(
        name = "Clara Heranis Singal",
        roleTitle = "Staff PMB UKDC",
        roomCode = "PMB LT. 1",
        roomName = "Ruang Penerimaan Mahasiswa Baru (PMB) UKDC",
        drawableRes = R.drawable.staff_clara_pmb,
        hasMission = false,
        topicLevel = 0,
        materiTopicIndex = 0,
        topicKeyword = "PMB UKDC",
        introGreeting = "Halo, Selamat Datang di Universitas Katolik Darma Cendika (UKDC)! Saya Clara Heranis Singal, Staff Penerimaan Mahasiswa Baru (PMB) UKDC. Ada informasi pendaftaran mahasiswa baru yang ingin kamu tanyakan?",
        choice1Label = "Bagaimana alur & jadwal pendaftaran UKDC?",
        choice1Answer = "Alur pendaftaran di UKDC terdiri dari 5 langkah:\n" +
                "1. Pembelian formulir pendaftaran di kampus UKDC.\n" +
                "2. Mengisi dan melengkapi berkas pendaftaran.\n" +
                "3. Melakukan pembayaran uang pembinaan.\n" +
                "4. Mengikuti Tes Potensi Akademik & Jurusan.\n" +
                "5. Menerima Surat Penerimaan & rincian pembayaran.\n\n" +
                "Jadwal Pendaftaran: Gelombang 1 (Sept – Feb), Gelombang 2 (Maret – Juni), dan Gelombang 3 (Juli – Agustus).",
        choice2Label = "Program Studi apa saja yang tersedia di UKDC?",
        choice2Answer = "UKDC memiliki berbagai Program Studi unggulan:\n" +
                "• Ilmu Informatika (Software Engineering & Computer Science)\n" +
                "• Teknik Industri\n" +
                "• Arsitektur\n" +
                "• Manajemen (Pemasaran & Perhotelan)\n" +
                "• Akuntansi (Audit Internal, Eksternal & Pajak)\n" +
                "• Ilmu Hukum (Reguler, Internship, Enrichment Program 1 & 2)\n" +
                "• Akupunktur & Pengobatan Herbal (D4)",
        choice3Label = "Berapa rincian biaya pendaftaran & kuliah?",
        choice3Answer = "Rincian biaya pendidikan di UKDC:\n" +
                "• Biaya Formulir Pendaftaran: Rp 250.000,-\n" +
                "• Biaya Pembinaan: Rp 1.750.000,-\n" +
                "• Uang Pengembangan Prodi Ilmu Informatika: Gelombang 1 (Rp 7.600.000 – Rp 8.000.000), Gelombang 2 (Rp 8.550.000 – Rp 9.000.000), Gelombang 3 (Rp 9.500.000 – Rp 10.000.000).\n" +
                "• SPP/Semester Ilmu Informatika: Total Rp 6.600.000 (Bulan ke-1 Rp 2.100.000, Bulan ke-2 s/d ke-4 @ Rp 1.500.000).",
        choice4Label = "Apa saja jalur beasiswa & kontak PMB UKDC?",
        choice4Answer = "UKDC menyediakan beragam Jalur Beasiswa:\n" +
                "1. Prestasi Akademik (Potongan Uang Pengembangan & SPP Sem. 1)\n" +
                "2. Non-Akademik (Sertifikat kejuaraan, bebas SPP Sem. 1 100%)\n" +
                "3. Anak Guru (Potongan Uang Pengembangan 50% & SPP Sem. 1 25%)\n" +
                "4. Catholic Youth (Potongan 50%)\n" +
                "5. Beasiswa Atlet (Rekomendasi organisasi olahraga, potongan 50%)\n" +
                "6. Keluarga & Alumni UKDC (Potongan 50%)\n\n" +
                "📍 Kampus UKDC: Jl. Dr. Ir. H. Soekarno No. 201 Surabaya 60117\n" +
                "📞 Telp: (031) 5946482 / Konsultan Pendidikan: +62 813-5856-5544.",
        missionTitle = "",
        missionSubtitle = "",
        objectiveLearnText = ""
    )

    private val dosenMapByRoom = mapOf(
        "VL 4C" to NpcInfo(
            name = "Bu Fency",
            roleTitle = "Dosen Informatika",
            roomCode = "VL 4C",
            roomName = "VL 4C - Ruang Kelas Sedang",
            drawableRes = R.drawable.dosen_bu_fency,
            hasMission = true,
            topicLevel = 2,
            materiTopicIndex = 0,
            topicKeyword = "Variabel",
            introGreeting = "Halo! Selamat Datang di Ruang Kelas VL 4C. Saya Bu Fency, dosen Prodi Informatika UKDC. Di sini kamu akan belajar mengenai dasar-dasar pemrograman mengenai Variabel dengan cara yang menyenangkan.",
            choice1Label = "Apa itu pemrograman?",
            choice1Answer = "Pemrograman adalah proses menyusun urutan instruksi logis dalam bahasa yang dipahami komputer agar komputer dapat menyelesaikan masalah, mengolah data, dan menjalankan aplikasi secara otomatis.",
            choice2Label = "Apa saja yang dipelajari di sini?",
            choice2Answer = "Di Level 2 ini kita akan mempelajari konsep Variabel — ibarat kotak berlabel di memori komputer untuk menyimpan data seperti nama, umur, dan skor agar nilainya bisa dipakai dan diubah selama program berjalan!",
            choice3Label = "Ibu Fency di UKDC mengajar mata kuliah apa?",
            choice3Answer = "Di Program Studi Informatika UKDC, saya mengajar mata kuliah Metodologi Penelitian, Teori Graf, Probabilistik dan Statistika, Matematika Diskrit, Pembelajaran Mendalam (Deep Learning), dan Visi Komputer.",
            choice4Label = "Saya siap untuk misi selanjutnya!  >",
            choice4Answer = "",
            missionTitle = "Mengenal Variabel",
            missionSubtitle = "Bantu Dosen Informatika menyelesaikan tugas untuk memahami konsep variabel.",
            objectiveLearnText = "Pelajari materi variabel"
        ),
        "VL 4H" to NpcInfo(
            name = "Pak Stephanus",
            roleTitle = "Dosen Informatika",
            roomCode = "VL 4H",
            roomName = "VL 4H - Ruang Kelas Sedang",
            drawableRes = R.drawable.dosen_pak_stephanus,
            hasMission = true,
            topicLevel = 3,
            materiTopicIndex = 1,
            topicKeyword = "Tipe Data",
            introGreeting = "Halo! Selamat Datang di Ruang Kelas VL 4H. Saya Pak Stephanus, dosen Prodi Informatika UKDC. Di sini kamu akan belajar mengenai dasar-dasar pemrograman mengenai Tipe Data dengan cara yang menyenangkan.",
            choice1Label = "Apa itu pemrograman?",
            choice1Answer = "Pemrograman adalah cara kita memberi instruksi terstruktur kepada komputer untuk mengolah berbagai bentuk informasi menjadi solusi nyata.",
            choice2Label = "Apa saja yang dipelajari di sini?",
            choice2Answer = "Di Level 3 ini kita mempelajari Tipe Data Dasar: Integer (int) untuk bilangan bulat, Float/Double untuk desimal, String untuk teks, dan Boolean untuk kondisi benar/salah.",
            choice3Label = "Pak Stephanus di UKDC mengajar mata kuliah apa?",
            choice3Answer = "Di Program Studi Informatika UKDC, saya mengajar mata kuliah Sistem Tertanam, Jaringan Komputer, Internet Of Things, Sistem Operasi, Organisasi Komputer.",
            choice4Label = "Saya siap untuk misi selanjutnya!  >",
            choice4Answer = "",
            missionTitle = "Dunia Tipe Data",
            missionSubtitle = "Bantu Dosen Informatika menyelesaikan tugas untuk memahami tipe data dasar.",
            objectiveLearnText = "Pelajari materi tipe data"
        ),
        "VL 4I" to NpcInfo(
            name = "Pak Andre",
            roleTitle = "Dosen Informatika",
            roomCode = "VL 4I",
            roomName = "VL 4I - Ruang Kelas Sedang",
            drawableRes = R.drawable.dosen_pak_andre,
            hasMission = true,
            topicLevel = 4,
            materiTopicIndex = 2,
            topicKeyword = "Operator",
            introGreeting = "Halo! Selamat Datang di Ruang Kelas VL 4I. Saya Pak Andre, dosen Prodi Informatika UKDC. Di sini kamu akan belajar mengenai dasar-dasar pemrograman mengenai Operator dengan cara yang menyenangkan.",
            choice1Label = "Apa itu pemrograman?",
            choice1Answer = "Pemrograman adalah seni merancang logika dan algoritma sehingga komputer mampu menghitung, membandingkan, dan mengambil keputusan secara tepat.",
            choice2Label = "Apa saja yang dipelajari di sini?",
            choice2Answer = "Di Level 4 ini kita mempelajari Operator Pemrograman: Operator Aritmetika (+, -, *, /), Operator Perbandingan (==, >, <), dan Operator Logika (&&, ||, !).",
            choice3Label = "Pak Andre di UKDC mengajar mata kuliah apa?",
            choice3Answer = "Di Program Studi Informatika UKDC, saya mengajar Pemrograman Berorientasi Objek, Keamanan Data dan Informasi, Pemrograman Web.",
            choice4Label = "Saya siap untuk misi selanjutnya!  >",
            choice4Answer = "",
            missionTitle = "Tantangan Operator",
            missionSubtitle = "Bantu Dosen Informatika menyelesaikan tugas untuk menguasai operator logika dan aritmetika.",
            objectiveLearnText = "Pelajari materi operator"
        ),
        "VL 4J" to NpcInfo(
            name = "Bu Yulia",
            roleTitle = "Dosen Informatika",
            roomCode = "VL 4J",
            roomName = "VL 4J - Ruang Laboratorium Komputer",
            drawableRes = R.drawable.dosen_bu_yulia,
            hasMission = true,
            topicLevel = 5,
            materiTopicIndex = 3,
            topicKeyword = "Percabangan",
            introGreeting = "Halo! Selamat Datang di Ruang Laboratorium Komputer VL 4J. Saya Bu Yulia, dosen Prodi Informatika UKDC. Di sini kamu akan belajar mengenai dasar-dasar pemrograman mengenai Percabangan dengan cara yang menyenangkan.",
            choice1Label = "Apa itu pemrograman?",
            choice1Answer = "Pemrograman adalah proses membangun alur logika cerdas agar aplikasi bisa merespons kondisi pengguna yang berbeda-beda secara dinamis.",
            choice2Label = "Apa saja yang dipelajari di sini?",
            choice2Answer = "Di Level 5 ini kita mempelajari Struktur Percabangan (If - Else), yaitu cara program memilih jalur eksekusi kode berdasarkan syarat kondisi tertentu.",
            choice3Label = "Ibu Yulia di UKDC mengajar mata kuliah apa?",
            choice3Answer = "Di Program Studi Informatika UKDC, saya mengajar Interaksi Manusia & Komputer, Kecerdasan Buatan.",
            choice4Label = "Saya siap untuk misi selanjutnya!  >",
            choice4Answer = "",
            missionTitle = "Gerbang Percabangan",
            missionSubtitle = "Bantu Dosen Informatika menyelesaikan tugas untuk memahami struktur percabangan If - Else.",
            objectiveLearnText = "Pelajari materi percabangan"
        ),
        "VL 4K" to NpcInfo(
            name = "Pak Ryan",
            roleTitle = "Dosen Informatika",
            roomCode = "VL 4K",
            roomName = "VL 4K - Ruang Lab. Komputer",
            drawableRes = R.drawable.dosen_pak_ryan,
            hasMission = true,
            topicLevel = 6,
            materiTopicIndex = 4,
            topicKeyword = "Perulangan",
            introGreeting = "Halo! Selamat Datang di Ruang Lab. Komputer VL 4K. Saya Pak Ryan, dosen Prodi Informatika UKDC. Di sini kamu akan belajar mengenai dasar-dasar pemrograman mengenai Perulangan dengan cara yang menyenangkan.",
            choice1Label = "Apa itu pemrograman?",
            choice1Answer = "Pemrograman adalah metode mengotomatisasi pekerjaan berulang agar komputer mengeksekusi ribuan langkah hanya dengan beberapa baris kode efisien.",
            choice2Label = "Apa saja yang dipelajari di sini?",
            choice2Answer = "Di Level 6 ini kita mempelajari Struktur Perulangan (For dan While) untuk menjalankan blok kode secara berulang selama syarat kondisi masih terpenuhi.",
            choice3Label = "Pak Ryan di UKDC mengajar mata kuliah apa?",
            choice3Answer = "Di Program Studi Informatika UKDC, saya mengajar Forensik Digital, Manajemen Proyek Teknologi Informasi, Pemrograman Mobile, Penambangan Data (Data Mining).",
            choice4Label = "Saya siap untuk misi selanjutnya!  >",
            choice4Answer = "",
            missionTitle = "Perulangan Tanpa Akhir",
            missionSubtitle = "Bantu Dosen Informatika menyelesaikan tugas untuk menguasai perulangan For dan While.",
            objectiveLearnText = "Pelajari materi perulangan"
        )
    )

    private val floor4Rooms = listOf(
        RoomSign("VL 4K - VL 4J", "R. Lab. Komputer (Pak Ryan & Bu Yulia)", 0.04f, 0.14f),
        RoomSign("VL 4I - VL 4H", "R. Kelas Sedang (Pak Andre & Pak Stephanus)", 0.23f, 0.25f),
        RoomSign("VL 4G", "R. PUSTIK", 0.32f, 0.31f),
        RoomSign("VL 4F", "R. Lab. Hardware Komputer", 0.61f, 0.31f),
        RoomSign("VL 4E - VL 4D", "R. Biro Keuangan & Akademik", 0.72f, 0.24f),
        RoomSign("VL 4C - VL 4A", "R. Kelas (Bu Fency), Kemahasiswaan & Inkubator", 0.82f, 0.14f)
    )

    private val handler = Handler(Looper.getMainLooper())
    private val gameLoop = object : Runnable {
        override fun run() {
            val isOverlayOpen = (dialogNpcContainer.visibility == View.VISIBLE || missionDetailOverlay.visibility == View.VISIBLE)
            if (!isOverlayOpen && (moveX != 0f || moveY != 0f)) {
                isWalking = true

                if (currentLevel == 1) {
                    if (!taskMoved) {
                        taskMoved = true
                    }
                    // Tandai pemain benar-benar bergerak/berjalan di Lantai 9
                    if (currentFloor == 9 && !walkedOnFloor9) {
                        walkedOnFloor9 = true
                    }
                    checkLevel1MissionProgress()
                }

                val rawNewX = imgPlayer.translationX + (moveX * baseSpeed * speedMultiplier)
                val rawNewY = imgPlayer.translationY + (moveY * baseSpeed * speedMultiplier)

                val clampedPos = clampPlayerToGroundAndCanvas(rawNewX, rawNewY)
                val newX = clampedPos.first
                val newY = clampedPos.second

                // 1. Logika Arah Rotasi & Set Animasi Berjalan Frame-by-Frame
                if (abs(moveX) > abs(moveY)) {
                    setPlayerAnimation(SIDE_WALK_ANIM)
                    // Semua frame jalan menghadap KANAN: ke kanan = normal, ke kiri = dicerminkan
                    if (moveX > 0.1f) {
                        imgPlayer.rotationY = 0f
                    } else if (moveX < -0.1f) {
                        imgPlayer.rotationY = 180f
                    }
                } else {
                    imgPlayer.rotationY = 0f
                    if (moveY < -0.1f) {
                        setPlayerAnimation(R.drawable.player_walk_back)
                    } else if (moveY > 0.1f) {
                        setPlayerAnimation(R.drawable.player_walk_front)
                    }
                }

                val canvasW = mapLayout.width.toFloat()
                val playerCenterXRatio = if (canvasW > 0f) {
                    (imgPlayer.left + newX + imgPlayer.width / 2f) / canvasW
                } else {
                    0.5f
                }

                val isAtRightStairs = (playerCenterXRatio > 0.56f)
                val isAtLeftStairs = (playerCenterXRatio < 0.34f)
                val isAtTopWalkBoundary = (moveY < -0.1f && rawNewY <= newY + 2f)
                val isAtBottomWalkBoundary = (moveY > 0.1f && rawNewY >= newY - 2f)
                val isAtLeftWalkBoundary = (moveX < -0.1f && rawNewX <= newX + 2f)
                val isAtRightWalkBoundary = (moveX > 0.1f && rawNewX >= newX - 2f)

                val canTransitionNow = SystemClock.elapsedRealtime() >= areaTransitionCooldownUntil

                if (canTransitionNow) {
                    // =========================================================================
                    // ALUR PERPINDAHAN AREA SESUAI ARAH JOYSTICK
                    // =========================================================================
                    when (currentArea) {
                        // 33: Lobby Gedung UKDC (Lt. 1)
                        33 -> {
                            if (isAtBottomWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 1,
                                    targetFloor = 1,
                                    toastMessage = "Memasuki Lorong Tangga (Lt. 1)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 1: Lorong Tangga (Lt. 1)
                        1 -> {
                            if (isAtTopWalkBoundary && playerCenterXRatio in 0.25f..0.72f) {
                                switchAreaWithCooldown(
                                    targetArea = 2,
                                    targetFloor = 2,
                                    toastMessage = "Berhasil Naik ke Lobby Tangga & Ruangan (Lt. 2)!"
                                )
                                handler.postDelayed(this, 16)
                                return
                            } else if (isAtRightWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 33,
                                    targetFloor = 1,
                                    toastMessage = "Kembali ke Lobby Gedung UKDC (Lt. 1)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            } else if (isAtLeftWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 34,
                                    targetFloor = 1,
                                    toastMessage = "Memasuki Lorong Bunda Maria (Menuju Kantin)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 34: Lorong Bunda Maria (Menuju Kantin)
                        34 -> {
                            if (isAtLeftWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 35,
                                    targetFloor = 1,
                                    toastMessage = "Memasuki Kantin UKDC (Lt. 1)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            } else if (isAtBottomWalkBoundary || isAtRightWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 1,
                                    targetFloor = 1,
                                    toastMessage = "Kembali ke Lorong Tangga (Lt. 1)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 35: Kantin UKDC (Lt. 1)
                        35 -> {
                            if (isAtBottomWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 34,
                                    targetFloor = 1,
                                    toastMessage = "Kembali ke Lorong Bunda Maria (Menuju Kantin)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            } else if (isAtTopWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 36,
                                    targetFloor = 1,
                                    toastMessage = "Tiba di Parkir Motor & Gedung Asrama UKDC"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 36: Parkir Motor & Gedung Asrama UKDC
                        36 -> {
                            if (isAtLeftWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 35,
                                    targetFloor = 1,
                                    toastMessage = "Kembali ke Kantin UKDC (Lt. 1)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 16: Lobby Lift Lt. 6 (Ruang Kelas)
                        // - Joystick ke arah bawah -> masuk ke Vidya Loka Lantai 6
                        16 -> {
                            if (isAtBottomWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 37,
                                    targetFloor = 6,
                                    toastMessage = "Memasuki Vidya Loka Lantai 6"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }

                        // 37: Vidya Loka Lantai 6
                        // - Joystick ke arah bawah -> kembali ke Lobby Lift Lt. 6 (Ruang Kelas)
                        37 -> {
                            if (isAtBottomWalkBoundary) {
                                switchAreaWithCooldown(
                                    targetArea = 16,
                                    targetFloor = 6,
                                    toastMessage = "Kembali ke Lobby Lift Lt. 6 (Ruang Kelas)"
                                )
                                handler.postDelayed(this, 16)
                                return
                            }
                        }
                    }

                    // 2. Walk Trigger Khusus Lobby Tangga Lt. 8:
                    if (currentArea == 29 && isAtTopWalkBoundary) {
                        if (isAtLeftStairs) {
                            switchAreaWithCooldown(17, 7, "Turun Tangga ke Lobby Tangga (Lt. 7)")
                            handler.postDelayed(this, 16)
                            return
                        } else if (isAtRightStairs) {
                            switchAreaWithCooldown(31, 9, "Berhasil Naik ke Lobby Tangga (Lt. 9)!")
                            handler.postDelayed(this, 16)
                            return
                        }
                    }

                    // 3. Walk Trigger Khusus Lobby Tangga Lt. 9:
                    if (currentArea == 31 && isAtTopWalkBoundary && playerCenterXRatio in 0.45f..0.75f) {
                        switchAreaWithCooldown(29, 8, "Turun Tangga ke Lobby Tangga (Lt. 8)")
                        handler.postDelayed(this, 16)
                        return
                    }

                    // 4. Deteksi Trigger Otomatis Naik Tangga Lt. 2 -> Lt. 8
                    if (isAtRightStairs && isAtTopWalkBoundary) {
                        when (currentArea) {
                            2 -> {
                                switchAreaWithCooldown(8, 3, "Berhasil Naik ke Lobby Tangga Lt. 3!")
                                handler.postDelayed(this, 16)
                                return
                            }
                            8 -> {
                                switchAreaWithCooldown(11, 4, "Berhasil Naik ke Lobby Tangga Lt. 4!")
                                handler.postDelayed(this, 16)
                                return
                            }
                            11 -> {
                                switchAreaWithCooldown(13, 5, "Berhasil Naik ke Lobby Tangga Lt. 5!")
                                handler.postDelayed(this, 16)
                                return
                            }
                            13 -> {
                                switchAreaWithCooldown(15, 6, "Berhasil Naik ke Lobby Tangga Lt. 6!")
                                handler.postDelayed(this, 16)
                                return
                            }
                            15 -> {
                                switchAreaWithCooldown(17, 7, "Berhasil Naik ke Lobby Tangga Lt. 7!")
                                handler.postDelayed(this, 16)
                                return
                            }
                            17 -> {
                                switchAreaWithCooldown(29, 8, "Berhasil Naik ke Lobby Tangga (Lt. 8)!")
                                handler.postDelayed(this, 16)
                                return
                            }
                        }
                    }

                    // 5. Deteksi Otomatis Masuk Ruangan di Lobby Lt. 2
                    if (currentArea == 2 && isAtTopWalkBoundary) {
                        if (playerCenterXRatio < 0.28f) {
                            enterRoom(5, "Ruang Sakristi")
                            handler.postDelayed(this, 16)
                            return
                        } else if (playerCenterXRatio in 0.30f..0.46f) {
                            enterRoom(6, "Kapel St. Agnes")
                            handler.postDelayed(this, 16)
                            return
                        } else if (playerCenterXRatio > 0.72f) {
                            enterRoom(7, "Vidya Loka Lantai 2")
                            handler.postDelayed(this, 16)
                            return
                        }
                    }

                    // 6. Deteksi Otomatis Masuk Vidya Loka Lantai 3 di Lobby Lift Lt. 3
                    if (currentArea == 9 && isAtTopWalkBoundary) {
                        enterRoom(10, "Vidya Loka Lantai 3")
                        handler.postDelayed(this, 16)
                        return
                    }

                    // 7. Deteksi Otomatis Masuk Vidya Loka Lantai 7 saat maju sampai batas di Lobby Lift Lt. 7
                    if (currentArea == 18 && isAtTopWalkBoundary) {
                        enterRoom(28, "Vidya Loka Lantai 7")
                        handler.postDelayed(this, 16)
                        return
                    }
                }

                imgPlayer.translationX = newX
                imgPlayer.translationY = newY
            } else {
                if (isWalking) {
                    stopPlayerAnimation()
                    isWalking = false
                }
            }
            handler.postDelayed(this, 16)
        }
    }

    private fun switchAreaWithCooldown(targetArea: Int, targetFloor: Int, toastMessage: String) {
        areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
        currentArea = targetArea
        currentFloor = targetFloor
        updateAreaBackground(playDoorSfx = true)
        Toast.makeText(this, toastMessage, Toast.LENGTH_SHORT).show()
    }

    private fun clampPlayerToGroundAndCanvas(targetTransX: Float, targetTransY: Float): Pair<Float, Float> {
        val canvasW = mapLayout.width.toFloat()
        val canvasH = mapLayout.height.toFloat()
        if (canvasW <= 0f || canvasH <= 0f) return Pair(targetTransX, targetTransY)

        val marginSide = 12f
        val marginBottom = 10f

        val minTransX = -imgPlayer.left.toFloat() + marginSide
        val maxTransX = (canvasW - imgPlayer.right.toFloat()) - marginSide

        val topWalkLimitY = when (currentArea) {
            0 -> canvasH * 0.60f
            19, 20, 21, 22, 23, 24, 25, 26, 27 -> canvasH * 0.56f
            28, 37, 38, 39 -> canvasH * 0.56f // Vidya Loka Lt. 7 & Lt. 6, ruangan Lt. 5 & Lt. 6
            else -> canvasH * 0.54f
        }
        val minTransY = topWalkLimitY - imgPlayer.bottom.toFloat()
        val maxTransY = (canvasH - imgPlayer.bottom.toFloat()) - marginBottom

        val safeX = targetTransX.coerceIn(minOf(minTransX, maxTransX), maxOf(minTransX, maxTransX))
        val safeY = targetTransY.coerceIn(minOf(minTransY, maxTransY), maxOf(minTransY, maxTransY))

        return Pair(safeX, safeY)
    }

    // Animasi jalan ke samping: tiga gambar walk_right_0/1/2 SEMUANYA menghadap KANAN.
    // Ke kanan dipakai apa adanya, ke kiri dicerminkan lewat rotationY = 180 di gameLoop.
    private val SIDE_WALK_ANIM = -1001

    private fun buildSideWalkAnimation(): AnimationDrawable {
        val anim = AnimationDrawable()
        anim.isOneShot = false
        for (resId in intArrayOf(R.drawable.walk_right_0, R.drawable.walk_right_1, R.drawable.walk_right_2)) {
            androidx.core.content.ContextCompat.getDrawable(this, resId)?.let { anim.addFrame(it, 150) }
        }
        return anim
    }

    private fun setPlayerAnimation(animResId: Int) {
        if (currentAnimResId != animResId) {
            currentAnimResId = animResId
            if (animResId == SIDE_WALK_ANIM) {
                val anim = buildSideWalkAnimation()
                imgPlayer.setImageDrawable(anim)
                activeAnimation = anim
            } else {
                imgPlayer.setImageResource(animResId)
                activeAnimation = imgPlayer.drawable as? AnimationDrawable
            }
            activeAnimation?.start()
        } else {
            if (activeAnimation?.isRunning != true) {
                activeAnimation?.start()
            }
        }
    }

    private fun stopPlayerAnimation() {
        activeAnimation?.stop()
        when (currentAnimResId) {
            R.drawable.player_walk_front -> imgPlayer.setImageResource(R.drawable.player_front)
            R.drawable.player_walk_back -> imgPlayer.setImageResource(R.drawable.player_back)
            SIDE_WALK_ANIM -> imgPlayer.setImageResource(R.drawable.walk_right_0)
            else -> imgPlayer.setImageResource(R.drawable.player_back)
        }
        currentAnimResId = 0
    }

    private fun enterRoom(areaId: Int, roomName: String) {
        areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
        currentArea = areaId
        updateAreaBackground(playDoorSfx = true)
        Toast.makeText(this, "Memasuki $roomName", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        hideSystemUI()
        SoundManager.init(this)

        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        baseSpeed = prefs.getFloat("PLAYER_BASE_SPEED", 6f)

        mapLayout = findViewById(R.id.mapLayout)
        roomLabelsContainer = findViewById(R.id.roomLabelsContainer)
        imgPlayer = findViewById(R.id.imgPlayer)
        btnBackMap = findViewById(R.id.btnBackMap)
        tvLocationTitle = findViewById(R.id.tvLocationTitle)
        tvMissionStatus = findViewById(R.id.tvMissionStatus)
        cardLevel1Mission = findViewById(R.id.cardLevel1Mission)
        imgHudFace = findViewById(R.id.imgHudFace)
        tvStarCounter = findViewById(R.id.tvStarCounter)
        heartViews = listOf(
            findViewById(R.id.tvHeart1),
            findViewById(R.id.tvHeart2),
            findViewById(R.id.tvHeart3),
            findViewById(R.id.tvHeart4)
        )
        AvatarHelper.applyFace(this, imgHudFace)
        AvatarHelper.applyFace(this, findViewById(R.id.imgLevel1Face))
        AvatarHelper.applyFace(this, findViewById(R.id.imgMissionAvatar))
        updateHearts()
        updateStarCounter()
        cardMainMission = findViewById(R.id.cardMainMission)
        imgMissionAvatar = findViewById(R.id.imgMissionAvatar)
        tvMainMissionTitle = findViewById(R.id.tvMainMissionTitle)
        tvMainMissionDesc = findViewById(R.id.tvMainMissionDesc)
        npcContainer = findViewById(R.id.npcContainer)
        tvNpcNameTag = findViewById(R.id.tvNpcNameTag)
        imgNpcDosen = findViewById(R.id.imgNpcDosen)
        btnTalkDosen = findViewById(R.id.btnTalkDosen)
        joystickView = findViewById(R.id.joystickView)
        actionButtonsContainer = findViewById(R.id.actionButtonsContainer)
        btnEnter = findViewById(R.id.btnEnter)

        btnBackMap.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }

        // Bind Dialog NPC Interaktif
        dialogNpcContainer = findViewById(R.id.dialogNpcContainer)
        dialogChoicesContainer = findViewById(R.id.dialogChoicesContainer)
        btnChoice1 = findViewById(R.id.btnChoice1)
        btnChoice2 = findViewById(R.id.btnChoice2)
        btnChoice3 = findViewById(R.id.btnChoice3)
        btnChoice4 = findViewById(R.id.btnChoice4)
        imgDialogSpeaker = findViewById(R.id.imgDialogSpeaker)
        tvDialogSpeakerName = findViewById(R.id.tvDialogSpeakerName)
        scrollDialogText = findViewById(R.id.scrollDialogText)
        tvDialogSpeechText = findViewById(R.id.tvDialogSpeechText)
        btnCloseNpcDialog = findViewById(R.id.btnCloseNpcDialog)
        btnDialogNextStep = findViewById(R.id.btnDialogNextStep)

        // Bind Overlay Detail Misi
        missionDetailOverlay = findViewById(R.id.missionDetailOverlay)
        scrollMissionDetail = findViewById(R.id.scrollMissionDetail)
        findViewById<View>(R.id.cardMissionDetail).capWidthToScreen()
        btnBackMissionDetail = findViewById(R.id.btnBackMissionDetail)
        tvDetailMissionTitle = findViewById(R.id.tvDetailMissionTitle)
        tvDetailMissionSub = findViewById(R.id.tvDetailMissionSub)
        tvCheckTask1 = findViewById(R.id.tvCheckTask1)
        tvCheckTask2 = findViewById(R.id.tvCheckTask2)
        tvCheckTask3 = findViewById(R.id.tvCheckTask3)
        tvCheckTask4 = findViewById(R.id.tvCheckTask4)
        tvObjective1 = findViewById(R.id.tvObjective1)
        tvObjective2 = findViewById(R.id.tvObjective2)
        tvObjective3 = findViewById(R.id.tvObjective3)
        tvObjective4 = findViewById(R.id.tvObjective4)
        btnStartSubMission = findViewById(R.id.btnStartSubMission)

        val btnRun = findViewById<Button>(R.id.btnRun)
        val btnJump = findViewById<Button>(R.id.btnJump)

        currentLevel = intent.getIntExtra("SELECTED_LEVEL", 1)
        setupLevelStart(currentLevel)

        joystickView.onMoveListener = { xPercent, yPercent ->
            moveX = xPercent
            moveY = yPercent
        }

        btnRun.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    speedMultiplier = 2.0f
                    if (currentLevel == 1 && !taskActionUsed) {
                        taskActionUsed = true
                        checkLevel1MissionProgress()
                    }
                }
                MotionEvent.ACTION_UP -> speedMultiplier = 1.0f
            }
            true
        }

        btnJump.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.JUMP)

            if (currentLevel == 1 && !taskActionUsed) {
                taskActionUsed = true
                checkLevel1MissionProgress()
            }

            imgPlayer.animate()
                .translationYBy(-60f)
                .setDuration(200)
                .withEndAction {
                    imgPlayer.animate().translationYBy(60f).setDuration(200).start()
                }.start()
        }

        btnEnter.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            handleInteractionButton()
        }

        btnTalkDosen.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            getActiveNpcInCurrentRoom()?.let { npc ->
                startInteractiveNpcDialog(npc)
            }
        }

        npcContainer.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            getActiveNpcInCurrentRoom()?.let { npc ->
                startInteractiveNpcDialog(npc)
            }
        }

        setupInteractiveDialogListeners()
        handler.post(gameLoop)
    }

    override fun onResume() {
        super.onResume()
        SoundManager.startBgm(this)
        isScreenActive = true
        updateStarCounter()
        awayInMission = false
        LifeManager.resumeClock()
        tickLife()
        lifeHandler.removeCallbacks(lifeRunnable)
        lifeHandler.postDelayed(lifeRunnable, LIFE_TICK_MS)
    }

    override fun onPause() {
        super.onPause()
        SoundManager.pauseBgm()
        isScreenActive = false
        if (!awayInMission) LifeManager.pauseClock()   // ke Materi/Tantangan: jam nyawa tetap jalan
        lifeHandler.removeCallbacks(lifeRunnable)
    }

    // =========================================================================
    // SISTEM NYAWA, BINTANG & GAME OVER (TAMBAHAN)
    // =========================================================================

    private fun tickLife() {
        if (!isScreenActive) return
        syncLife()
    }

    // Nyawa terus berkurang walau dialog NPC, detail misi, Materi, atau Tantangan sedang dibuka.
    // Berhenti hanya saat Game Over, level selesai, atau seluruh misi sudah tuntas.
    private fun syncLife() {
        if (levelFinished || gameOverShown ||
            (currentLevel == 1 && level1MissionShown) ||
            (currentLevel != 1 && missionProgressStage >= 3)) {
            // Hitung waktu terakhir & perbarui tampilan hati sebelum jam nyawa dihentikan,
            // supaya hati di layar game sama dengan yang terakhir terlihat di Materi/Tantangan.
            if (LifeManager.running) {
                LifeManager.tick()
                updateHearts()
            }
            LifeManager.running = false
            return
        }
        LifeManager.tick()
        if (LifeManager.exhausted) {
            lives = 0
            updateHearts()
            showGameOverDialog()
            return
        }
        val newLives = LifeManager.livesLeft
        if (newLives < lives) SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
        lives = newLives
        updateHearts()
    }

    // Nyawa berkurang pelan-pelan: tiap hati berubah merah -> putih sesuai sisa waktunya.
    private fun updateHearts() {
        val eval = android.animation.ArgbEvaluator()
        heartViews.forEachIndexed { i, tv ->
            tv.setColorFilter(eval.evaluate(LifeManager.heartFraction(i), Color.WHITE, Color.parseColor("#EF4444")) as Int)
        }
    }

    private fun updateStarCounter() {
        val points = getSharedPreferences("GamePrefs", MODE_PRIVATE).getInt("TOTAL_POINTS", 0)
        tvStarCounter.text = "⭐ $points"
    }

    private fun showGameOverDialog() {
        gameOverShown = true
        // Game Over di level 2-6: percobaan berikutnya memakai set soal Tantangan yang berbeda
        if (currentLevel >= 2) {
            val gp = getSharedPreferences("GamePrefs", MODE_PRIVATE)
            gp.edit().putInt("LEVEL_${currentLevel}_ATTEMPT", gp.getInt("LEVEL_${currentLevel}_ATTEMPT", 0) + 1).apply()
        }
        LifeManager.running = false
        typewriterHandler.removeCallbacks(typewriterRunnable)
        isTyping = false
        dialogNpcContainer.visibility = View.GONE
        dialogChoicesContainer.visibility = View.GONE
        missionDetailOverlay.visibility = View.GONE
        moveX = 0f
        moveY = 0f
        stopPlayerAnimation()
        SoundManager.playSfx(this, SoundManager.SfxType.DOOR)

        val points = getSharedPreferences("GamePrefs", MODE_PRIVATE).getInt("TOTAL_POINTS", 0)
        val view = layoutInflater.inflate(R.layout.dialog_game_over, null)
        view.findViewById<TextView>(R.id.tvGameOverScore).text = "$points Poin"

        val dialog = AlertDialog.Builder(this)
            .setView(scrollable(view))
            .setCancelable(false)
            .create()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        // Coba Lagi -> mulai ulang level dari Halaman Utama Game dengan nyawa penuh
        view.findViewById<Button>(R.id.btnGameOverRetry).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
            recreate()
        }

        // Kembali ke Menu -> Main Menu
        view.findViewById<Button>(R.id.btnGameOverMenu).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
            val intent = Intent(this, MainMenuActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            startActivity(intent)
            finish()
        }

        dialog.showImmersive(this)
        dialog.fitToScreen(this)
    }

    private fun setupLevelStart(level: Int) {
        currentLevel = level
        currentArea = 0
        currentFloor = 1
        missionProgressStage = 0

        if (level == 1) {
            taskMoved = false
            taskActionUsed = false
            visitedFloors.clear()
            walkedOnFloor9 = false
            level1MissionShown = false

            LifeManager.start(85_000L)
            cardMainMission.visibility = View.GONE
            cardLevel1Mission.visibility = View.VISIBLE
            updateAreaBackground(playDoorSfx = false)
            checkLevel1MissionProgress()
        } else {
            LifeManager.start(20_000L)
            cardLevel1Mission.visibility = View.GONE
            cardMainMission.visibility = View.VISIBLE
            tvMainMissionTitle.text = "Misi Utama"

            val (_, missionText) = when (level) {
                2 -> Pair(
                    R.drawable.dosen_bu_fency,
                    "Bicara dengan Dosen Informatika (Bu Fency) di ruang kelas VL 4C Lantai 4."
                )
                3 -> Pair(
                    R.drawable.dosen_pak_stephanus,
                    "Bicara dengan Dosen Informatika (Pak Stephanus) di ruang kelas VL 4H Lantai 4."
                )
                4 -> Pair(
                    R.drawable.dosen_pak_andre,
                    "Bicara dengan Dosen Informatika (Pak Andre) di ruang kelas VL 4I Lantai 4."
                )
                5 -> Pair(
                    R.drawable.dosen_bu_yulia,
                    "Bicara dengan Dosen Informatika (Bu Yulia) di ruang Lab. Komputer VL 4J Lantai 4."
                )
                6 -> Pair(
                    R.drawable.dosen_pak_ryan,
                    "Bicara dengan Dosen Informatika (Pak Ryan) di ruang Lab. Komputer VL 4K Lantai 4."
                )
                else -> Pair(
                    R.drawable.player_front,
                    "Bicara dengan Dosen Informatika di Ruang Kelas / Lab Lantai 4."
                )
            }

            tvMainMissionDesc.text = missionText
            updateAreaBackground(playDoorSfx = false)
        }
    }

    private fun getActiveNpcInCurrentRoom(): NpcInfo? {
        return when (currentArea) {
            33 -> staffPmbClara
            19 -> dosenMapByRoom["VL 4K"]
            20 -> dosenMapByRoom["VL 4J"]
            21 -> {
                when {
                    activeKelasLt4Name.startsWith("VL 4C") -> dosenMapByRoom["VL 4C"]
                    activeKelasLt4Name.startsWith("VL 4H") -> dosenMapByRoom["VL 4H"]
                    activeKelasLt4Name.startsWith("VL 4I") -> dosenMapByRoom["VL 4I"]
                    else -> null
                }
            }
            else -> null
        }
    }

    private fun updateNpcInRoom() {
        val activeNpc = getActiveNpcInCurrentRoom()
        if (activeNpc != null) {
            npcContainer.visibility = View.VISIBLE
            btnTalkDosen.visibility = View.VISIBLE
            tvNpcNameTag.text = activeNpc.name
            imgNpcDosen.setImageResource(activeNpc.drawableRes)
            btnTalkDosen.text = "💬 BICARA (${activeNpc.name.uppercase()})"

            // Posisikan karakter Staff PMB Clara di depan Ruang PMB pada Lobby Gedung UKDC (Lt. 1)
            if (currentArea == 33) {
                npcContainer.translationX = -150f
                npcContainer.translationY = -20f
            } else {
                npcContainer.translationX = 0f
                npcContainer.translationY = 0f
            }
        } else {
            npcContainer.visibility = View.GONE
            btnTalkDosen.visibility = View.GONE
            npcContainer.translationX = 0f
            npcContainer.translationY = 0f
        }
    }

    // =========================================================================
    // SISTEM DIALOG NPC INTERAKTIF & ALUR DETAIL MISI -> MATERI -> TANTANGAN
    // =========================================================================

    private fun setupInteractiveDialogListeners() {
        findViewById<LinearLayout>(R.id.dialogBoxBottom).setOnClickListener {
            advanceDialogOrFinishTyping()
        }

        btnDialogNextStep.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            advanceDialogOrFinishTyping()
        }

        btnCloseNpcDialog.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            closeInteractiveDialog()
        }

        btnChoice1.setOnClickListener {
            val npc = activeDialogNpc ?: return@setOnClickListener
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            playConversationSequence(
                npc = npc,
                lines = listOf(
                    DialogLine("Mahasiswa", R.drawable.player_face, npc.choice1Label),
                    DialogLine("${npc.name} — ${npc.roleTitle}", npc.drawableRes, npc.choice1Answer)
                ),
                showChoicesAtEnd = true
            )
        }

        btnChoice2.setOnClickListener {
            val npc = activeDialogNpc ?: return@setOnClickListener
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            playConversationSequence(
                npc = npc,
                lines = listOf(
                    DialogLine("Mahasiswa", R.drawable.player_face, npc.choice2Label),
                    DialogLine("${npc.name} — ${npc.roleTitle}", npc.drawableRes, npc.choice2Answer)
                ),
                showChoicesAtEnd = true
            )
        }

        btnChoice3.setOnClickListener {
            val npc = activeDialogNpc ?: return@setOnClickListener
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            playConversationSequence(
                npc = npc,
                lines = listOf(
                    DialogLine("Mahasiswa", R.drawable.player_face, npc.choice3Label),
                    DialogLine("${npc.name} — ${npc.roleTitle}", npc.drawableRes, npc.choice3Answer)
                ),
                showChoicesAtEnd = true
            )
        }

        btnChoice4.setOnClickListener {
            val npc = activeDialogNpc ?: return@setOnClickListener
            if (npc.hasMission) {
                SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                if (missionProgressStage < 1) {
                    missionProgressStage = 1
                }
                closeInteractiveDialog()
                showMissionDetailChecklist(npc)
            } else {
                SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                playConversationSequence(
                    npc = npc,
                    lines = listOf(
                        DialogLine("Mahasiswa", R.drawable.player_face, npc.choice4Label),
                        DialogLine("${npc.name} — ${npc.roleTitle}", npc.drawableRes, npc.choice4Answer)
                    ),
                    showChoicesAtEnd = true
                )
            }
        }

        btnBackMissionDetail.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            missionDetailOverlay.visibility = View.GONE
            setGameplayHudVisible(true)
        }

        btnStartSubMission.setOnClickListener {
            val npc = activeDialogNpc ?: return@setOnClickListener
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)

            when (missionProgressStage) {
                1 -> {
                    val intent = Intent(this, MateriActivity::class.java).apply {
                        putExtra("MISSION_MODE", true)
                        putExtra("INITIAL_TOPIC_INDEX", npc.materiTopicIndex)
                    }
                    awayInMission = true
                    materiMissionLauncher.launch(intent)
                }
                2 -> {
                    val intent = Intent(this, TantanganActivity::class.java).apply {
                        putExtra("SELECTED_LEVEL", currentLevel)
                    }
                    awayInMission = true
                    tantanganMissionLauncher.launch(intent)
                }
                3 -> {
                    missionDetailOverlay.visibility = View.GONE
                    setGameplayHudVisible(false)
                    dialogNpcContainer.visibility = View.VISIBLE
                    showMissionResultAfterDialog = true

                    playConversationSequence(
                        npc = npc,
                        lines = listOf(
                            DialogLine(
                                speakerName = "${npc.name} — ${npc.roleTitle}",
                                speakerAvatarRes = npc.drawableRes,
                                text = "Luar biasa! Kamu telah mempelajari materi dan menyelesaikan seluruh tantangan pemrograman mengenai ${npc.topicKeyword} dengan sangat baik. Ini hadiah untukmu!"
                            )
                        ),
                        showChoicesAtEnd = false
                    )
                }
            }
        }
    }

    private fun startInteractiveNpcDialog(npc: NpcInfo) {
        moveX = 0f
        moveY = 0f
        stopPlayerAnimation()

        activeDialogNpc = npc
        showMissionResultAfterDialog = false

        if (npc.hasMission && currentLevel == npc.topicLevel && missionProgressStage == 3) {
            setGameplayHudVisible(false)
            dialogNpcContainer.visibility = View.VISIBLE
            showMissionResultAfterDialog = true
            playConversationSequence(
                npc = npc,
                lines = listOf(
                    DialogLine(
                        speakerName = "${npc.name} — ${npc.roleTitle}",
                        speakerAvatarRes = npc.drawableRes,
                        text = "Hebat sekali! Kamu sudah menyelesaikan semua tujuan misi ${npc.missionTitle}. Mari kita lihat hasil misimu!"
                    )
                ),
                showChoicesAtEnd = false
            )
            return
        }

        if (npc.hasMission && currentLevel == npc.topicLevel && missionProgressStage == 0) {
            missionProgressStage = 1
        }

        btnChoice1.text = npc.choice1Label
        btnChoice2.text = npc.choice2Label
        btnChoice3.text = npc.choice3Label
        btnChoice4.text = npc.choice4Label

        btnChoice4.visibility = if (!npc.hasMission || currentLevel == npc.topicLevel) {
            View.VISIBLE
        } else {
            View.GONE
        }

        setGameplayHudVisible(false)
        dialogNpcContainer.visibility = View.VISIBLE

        playConversationSequence(
            npc = npc,
            lines = listOf(
                DialogLine(
                    speakerName = "${npc.name} — ${npc.roleTitle}",
                    speakerAvatarRes = npc.drawableRes,
                    text = npc.introGreeting
                )
            ),
            showChoicesAtEnd = true
        )
    }

    private fun playConversationSequence(
        npc: NpcInfo,
        lines: List<DialogLine>,
        showChoicesAtEnd: Boolean
    ) {
        activeDialogNpc = npc
        activeDialogLines = lines
        currentDialogIndex = 0
        showChoicesAfterLines = showChoicesAtEnd
        dialogChoicesContainer.visibility = View.GONE
        showCurrentDialogLine()
    }

    private fun showCurrentDialogLine() {
        if (currentDialogIndex >= activeDialogLines.size) return

        val line = activeDialogLines[currentDialogIndex]
        tvDialogSpeakerName.text = line.speakerName
        imgDialogSpeaker.setImageResource(line.speakerAvatarRes)

        dialogChoicesContainer.visibility = View.GONE
        btnDialogNextStep.visibility = View.VISIBLE
        btnDialogNextStep.text = "Lanjut ▶"

        startTypewriterEffect(line.text)
    }

    private fun startTypewriterEffect(text: String) {
        typewriterHandler.removeCallbacks(typewriterRunnable)
        fullSpeechText = text
        charIndex = 0
        isTyping = true
        tvDialogSpeechText.text = ""
        typewriterHandler.post(typewriterRunnable)
    }

    private fun onSpeechTypingFinished() {
        val isLastLine = (currentDialogIndex == activeDialogLines.size - 1)
        if (isLastLine && showChoicesAfterLines) {
            dialogChoicesContainer.visibility = View.VISIBLE
            btnDialogNextStep.visibility = View.GONE
        } else {
            btnDialogNextStep.visibility = View.VISIBLE
            btnDialogNextStep.text = if (isLastLine) "Selesai" else "Lanjut ▶"
        }
    }

    private fun advanceDialogOrFinishTyping() {
        if (isTyping) {
            typewriterHandler.removeCallbacks(typewriterRunnable)
            isTyping = false
            tvDialogSpeechText.text = fullSpeechText
            scrollDialogText.post { scrollDialogText.fullScroll(View.FOCUS_DOWN) }
            onSpeechTypingFinished()
            return
        }

        if (currentDialogIndex < activeDialogLines.size - 1) {
            currentDialogIndex++
            showCurrentDialogLine()
        } else if (!showChoicesAfterLines) {
            val npc = activeDialogNpc
            val shouldOpenResult = showMissionResultAfterDialog
            showMissionResultAfterDialog = false
            closeInteractiveDialog()

            if (shouldOpenResult && npc != null && npc.hasMission) {
                // Bintang & poin dihitung proporsional, jadi tetap benar walau jumlah soal di database berubah
                val total = lastQuizTotalCount
                val stars = when {
                    lastQuizCorrectCount * 100 >= 80 * total -> 3
                    lastQuizCorrectCount * 100 >= 40 * total -> 2
                    else -> 1
                }
                // Skor penuh = 100 poin (5 soal: 1 benar = 20 poin), minimal 20 poin
                val earnedPoints = maxOf(20, lastQuizCorrectCount * 100 / total)

                showMissionCompleteDialog(
                    levelCompleted = currentLevel,
                    starsEarned = stars,
                    missionTitle = npc.missionTitle,
                    missionDesc = "Kamu menjawab benar $lastQuizCorrectCount dari $lastQuizTotalCount soal tantangan ${npc.topicKeyword}!",
                    pointsReward = earnedPoints,
                    itemReward = "Sertifikat ${npc.topicKeyword}"
                )
            }
        }
    }

    private fun closeInteractiveDialog() {
        typewriterHandler.removeCallbacks(typewriterRunnable)
        isTyping = false
        dialogNpcContainer.visibility = View.GONE
        dialogChoicesContainer.visibility = View.GONE
        setGameplayHudVisible(true)
    }

    private fun showMissionDetailChecklist(npc: NpcInfo) {
        setGameplayHudVisible(false)

        tvDetailMissionTitle.text = npc.missionTitle
        tvDetailMissionSub.text = npc.missionSubtitle
        tvObjective1.text = "Bicara dengan Dosen Informatika"
        tvObjective2.text = npc.objectiveLearnText
        tvObjective3.text = "Selesaikan tantangan pemrograman"
        tvObjective4.text = "Kembali ke Dosen Informatika"

        applyChecklistStyle(tvCheckTask1, tvObjective1, missionProgressStage >= 1)
        applyChecklistStyle(tvCheckTask2, tvObjective2, missionProgressStage >= 2)
        applyChecklistStyle(tvCheckTask3, tvObjective3, missionProgressStage >= 3)
        applyChecklistStyle(tvCheckTask4, tvObjective4, false)

        when (missionProgressStage) {
            1 -> btnStartSubMission.text = "Mulai Misi ▶"
            2 -> btnStartSubMission.text = "Mulai Tantangan ▶"
            3 -> btnStartSubMission.text = "Kembali ke Dosen ▶"
            else -> btnStartSubMission.text = "Mulai Misi ▶"
        }

        AvatarHelper.applyFace(this, imgMissionAvatar)
        tvMainMissionTitle.text = npc.missionTitle
        tvMainMissionDesc.text = when (missionProgressStage) {
            1 -> "✔ Bicara dengan ${npc.name}\n• ${npc.objectiveLearnText}"
            2 -> "✔ ${npc.objectiveLearnText}\n• Selesaikan tantangan pemrograman"
            else -> "✔ Tantangan selesai\n• Kembali ke ${npc.name}"
        }

        tvLocationTitle.visibility = View.INVISIBLE   // agar judul DETAIL MISI tidak tertutup
        scrollMissionDetail.scrollTo(0, 0)
        missionDetailOverlay.visibility = View.VISIBLE
    }

    private fun applyChecklistStyle(checkBox: TextView, labelText: TextView, isDone: Boolean) {
        if (isDone) {
            checkBox.setBackgroundColor(Color.parseColor("#15803D"))
            checkBox.text = "✔"
            labelText.setTextColor(Color.parseColor("#0F172A"))
            labelText.setTypeface(null, Typeface.BOLD)
        } else {
            checkBox.setBackgroundColor(Color.parseColor("#CBD5E1"))
            checkBox.text = ""
            labelText.setTextColor(Color.parseColor("#334155"))
            labelText.setTypeface(null, Typeface.NORMAL)
        }
    }

    private fun setGameplayHudVisible(visible: Boolean) {
        val state = if (visible) View.VISIBLE else View.GONE
        joystickView.visibility = state
        actionButtonsContainer.visibility = state
        tvLocationTitle.visibility = View.VISIBLE
    }

    // =========================================================================
    // MISI LEVEL 1 (9 LANTAI), DIALOG HASIL MISI, & NAVIGASI GEDUNG UKDC
    // =========================================================================

    private fun trackFloorExplorationForArea(areaId: Int) {
        if (currentLevel != 1 || level1MissionShown) return

        val detectedFloor = when (areaId) {
            1, 3, 33, 34, 35, 36 -> 1
            2, 4, 5, 6, 7 -> if (areaId == 4) currentFloor else 2
            8, 9, 10 -> 3
            11, 12, 19, 20, 21, 22, 23, 24, 25, 26, 27 -> 4
            13, 14, 38 -> 5
            15, 16, 37, 39 -> 6
            17, 18, 28 -> 7
            29, 30 -> 8
            31, 32 -> 9
            else -> 0
        }

        if (detectedFloor in 1..9) {
            val isNewFloor = visitedFloors.add(detectedFloor)
            if (isNewFloor) {
                SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
                Toast.makeText(
                    this,
                    "✅ Lantai $detectedFloor dijelajahi! (${visitedFloors.size}/9 Lantai)",
                    Toast.LENGTH_SHORT
                ).show()
            }
            checkLevel1MissionProgress()
        }
    }

    private fun checkLevel1MissionProgress() {
        if (currentLevel != 1 || level1MissionShown) return

        val controlDone = (if (taskMoved) 1 else 0) + (if (taskActionUsed) 1 else 0)
        val totalDone = controlDone + visitedFloors.size

        val missingFloors = (1..9).filter { it !in visitedFloors }
        val floorHint = if (missingFloors.isEmpty()) {
            if (!walkedOnFloor9) "Berjalanlah di Lt. 9!" else "Semua Lt. 1-9 Selesai!"
        } else {
            "Sisa Lt: ${missingFloors.joinToString(",")}"
        }

        tvMissionStatus.text = "🎯 Misi Lv.1 ($totalDone/11) | Kontrol: $controlDone/2 | Lantai: ${visitedFloors.size}/9 ($floorHint)"

        // Muncul pop-up Misi Selesai setelah menjelajahi Lantai 1-9 DAN pemain berjalan di lantai Lantai 9
        if (taskMoved && taskActionUsed && visitedFloors.size == 9 && walkedOnFloor9) {
            level1MissionShown = true
            handler.postDelayed({
                showMissionCompleteDialog(
                    levelCompleted = 1,
                    starsEarned = 3,
                    missionTitle = "Petualangan Dimulai",
                    missionDesc = "Kamu berhasil menguasai kontrol dasar & menjelajahi seluruh Gedung UKDC (Lantai 1 sampai Lantai 9)!",
                    pointsReward = 100,
                    itemReward = "Lencana: Penjelajah UKDC"
                )
            }, 600)
        }
    }

    private fun showMissionCompleteDialog(
        levelCompleted: Int,
        starsEarned: Int,
        missionTitle: String,
        missionDesc: String,
        pointsReward: Int,
        itemReward: String
    ) {
        SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)

        levelFinished = true   // TAMBAHAN: hentikan pengurangan nyawa
        moveX = 0f
        moveY = 0f
        stopPlayerAnimation()

        val prefs = getSharedPreferences("GamePrefs", MODE_PRIVATE)
        val prevStars = prefs.getInt("LEVEL_${levelCompleted}_STARS", 0)
        val prevLevelPoints = prefs.getInt("LEVEL_${levelCompleted}_POINTS", 0)
        val currentPoints = prefs.getInt("TOTAL_POINTS", 0)
        val prevUnlocked = prefs.getInt("UNLOCKED_LEVEL", 1)
        val nextLevelUnlocked = minOf(6, maxOf(prevUnlocked, levelCompleted + 1))

        // Jika skor baru lebih tinggi daripada percobaan sebelumnya, tambahkan selisihnya
        val additionalPoints = maxOf(0, pointsReward - prevLevelPoints)

        prefs.edit().apply {
            if (starsEarned > prevStars) {
                putInt("LEVEL_${levelCompleted}_STARS", starsEarned)
            }
            if (pointsReward > prevLevelPoints) {
                putInt("LEVEL_${levelCompleted}_POINTS", pointsReward)
            }
            if (additionalPoints > 0) {
                putInt("TOTAL_POINTS", currentPoints + additionalPoints)
            }
            putInt("UNLOCKED_LEVEL", nextLevelUnlocked)
            // Waktu terakhir level ini diselesaikan (tampil di Riwayat Misi, ikut tersimpan ke database)
            putLong("LEVEL_${levelCompleted}_DONE_AT", System.currentTimeMillis())
            apply()
        }

        // Kirim progres terbaru ke Firestore (users/{uid})
        ProgressManager.syncUp(this)
        updateStarCounter()

        val dialogView = layoutInflater.inflate(R.layout.dialog_mission_complete, null)
        val starDisplay = "⭐".repeat(starsEarned) + "☆".repeat(3 - starsEarned)
        dialogView.findViewById<TextView>(R.id.tvDialogStars).text = starDisplay
        dialogView.findViewById<TextView>(R.id.tvDialogMissionTitle).text = missionTitle
        dialogView.findViewById<TextView>(R.id.tvDialogMissionDesc).text = missionDesc
        dialogView.findViewById<TextView>(R.id.tvDialogRewardPoints).text = "⭐ +$pointsReward Poin"
        dialogView.findViewById<TextView>(R.id.tvDialogRewardItem).text = "📕 $itemReward"

        val dialog = AlertDialog.Builder(this)
            .setView(scrollable(dialogView))
            .setCancelable(false)
            .create()

        // Hilangkan background putih kotak bawaan dialog agar CardView membulat sempurna
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        // Level 6 adalah level terakhir: tombol hijau membuka halaman tamat
        val gameFinished = levelCompleted == 6 && GameFinishActivity.isGameFinished(this)
        val btnNextLevel = dialogView.findViewById<Button>(R.id.btnDialogNextLevel)
        if (gameFinished) {
            btnNextLevel.text = "🏆 Lihat Hasil Akhir"
        } else if (levelCompleted == 6) {
            btnNextLevel.visibility = View.GONE
        }

        btnNextLevel.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
            if (gameFinished) {
                startActivity(Intent(this, GameFinishActivity::class.java))
            } else if (levelCompleted < 6) {
                Toast.makeText(
                    this,
                    "Level ${levelCompleted + 1} sekarang terbuka di Pilih Level!",
                    Toast.LENGTH_SHORT
                ).show()
            }
            finish()
        }

        dialogView.findViewById<Button>(R.id.btnDialogBackLevels).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            dialog.dismiss()
            finish()
        }

        dialog.showImmersive(this)
        dialog.fitToScreen(this)
    }

    private fun renderFloor4RoomSigns() {
        roomLabelsContainer.removeAllViews()
        roomLabelsContainer.visibility = View.VISIBLE

        roomLabelsContainer.post {
            val w = roomLabelsContainer.width.toFloat()
            val h = roomLabelsContainer.height.toFloat()

            for (room in floor4Rooms) {
                val signView = TextView(this).apply {
                    text = "${room.code}\n${room.fullName}"
                    textSize = 8.5f
                    setTextColor(Color.WHITE)
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(12, 6, 12, 6)
                    setBackgroundColor(Color.parseColor("#CC0D47A1"))
                }

                val params = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT
                )
                signView.layoutParams = params
                signView.x = w * room.xRatio
                signView.y = h * room.yRatio

                signView.setOnClickListener {
                    SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
                    showFloor4RoomDetail(room.code, room.fullName)
                }

                roomLabelsContainer.addView(signView)
            }
        }
    }

    private fun showFloor4RoomDetail(code: String, name: String) {
        showNavigationDialog(
            title = "📍 $code",
            options = arrayOf("🏛️ Buka Daftar Ruangan"),
            message = "Anda berada di depan $name ($code) - Lantai 4 Gedung Utama UKDC.\nTekan tombol '🚪 MENU LOBBY (LT. 4)' untuk masuk ke ruangan.",
            closeText = "Tutup"
        ) {
            showFloor4RoomsDirectory(onBack = { showFloor4RoomDetail(code, name) })
        }
    }

    // Tombol back membuka lagi pop up sebelumnya; bawaannya menu navigasi area tempat pemain berada
    private fun showFloor4RoomsDirectory(onBack: () -> Unit = { handleInteractionButton() }) {
        val roomList = arrayOf(
            "VL 4A — Ruang Inkubator Bisnis",
            "VL 4B — Ruang Biro Kemahasiswaan & Alumni",
            "VL 4C — Ruang Kelas Sedang (👩‍🏫 Bu Fency)",
            "VL 4D — Ruang Biro Administrasi Akademik",
            "VL 4E — Ruang Biro Administrasi Keuangan",
            "VL 4F — Ruang Laboratorium Hardware Komputer",
            "VL 4G — Ruang Pusat Teknologi Informasi & Komunikasi (PUSTIK)",
            "VL 4H — Ruang Kelas Sedang (👨‍🏫 Pak Stephanus)",
            "VL 4I — Ruang Kelas Sedang (👨‍🏫 Pak Andre)",
            "VL 4J — Ruang Laboratorium Komputer (👩‍🏫 Bu Yulia)",
            "VL 4K — Ruang Lab. Komputer (👨‍🏫 Pak Ryan)"
        )

        showNavigationDialog(
            "🏛️ DAFTAR RUANGAN LANTAI 4 (VIDYA LOKA)",
            roomList,
            closeText = "Tutup",
            onBack = onBack
        ) { which ->
            when (which) {
                0 -> enterRoom(27, "VL 4A - Ruang Inkubator Bisnis")
                1 -> enterRoom(26, "VL 4B - Ruang Biro Kemahasiswaan & Alumni")
                2 -> {
                    activeKelasLt4Name = "VL 4C - Ruang Kelas Sedang"
                    enterRoom(21, activeKelasLt4Name)
                }
                3 -> enterRoom(23, "VL 4D - Ruang Biro Administrasi Akademik")
                4 -> enterRoom(24, "VL 4E - Ruang Biro Administrasi Keuangan")
                5 -> enterRoom(22, "VL 4F - Ruang Laboratorium Hardware Komputer")
                6 -> enterRoom(25, "VL 4G - Ruang Pusat Teknologi Informasi & Komunikasi (PUSTIK)")
                7 -> {
                    activeKelasLt4Name = "VL 4H - Ruang Kelas Sedang"
                    enterRoom(21, activeKelasLt4Name)
                }
                8 -> {
                    activeKelasLt4Name = "VL 4I - Ruang Kelas Sedang"
                    enterRoom(21, activeKelasLt4Name)
                }
                9 -> enterRoom(20, "VL 4J - Ruang Laboratorium Komputer")
                10 -> enterRoom(19, "VL 4K - Ruang Lab. Komputer")
            }
        }
    }

    // Ruangan Lantai 5 (area 38). Urutan gambar latar harus sama dengan urutan ruangan.
    private val floor5Rooms = listOf(
        "VL 5A" to "Ruang Kelas Kecil",
        "VL 5B" to "Ruang Kelas Kecil",
        "VL 5C" to "Ruang Dosen Prodi Akuntansi",
        "VL 5D" to "Ruang Kelas Sedang",
        "VL 5E" to "Ruang Kelas Sedang",
        "VL 5F" to "Ruang Kelas Sedang",
        "VL 5G" to "Ruang Dosen Prodi Manajemen",
        "VL 5H" to "Ruang Kelas Sedang",
        "VL 5I" to "Ruang Kelas Kecil",
        "VL 5J" to "Ruang Kelas Kecil"
    )
    private val floor5Backgrounds = intArrayOf(
        R.drawable.bg_ukdc_vl5a, R.drawable.bg_ukdc_vl5b, R.drawable.bg_ukdc_vl5c,
        R.drawable.bg_ukdc_vl5d, R.drawable.bg_ukdc_vl5e, R.drawable.bg_ukdc_vl5f,
        R.drawable.bg_ukdc_vl5g, R.drawable.bg_ukdc_vl5h, R.drawable.bg_ukdc_vl5i,
        R.drawable.bg_ukdc_vl5j
    )

    private fun showFloor5RoomsDirectory() {
        showRoomsDirectory(floor = 5, rooms = floor5Rooms) { which ->
            val (code, name) = floor5Rooms[which]
            activeRoomLt5 = which
            enterRoom(38, "$code - $name")
        }
    }

    // Ruangan Lantai 6 (area 39). Urutan gambar latar harus sama dengan urutan ruangan.
    private val floor6Rooms = listOf(
        "VL 6A" to "Ruang Kelas Besar",
        "VL 6B" to "Ruang Kelas Sedang",
        "VL 6C" to "Ruang Kelas Sedang",
        "VL 6D" to "Ruang Kelas Kecil",
        "VL 6E" to "Ruang Kelas Kecil",
        "VL 6F" to "Ruang Tugas Akhir",
        "VL 6G" to "Ruang Laboratorium Arsitektur",
        "VL 6H" to "Ruang Smart Class",
        "VL 6I" to "Ruang Kelas Sedang",
        "VL 6J" to "Ruang Kelas Kecil",
        "VL 6K" to "Ruang Kelas Kecil"
    )
    private val floor6Backgrounds = intArrayOf(
        R.drawable.bg_ukdc_vl6a, R.drawable.bg_ukdc_vl6b, R.drawable.bg_ukdc_vl6c,
        R.drawable.bg_ukdc_vl6d, R.drawable.bg_ukdc_vl6e, R.drawable.bg_ukdc_vl6f,
        R.drawable.bg_ukdc_vl6g, R.drawable.bg_ukdc_vl6h, R.drawable.bg_ukdc_vl6i,
        R.drawable.bg_ukdc_vl6j, R.drawable.bg_ukdc_vl6k
    )

    private fun showFloor6RoomsDirectory() {
        showRoomsDirectory(floor = 6, rooms = floor6Rooms) { which ->
            val (code, name) = floor6Rooms[which]
            activeRoomLt6 = which
            enterRoom(39, "$code - $name")
        }
    }

    private fun showRoomsDirectory(floor: Int, rooms: List<Pair<String, String>>, onEnterRoom: (Int) -> Unit) {
        showNavigationDialog(
            "🏛️ DAFTAR RUANGAN LANTAI $floor (VIDYA LOKA)",
            rooms.map { (code, name) -> "$code — $name" }.toTypedArray(),
            closeText = "Tutup",
            onBack = { handleInteractionButton() }
        ) { which ->
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            onEnterRoom(which)
        }
    }

    private fun handleInteractionButton() {
        when (currentArea) {
            0 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Lobby Gedung UKDC (Lt. 1)",
                        "🪜 Masuk Lorong Tangga (Lt. 1)",
                        "🛗 Masuk Area Lift Utama (Lt. 1)"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    currentFloor = 1
                    currentArea = when (which) {
                        0 -> 33
                        1 -> 1
                        else -> 3
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            33 -> {
                showNavigationMenu(
                    arrayOf(
                        "💬 Bicara dengan Staff PMB (Clara Heranis Singal)",
                        "🪜 Ke Lorong Tangga (Lt. 1)",
                        "🛗 Ke Area Lift Utama (Lt. 1)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> startInteractiveNpcDialog(staffPmbClara)
                        1 -> {
                            currentArea = 1
                            currentFloor = 1
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 3
                            currentFloor = 1
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            1 -> {
                showNavigationMenu(
                    arrayOf(
                        "🪜 Naik Tangga ke Lt. 2",
                        "🙏 Ke Lorong Bunda Maria (Menuju Kantin)",
                        "🏛️ Kembali ke Lobby Gedung UKDC (Lt. 1)",
                        "🛗 Ke Area Lift Utama (Lt. 1)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentFloor = 2
                            currentArea = 2
                        }
                        1 -> {
                            currentFloor = 1
                            currentArea = 34
                        }
                        2 -> {
                            currentFloor = 1
                            currentArea = 33
                        }
                        3 -> {
                            currentFloor = 1
                            currentArea = 3
                        }
                        4 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            34 -> {
                showNavigationMenu(
                    arrayOf(
                        "🍽️ Maju ke Kantin UKDC (Lt. 1)",
                        "🪜 Kembali ke Lorong Tangga (Lt. 1)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 35
                            currentFloor = 1
                        }
                        1 -> {
                            currentArea = 1
                            currentFloor = 1
                        }
                        2 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            35 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏍️ Maju ke Parkir Motor & Gedung Asrama UKDC",
                        "🙏 Kembali ke Lorong Bunda Maria",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 36
                            currentFloor = 1
                        }
                        1 -> {
                            currentArea = 34
                            currentFloor = 1
                        }
                        2 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            36 -> {
                showNavigationMenu(
                    arrayOf(
                        "🍽️ Kembali ke Kantin UKDC (Lt. 1)",
                        "🏛️ Kembali ke Lobby Gedung UKDC (Lt. 1)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 35
                            currentFloor = 1
                        }
                        1 -> {
                            currentArea = 33
                            currentFloor = 1
                        }
                        2 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            2 -> {
                showNavigationMenu(
                    arrayOf(
                        "🚪 Masuk Ruang Sakristi",
                        "⛪ Masuk Kapel St. Agnes",
                        "🏛️ Masuk Vidya Loka (Lt. 2)",
                        "🪜 Naik Tangga ke Lt. 3",
                        "🏃 Turun Tangga ke Lt. 1",
                        "🛗 Ke Area Lift (Lt. 2)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> currentArea = 5
                        1 -> currentArea = 6
                        2 -> currentArea = 7
                        3 -> {
                            currentArea = 8
                            currentFloor = 3
                        }
                        4 -> {
                            currentArea = 1
                            currentFloor = 1
                        }
                        5 -> {
                            currentFloor = 2
                            currentArea = 4
                        }
                        6 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            3 -> {
                showNavigationMenu(arrayOf("🛗 Masuk Lift (Pilih Lantai)", "🪜 Ke Lorong Tangga (Lt. 1)", "🌳 Keluar ke Halaman Depan")) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showElevatorFloorDialog()
                        1 -> {
                            currentFloor = 1
                            currentArea = 1
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            4 -> {
                showNavigationMenu(arrayOf("🛗 Masuk Lift (Pilih Lantai)", "🪜 Ke Lorong Tangga", "🌳 Keluar ke Halaman Depan")) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showElevatorFloorDialog()
                        1 -> {
                            currentArea = when (currentFloor) {
                                2 -> 2
                                3 -> 8
                                4 -> 11
                                5 -> 13
                                6 -> 15
                                7 -> 17
                                8 -> 29
                                9 -> 31
                                else -> 1
                            }
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            5, 6, 7 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 2
                currentArea = 2
                updateAreaBackground(playDoorSfx = true)
            }
            8 -> {
                showNavigationMenu(
                    arrayOf(
                        "🪜 Naik Tangga ke Lt. 4",
                        "🏃 Turun Tangga ke Lt. 2",
                        "🛗 Ke Area Lift (Lt. 3)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 11
                            currentFloor = 4
                        }
                        1 -> {
                            currentArea = 2
                            currentFloor = 2
                        }
                        2 -> {
                            currentArea = 9
                            currentFloor = 3
                        }
                        3 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            9 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Masuk Vidya Loka (Lt. 3)",
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 3)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> currentArea = 10
                        1 -> showElevatorFloorDialog()
                        2 -> currentArea = 8
                        3 -> currentArea = 0
                    }
                    if (which != 1) updateAreaBackground(playDoorSfx = true)
                }
            }
            10 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 3
                currentArea = 9
                updateAreaBackground(playDoorSfx = true)
            }
            11 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Lihat Daftar Ruangan Lt. 4 (VL 4A - VL 4K)",
                        "🪜 Naik Tangga ke Lt. 5",
                        "🏃 Turun Tangga ke Lt. 3",
                        "🛗 Ke Area Lift (Lt. 4)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showFloor4RoomsDirectory()
                        1 -> {
                            currentArea = 13
                            currentFloor = 5
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 8
                            currentFloor = 3
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 12
                            currentFloor = 4
                            updateAreaBackground(playDoorSfx = true)
                        }
                        4 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            12 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Lihat Daftar Ruangan Lt. 4 (VL 4A - VL 4K)",
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 4)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showFloor4RoomsDirectory()
                        1 -> showElevatorFloorDialog()
                        2 -> {
                            currentArea = 11
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            13 -> {
                showNavigationMenu(
                    arrayOf(
                        "🪜 Naik Tangga ke Lt. 6",
                        "🏃 Turun Tangga ke Lt. 4",
                        "🛗 Ke Area Lift (Lt. 5)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 15
                            currentFloor = 6
                        }
                        1 -> {
                            currentArea = 11
                            currentFloor = 4
                        }
                        2 -> {
                            currentArea = 14
                            currentFloor = 5
                        }
                        3 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            14 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Lihat Daftar Ruangan Lt. 5 (VL 5A - VL 5J)",
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 5)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showFloor5RoomsDirectory()
                        1 -> showElevatorFloorDialog()
                        2 -> {
                            currentArea = 13
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            15 -> {
                showNavigationMenu(
                    arrayOf(
                        "🪜 Naik Tangga ke Lt. 7",
                        "🏃 Turun Tangga ke Lt. 5",
                        "🛗 Ke Area Lift (Lt. 6)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 17
                            currentFloor = 7
                        }
                        1 -> {
                            currentArea = 13
                            currentFloor = 5
                        }
                        2 -> {
                            currentArea = 16
                            currentFloor = 6
                        }
                        3 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            16 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Masuk Vidya Loka (Lt. 6)",
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 6)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 37
                            currentFloor = 6
                            updateAreaBackground(playDoorSfx = true)
                        }
                        1 -> showElevatorFloorDialog()
                        2 -> {
                            currentArea = 15
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            // Vidya Loka Lantai 6: daftar ruangan, atau kembali ke Lobby Lift Lt. 6 (Ruang Kelas)
            37 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Lihat Daftar Ruangan Lt. 6 (VL 6A - VL 6K)",
                        "⬅️ Keluar Vidya Loka"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showFloor6RoomsDirectory()
                        1 -> {
                            currentFloor = 6
                            currentArea = 16
                            updateAreaBackground(playDoorSfx = true)
                            Toast.makeText(this, "Kembali ke Lobby Lift Lt. 6 (Ruang Kelas)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            17 -> {
                showNavigationMenu(
                    arrayOf(
                        "🪜 Naik Tangga ke Lt. 8",
                        "🏃 Turun Tangga ke Lt. 6",
                        "🛗 Ke Area Lift (Lt. 7)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 29
                            currentFloor = 8
                        }
                        1 -> {
                            currentArea = 15
                            currentFloor = 6
                        }
                        2 -> {
                            currentArea = 18
                            currentFloor = 7
                        }
                        3 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            18 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏛️ Masuk Vidya Loka (Lt. 7)",
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 7)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 28
                            currentFloor = 7
                            updateAreaBackground(playDoorSfx = true)
                        }
                        1 -> showElevatorFloorDialog()
                        2 -> {
                            currentArea = 17
                            updateAreaBackground(playDoorSfx = true)
                        }
                        3 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            19, 20, 21, 22, 23, 24, 25, 26, 27 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 4
                currentArea = 12
                updateAreaBackground(playDoorSfx = true)
                Toast.makeText(this, "Kembali ke Lobby Lift Lt. 4", Toast.LENGTH_SHORT).show()
            }
            // Ruangan Lt. 5 (VL 5A - VL 5J) -> Kembali ke Lobby Lift Lt. 5 (Ruang Kelas)
            38 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 5
                currentArea = 14
                updateAreaBackground(playDoorSfx = true)
                Toast.makeText(this, "Kembali ke Lobby Lift Lt. 5 (Ruang Kelas)", Toast.LENGTH_SHORT).show()
            }
            // Ruangan Lt. 6 (VL 6A - VL 6K) -> Kembali ke Vidya Loka Lantai 6
            39 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 6
                currentArea = 37
                updateAreaBackground(playDoorSfx = true)
                Toast.makeText(this, "Kembali ke Vidya Loka Lantai 6", Toast.LENGTH_SHORT).show()
            }
            // Vidya Loka Lantai 7 -> Kembali ke Lobby Lift Lt. 7 (Ruang Dosen)
            28 -> {
                areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                currentFloor = 7
                currentArea = 18
                updateAreaBackground(playDoorSfx = true)
                Toast.makeText(this, "Kembali ke Lobby Lift Lt. 7 (Ruang Dosen)", Toast.LENGTH_SHORT).show()
            }
            // Lobby Tangga (Lt. 8)
            29 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏃 Turun Tangga ke Lt. 7",
                        "🪜 Naik Tangga ke Lt. 9",
                        "🛗 Ke Area Lift (Lt. 8)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 17
                            currentFloor = 7
                        }
                        1 -> {
                            currentArea = 31
                            currentFloor = 9
                        }
                        2 -> {
                            currentArea = 30
                            currentFloor = 8
                        }
                        3 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            // Lobby Lift Lt. 8 (Lapangan)
            30 -> {
                showNavigationMenu(
                    arrayOf(
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 8)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showElevatorFloorDialog()
                        1 -> {
                            currentArea = 29
                            currentFloor = 8
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
            // Lobby Tangga (Lt. 9)
            31 -> {
                showNavigationMenu(
                    arrayOf(
                        "🏃 Turun Tangga ke Lt. 8",
                        "🛗 Ke Area Lift (Lt. 9)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> {
                            currentArea = 29
                            currentFloor = 8
                        }
                        1 -> {
                            currentArea = 32
                            currentFloor = 9
                        }
                        2 -> currentArea = 0
                    }
                    updateAreaBackground(playDoorSfx = true)
                }
            }
            // Lobby Lift Lt. 9 (Tribun)
            32 -> {
                showNavigationMenu(
                    arrayOf(
                        "🛗 Masuk Lift (Pilih Lantai)",
                        "🪜 Ke Lorong Tangga (Lt. 9)",
                        "🌳 Keluar ke Halaman Depan"
                    )
                ) { which ->
                    areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
                    when (which) {
                        0 -> showElevatorFloorDialog()
                        1 -> {
                            currentArea = 31
                            currentFloor = 9
                            updateAreaBackground(playDoorSfx = true)
                        }
                        2 -> {
                            currentArea = 0
                            updateAreaBackground(playDoorSfx = true)
                        }
                    }
                }
            }
        }
    }

    private fun showNavigationMenu(options: Array<String>, onSelect: (Int) -> Unit) {
        showNavigationDialog("🧭 PILIH NAVIGASI AREA", options) { which ->
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            onSelect(which)
        }
    }

    private fun showElevatorFloorDialog() {
        val floors = arrayOf(
            "Lantai 1 (Lobby Utama)",
            "Lantai 2 (Aula Auditorium)",
            "Lantai 3 (Aula Auditorium)",
            "Lantai 4 (PUSTIK & Ruang Kelas)",
            "Lantai 5 (Ruang Kelas)",
            "Lantai 6 (Ruang Kelas)",
            "Lantai 7 (Ruang Dosen)",
            "Lantai 8 (Lapangan)",
            "Lantai 9 (Tribun)"
        )

        showNavigationDialog("🛗 PILIH LANTAI TUJUAN", floors, onBack = { handleInteractionButton() }) { which ->
            areaTransitionCooldownUntil = SystemClock.elapsedRealtime() + 900L
            currentFloor = which + 1
            when (currentFloor) {
                1 -> {
                    currentArea = 3
                    Toast.makeText(this, "Tiba di Area Lift Utama (Lantai 1)", Toast.LENGTH_SHORT).show()
                }
                3 -> {
                    currentArea = 9
                    Toast.makeText(this, "Tiba di Lobby Lift Lantai 3 (Vidya Loka Lantai 3)", Toast.LENGTH_SHORT).show()
                }
                4 -> {
                    currentArea = 12
                    Toast.makeText(this, "Tiba di Lobby Lift Lantai 4 (PUSTIK & Ruang Kelas)", Toast.LENGTH_SHORT).show()
                }
                5 -> {
                    currentArea = 14
                    Toast.makeText(this, "Tiba di Lobby Lift Lantai 5 (Ruang Kelas)", Toast.LENGTH_SHORT).show()
                }
                6 -> {
                    currentArea = 16
                    Toast.makeText(this, "Tiba di Lobby Lift Lantai 6 (Ruang Kelas)", Toast.LENGTH_SHORT).show()
                }
                7 -> {
                    currentArea = 18
                    Toast.makeText(this, "Tiba di Lobby Lift Lt. 7 (Ruang Dosen)", Toast.LENGTH_SHORT).show()
                }
                8 -> {
                    currentArea = 30
                    Toast.makeText(this, "Tiba di Lobby Lift Lt. 8 (Lapangan)", Toast.LENGTH_SHORT).show()
                }
                9 -> {
                    currentArea = 32
                    Toast.makeText(this, "Tiba di Lobby Lift Lt. 9 (Tribun)", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    currentArea = 4
                    Toast.makeText(this, "Tiba di Lobby Lift Lantai $currentFloor", Toast.LENGTH_SHORT).show()
                }
            }
            updateAreaBackground(playDoorSfx = true)
        }
    }

    private fun updateAreaBackground(playDoorSfx: Boolean = false) {
        if (playDoorSfx) {
            SoundManager.playSfx(this, SoundManager.SfxType.DOOR)
        }

        stopPlayerAnimation()
        moveX = 0f
        moveY = 0f
        roomLabelsContainer.visibility = View.GONE

        when (currentArea) {
            0 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_front)
                tvLocationTitle.text = "Lokasi: Halaman Utama UKDC"
                btnEnter.text = "🚪 MASUK GEDUNG"
            }
            33 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lobby1)
                tvLocationTitle.text = "Lokasi: Lobby Gedung UKDC (Lt. 1)"
                btnEnter.text = "🧭 MENU LOBBY (LT. 1)"
            }
            1 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs)
                tvLocationTitle.text = "Lokasi: Lorong Tangga (Lt. 1)"
                btnEnter.text = "🧭 MENU NAVIGASI"
            }
            34 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lorong_maria)
                tvLocationTitle.text = "Lokasi: Lorong Bunda Maria (Menuju Kantin)"
                btnEnter.text = "🧭 MENU LORONG"
            }
            35 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_kantin)
                tvLocationTitle.text = "Lokasi: Kantin UKDC (Lt. 1)"
                btnEnter.text = "🧭 MENU KANTIN"
            }
            36 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_parkir_asrama)
                tvLocationTitle.text = "Lokasi: Parkir Motor & Gedung Asrama UKDC"
                btnEnter.text = "🧭 MENU AREA ASRAMA"
            }
            2 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby)
                tvLocationTitle.text = "Lokasi: Lobby Tangga & Ruangan (Lt. 2)"
                btnEnter.text = "🚪 MENU RUANGAN (LT. 2)"
            }
            3 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift)
                tvLocationTitle.text = "Lokasi: Area Lift Utama (Lt. 1)"
                btnEnter.text = "🛗 MENU LIFT (LT. 1)"
            }
            4 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby)
                tvLocationTitle.text = "Lokasi: Lobby Depan Lift (Lt. $currentFloor)"
                btnEnter.text = "🚪 MENU LOBBY"
            }
            5 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_sakristi)
                tvLocationTitle.text = "Lokasi: Ruang Sakristi (Lt. 2)"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            6 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_chapel)
                tvLocationTitle.text = "Lokasi: Kapel St. Agnes (Lt. 2)"
                btnEnter.text = "⬅️ KELUAR KAPEL"
            }
            7 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vidyaloka2)
                tvLocationTitle.text = "Lokasi: Vidya Loka Lantai 2"
                btnEnter.text = "⬅️ KELUAR VIDYA LOKA"
            }
            8 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby3)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 3)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 3)"
            }
            9 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby3)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 3 (Vidya Loka Lantai 3)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 3)"
            }
            10 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vidyaloka3)
                tvLocationTitle.text = "Lokasi: Vidya Loka Lantai 3"
                btnEnter.text = "⬅️ KELUAR VIDYA LOKA"
            }
            11 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby4)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 4)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 4)"
            }
            12 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby4)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 4 (PUSTIK & Ruang Kelas)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 4)"
                renderFloor4RoomSigns()
            }
            13 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby5)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 5)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 5)"
            }
            14 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby5)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 5 (Ruang Kelas)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 5)"
            }
            38 -> {
                val (code, name) = floor5Rooms[activeRoomLt5]
                mapLayout.setBackgroundResource(floor5Backgrounds[activeRoomLt5])
                tvLocationTitle.text = "Lokasi: $code - $name"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            39 -> {
                val (code, name) = floor6Rooms[activeRoomLt6]
                mapLayout.setBackgroundResource(floor6Backgrounds[activeRoomLt6])
                tvLocationTitle.text = "Lokasi: $code - $name"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            15 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby6)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 6)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 6)"
            }
            16 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby6)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 6 (Ruang Kelas)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 6)"
            }
            37 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vidyaloka6)
                tvLocationTitle.text = "Lokasi: Vidya Loka Lantai 6"
                btnEnter.text = "🏛️ MENU VIDYA LOKA (LT. 6)"
            }
            17 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby7)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 7)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 7)"
            }
            18 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby7)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 7 (Ruang Dosen)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 7)"
            }
            19 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4k)
                tvLocationTitle.text = "Lokasi: VL 4K - Ruang Lab. Komputer"
                btnEnter.text = "⬅️ KELUAR VL 4K"
            }
            20 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4j)
                tvLocationTitle.text = "Lokasi: VL 4J - Ruang Laboratorium Komputer"
                btnEnter.text = "⬅️ KELUAR VL 4J"
            }
            21 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_kelas_lt4)
                tvLocationTitle.text = "Lokasi: $activeKelasLt4Name"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            22 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4f)
                tvLocationTitle.text = "Lokasi: VL 4F - Ruang Lab. Hardware Komputer"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            23 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4d)
                tvLocationTitle.text = "Lokasi: VL 4D - Ruang Biro Administrasi Akademik"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            24 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4e)
                tvLocationTitle.text = "Lokasi: VL 4E - Ruang Biro Administrasi Keuangan"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            25 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4g)
                tvLocationTitle.text = "Lokasi: VL 4G - Ruang PUSTIK"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            26 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4b)
                tvLocationTitle.text = "Lokasi: VL 4B - Ruang Biro Kemahasiswaan & Alumni"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            27 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vl4a)
                tvLocationTitle.text = "Lokasi: VL 4A - Ruang Inkubator Bisnis"
                btnEnter.text = "⬅️ KELUAR RUANGAN"
            }
            28 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_vidyaloka7)
                tvLocationTitle.text = "Lokasi: Vidya Loka Lantai 7"
                btnEnter.text = "⬅️ KELUAR VIDYA LOKA"
            }
            29 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby8)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 8)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 8)"
            }
            30 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby8)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 8 (Lapangan)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 8)"
            }
            31 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_stairs_lobby9)
                tvLocationTitle.text = "Lokasi: Lobby Tangga (Lt. 9)"
                btnEnter.text = "🧭 MENU NAVIGASI (LT. 9)"
            }
            32 -> {
                mapLayout.setBackgroundResource(R.drawable.bg_ukdc_lift_lobby9)
                tvLocationTitle.text = "Lokasi: Lobby Lift Lt. 9 (Tribun)"
                btnEnter.text = "🚪 MENU LOBBY (LT. 9)"
            }
        }

        imgPlayer.translationX = 0f
        imgPlayer.translationY = 0f
        imgPlayer.rotationY = 0f
        imgPlayer.setImageResource(R.drawable.player_back)

        updateNpcInRoom()
        trackFloorExplorationForArea(currentArea)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(gameLoop)
        lifeHandler.removeCallbacks(lifeRunnable)
        typewriterHandler.removeCallbacks(typewriterRunnable)
    }

    private fun hideSystemUI() = hideSystemUIFullscreen()   // satu aturan untuk semua versi Android (UiExt.kt)
}