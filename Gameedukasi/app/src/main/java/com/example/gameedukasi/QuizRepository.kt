package com.example.gameedukasi

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject

/** Satu soal Tantangan. */
data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val hint: String,
    val explanation: String
)

/** Dari mana soal diambil: server (Firestore), cache di perangkat, atau berkas cadangan di dalam APK. */
enum class QuizSource { SERVER, CACHE, BUNDLED }

/** Alasan soal tidak diambil dari server. */
enum class QuizReason { NONE, EMPTY, TIMEOUT, ERROR }

data class QuizResult(
    val questions: List<QuizQuestion>,
    val source: QuizSource,
    val reason: QuizReason = QuizReason.NONE,
    val detail: String = ""
)

/**
 * Sumber soal Tantangan = database Firestore, koleksi "quiz_questions".
 *
 * Dokumen (id contoh "L2_01"):
 *   level: Int (2..6)          order: Int (urutan soal)      active: Boolean (false = disembunyikan)
 *   question: String           options: List<String> (2..4)  correctIndex: Int (0-based)
 *   hint: String               explanation: String
 *
 * Urutan pengambilan: Firestore -> cache terakhir yang berhasil diunduh -> assets/quiz_seed.json
 * (dua yang terakhir hanya cadangan agar game tetap bisa dimainkan saat offline).
 */
object QuizRepository {
    const val COLLECTION = "quiz_questions"
    private const val PREFS = "QuizCache"
    private const val SEED_ASSET = "quiz_seed.json"
    private const val TIMEOUT_MS = 6000L

    private val db get() = FirebaseFirestore.getInstance()
    private val main = Handler(Looper.getMainLooper())

    /** Callback selalu dipanggil tepat satu kali di main thread. */
    fun load(ctx: Context, level: Int, onResult: (QuizResult) -> Unit) {
        val app = ctx.applicationContext
        var finished = false

        fun finish(r: QuizResult) {
            if (finished) return
            finished = true
            onResult(r)
        }

        fun fallbackLocal(reason: QuizReason, detail: String = "") {
            val cached = readCache(app, level)
            if (cached.isNotEmpty()) {
                finish(QuizResult(cached, QuizSource.CACHE, reason, detail))
                return
            }
            finish(QuizResult(readSeedAsset(app, level), QuizSource.BUNDLED, reason, detail))
        }

        val timeout = Runnable { fallbackLocal(QuizReason.TIMEOUT) }
        main.postDelayed(timeout, TIMEOUT_MS)

        try {
            db.collection(COLLECTION)
                .whereEqualTo("level", level)          // satu filter saja -> tidak perlu composite index
                .get()
                .addOnSuccessListener { snap ->
                    main.removeCallbacks(timeout)
                    val list = snap.documents
                        .filter { it.getBoolean("active") != false }
                        .mapNotNull { d ->
                            val q = parseQuestion(
                                question = d.getString("question"),
                                options = d.get("options") as? List<*>,
                                correctIndex = d.getLong("correctIndex")?.toInt(),
                                hint = d.getString("hint"),
                                explanation = d.getString("explanation")
                            )
                            q?.let { (d.getLong("order") ?: 0L) to it }
                        }
                        .sortedBy { it.first }
                        .map { it.second }

                    if (list.isNotEmpty()) {
                        writeCache(app, level, list)     // simpan walau layar sudah memakai cadangan
                        finish(QuizResult(list, QuizSource.SERVER))
                    } else {
                        fallbackLocal(QuizReason.EMPTY)  // koleksi kosong / belum di-seed
                    }
                }
                .addOnFailureListener { e ->
                    main.removeCallbacks(timeout)
                    fallbackLocal(QuizReason.ERROR, e.message.orEmpty())
                }
        } catch (e: Exception) {
            main.removeCallbacks(timeout)
            fallbackLocal(QuizReason.ERROR, e.message.orEmpty())
        }
    }

    // ------------------------------------------------------------------ validasi

    private fun parseQuestion(
        question: String?,
        options: List<*>?,
        correctIndex: Int?,
        hint: String?,
        explanation: String?
    ): QuizQuestion? {
        val opts = options?.mapNotNull { it?.toString() }?.filter { it.isNotBlank() } ?: return null
        if (question.isNullOrBlank()) return null
        if (opts.size !in 2..4) return null              // layar Tantangan menyediakan maksimal 4 pilihan
        if (correctIndex == null || correctIndex !in opts.indices) return null
        return QuizQuestion(question, opts, correctIndex, hint.orEmpty(), explanation.orEmpty())
    }

    // ------------------------------------------------------------------ cache lokal

    private fun writeCache(ctx: Context, level: Int, list: List<QuizQuestion>) {
        val arr = JSONArray()
        list.forEach { q ->
            arr.put(JSONObject().apply {
                put("question", q.question)
                put("options", JSONArray(q.options))
                put("correctIndex", q.correctIndex)
                put("hint", q.hint)
                put("explanation", q.explanation)
            })
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("level_$level", arr.toString()).apply()
    }

    private fun readCache(ctx: Context, level: Int): List<QuizQuestion> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("level_$level", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun fromJson(o: JSONObject): QuizQuestion? {
        val oa = o.optJSONArray("options") ?: return null
        return parseQuestion(
            question = o.optString("question"),
            options = (0 until oa.length()).map { oa.optString(it) },
            correctIndex = if (o.has("correctIndex")) o.optInt("correctIndex") else null,
            hint = o.optString("hint"),
            explanation = o.optString("explanation")
        )
    }

    // ------------------------------------------------------------------ cadangan di APK + seeder

    private fun readSeedJson(ctx: Context): JSONArray? = try {
        val text = ctx.assets.open(SEED_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        JSONObject(text).optJSONArray("questions")
    } catch (e: Exception) {
        null
    }

    private fun readSeedAsset(ctx: Context, level: Int): List<QuizQuestion> {
        val arr = readSeedJson(ctx) ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { arr.optJSONObject(it) }
            .filter { it.optInt("level") == level }
            .sortedBy { it.optInt("order") }
            .mapNotNull(::fromJson)
    }

    /**
     * Mengisi database dari assets/quiz_seed.json (id dokumen tetap, jadi aman dijalankan berulang).
     * Hanya akun admin yang lolos Firestore Rules; akun lain akan mendapat "PERMISSION_DENIED".
     */
    fun seedFromAssets(ctx: Context, onDone: (Boolean, String) -> Unit) {
        val arr = readSeedJson(ctx.applicationContext)
        if (arr == null || arr.length() == 0) {
            onDone(false, "Berkas $SEED_ASSET tidak ditemukan di assets")
            return
        }
        val batch = db.batch()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val level = o.optInt("level")
            val order = o.optInt("order")
            val oa = o.optJSONArray("options") ?: continue
            val data = hashMapOf<String, Any>(
                "level" to level,
                "order" to order,
                "active" to true,
                "question" to o.optString("question"),
                "options" to (0 until oa.length()).map { oa.optString(it) },
                "correctIndex" to o.optInt("correctIndex"),
                "hint" to o.optString("hint"),
                "explanation" to o.optString("explanation"),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection(COLLECTION).document("L${level}_%02d".format(order)), data)
        }
        batch.commit()
            .addOnSuccessListener { onDone(true, "${arr.length()} soal berhasil dikirim ke database") }
            .addOnFailureListener { onDone(false, it.message ?: "Gagal menulis ke database") }
    }
}
