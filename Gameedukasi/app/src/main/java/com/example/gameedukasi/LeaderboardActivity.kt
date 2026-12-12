package com.example.gameedukasi

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.MediaStore
import android.widget.ImageView
import android.widget.Toast
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class LeaderboardActivity : AppCompatActivity() {

    private lateinit var syncOverlay: FrameLayout
    private lateinit var tvSyncIcon: TextView
    private lateinit var tvSyncTitle: TextView
    private lateinit var tvSyncSub: TextView
    private lateinit var progressSync: ProgressBar
    private lateinit var btnSyncRetry: Button
    private lateinit var listContainer: LinearLayout
    private lateinit var tvMyRank: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var loadId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_leaderboard)
        hideSystemUIFullscreen()
        SoundManager.init(this)

        syncOverlay = findViewById(R.id.syncOverlay)
        tvSyncIcon = findViewById(R.id.tvSyncIcon)
        tvSyncTitle = findViewById(R.id.tvSyncTitle)
        tvSyncSub = findViewById(R.id.tvSyncSub)
        progressSync = findViewById(R.id.progressSync)
        btnSyncRetry = findViewById(R.id.btnSyncRetry)
        listContainer = findViewById(R.id.listContainer)
        tvMyRank = findViewById(R.id.tvMyRank)

        findViewById<ImageButton>(R.id.btnBackLeaderboard).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            finish()
        }
        findViewById<Button>(R.id.btnScreenshotRank).setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            saveScreenshot()
        }
        btnSyncRetry.setOnClickListener {
            SoundManager.playSfx(this, SoundManager.SfxType.CLICK)
            loadLeaderboard()
        }

        loadLeaderboard()
    }

    private fun showSync(icon: String, title: String, sub: String, loading: Boolean) {
        syncOverlay.visibility = View.VISIBLE
        tvSyncIcon.text = icon
        tvSyncTitle.text = title
        tvSyncSub.text = sub
        progressSync.visibility = if (loading) View.VISIBLE else View.GONE
        btnSyncRetry.visibility = if (loading || icon == "✅") View.GONE else View.VISIBLE
    }

    /** Alur: kirim progres ke server -> ambil Top 10 -> tampilkan. */
    private fun loadLeaderboard() {
        val myLoad = ++loadId
        showSync("☁️", "Menyimpan progres...", "Mengirim data skor dan misi ke server.", true)

        var fetched = false
        val goFetch = {
            if (!fetched && myLoad == loadId) {
                fetched = true
                fetchData(myLoad)
            }
        }
        ProgressManager.syncUp(this) { goFetch() }
        handler.postDelayed({ goFetch() }, 6000L)   // jaga-jaga jika koneksi lambat/offline
    }

    private fun fetchData(myLoad: Int) {
        showSync("☁️", "Mengambil data peringkat...", "Mengunduh Leaderboard dari server.", true)
        ProgressManager.fetchLeaderboard { list ->
            if (myLoad != loadId || isFinishing || isDestroyed) return@fetchLeaderboard
            if (list == null) {
                showSync("⚠️", "Gagal terhubung", "Periksa koneksi internet kamu, lalu coba lagi.", false)
                return@fetchLeaderboard
            }
            renderList(list)

            val myPoints = getSharedPreferences("GamePrefs", MODE_PRIVATE).getInt("TOTAL_POINTS", 0)
            tvMyRank.text = "Peringkat Saya: - | Total Poin: $myPoints"
            ProgressManager.fetchMyRank(myPoints) { rank ->
                if (myLoad == loadId && !isFinishing) {
                    tvMyRank.text = "Peringkat Saya: ${rank ?: "-"} | Total Poin: $myPoints"
                }
            }

            SoundManager.playSfx(this, SoundManager.SfxType.SUCCESS)
            showSync("✅", "Sinkronisasi Berhasil!", "Data progres kamu tersimpan di cloud.", false)
            handler.postDelayed({
                if (myLoad == loadId) syncOverlay.visibility = View.GONE
            }, 900L)
        }
    }

    // ------------------------------------------------------------------ tampilan

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun renderList(list: List<LeaderEntry>) {
        listContainer.removeAllViews()
        val myUid = FirebaseAuth.getInstance().currentUser?.uid

        if (list.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = "Belum ada data peringkat. Selesaikan misi untuk masuk Leaderboard!"
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(40), 0, 0)
            })
            return
        }

        // Podium Top 3 (urutan tampil: 2 - 1 - 3), data diambil dari database
        val podium = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER or Gravity.BOTTOM
            setPadding(0, dp(2), 0, dp(8))
        }
        val order = listOf(1, 0, 2)
        val medals = listOf("🥇", "🥈", "🥉")
        val pedestalH = listOf(100, 78, 64)
        val avatarSize = listOf(64, 52, 52)
        val colors = listOf("#F59E0B", "#94A3B8", "#C2410C")
        for (idx in order) {
            val e = list.getOrNull(idx) ?: continue
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(dp(136), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginStart = dp(5); marginEnd = dp(5)
                }
            }
            col.addView(avatarView(e, avatarSize[idx], colors[idx], e.uid == myUid))
            val pedestal = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor(colors[idx]))
                setPadding(dp(6), dp(4), dp(6), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(pedestalH[idx])
                ).apply { topMargin = dp(4) }
            }
            pedestal.addView(tv("${medals[idx]} ${idx + 1}", 20f, "#FFFFFF", true))
            pedestal.addView(tv(if (e.uid == myUid) "${e.name} (Kamu)" else e.name, 12.5f, "#FFFFFF", true).apply {
                maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            })
            pedestal.addView(tv("${e.points} Poin", 11.5f, "#FFFFFF", false))
            col.addView(pedestal)
            podium.addView(col)
        }
        listContainer.addView(podium)

        // Tabel peringkat 4 dst.
        if (list.size > 3) {
            listContainer.addView(row("Peringkat", "Pemain", "Total Poin", "#CC0D47A1", "#FFC107", true))
            list.forEachIndexed { i, e ->
                if (i < 3) return@forEachIndexed
                val mine = e.uid == myUid
                listContainer.addView(
                    row(
                        "${i + 1}",
                        if (mine) "${e.name} (Kamu)" else e.name,
                        "${e.points}",
                        if (mine) "#FFF3C4" else "#E6F8FAFC",
                        "#0F172A",
                        mine
                    )
                )
            }
        }
    }

    /** Avatar bulat: foto wajah untuk pemain sendiri, huruf awal nama untuk pemain lain. */
    private fun avatarView(e: LeaderEntry, sizeDp: Int, ringColor: String, mine: Boolean): View {
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#1565C0"))
            setStroke(dp(3), Color.parseColor(ringColor))
        }
        return if (mine) {
            ImageView(this).apply {
                background = ring
                setPadding(dp(3), dp(3), dp(3), dp(3))
                scaleType = ImageView.ScaleType.CENTER_CROP
                AvatarHelper.applyFace(this@LeaderboardActivity, this)
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            }
        } else {
            TextView(this).apply {
                background = ring
                text = e.name.trim().take(1).uppercase().ifEmpty { "?" }
                setTextColor(Color.WHITE)
                textSize = if (sizeDp > 56) 26f else 22f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            }
        }
    }

    /** Simpan tampilan peringkat sebagai gambar ke galeri. */
    private fun saveScreenshot() {
        try {
            val root = findViewById<View>(android.R.id.content)
            val bmp = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
            root.draw(Canvas(bmp))
            val name = "leaderboard_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CodeAdventure")
                }
                val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("insert gagal")
                contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                Toast.makeText(this, "📷 Peringkat disimpan di galeri (Pictures/CodeAdventure)", Toast.LENGTH_LONG).show()
            } else {
                val dir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES)
                val f = java.io.File(dir, name)
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                Toast.makeText(this, "📷 Disimpan: ${f.absolutePath}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal menyimpan screenshot", Toast.LENGTH_SHORT).show()
        }
    }

    private fun tv(text: String, size: Float, color: String, bold: Boolean) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(Color.parseColor(color))
        gravity = Gravity.CENTER
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun row(c1: String, c2: String, c3: String, bg: String, fg: String, bold: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor(bg))
            setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(2) }

            addView(tv(c1, 13f, fg, bold).apply {
                layoutParams = LinearLayout.LayoutParams(dp(80), LinearLayout.LayoutParams.WRAP_CONTENT)
            })
            addView(tv(c2, 13f, fg, bold).apply {
                gravity = Gravity.START
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(tv(c3, 13f, fg, bold).apply {
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(dp(90), LinearLayout.LayoutParams.WRAP_CONTENT)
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

    override fun onDestroy() {
        super.onDestroy()
        loadId++   // batalkan callback yang masih berjalan
        handler.removeCallbacksAndMessages(null)
    }
}
