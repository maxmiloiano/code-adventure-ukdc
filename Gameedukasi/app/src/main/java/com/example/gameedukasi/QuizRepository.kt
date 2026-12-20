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
    val detail: String = "",
    val set: Int = 1,          // nomor set soal yang dipakai (1, 2, 3, ...)
    val totalSets: Int = 1     // jumlah set soal yang tersedia untuk level ini
)

/**
 * Sumber soal Tantangan = database Firestore, koleksi "quiz_questions".
 *
 * Dokumen (id contoh "L2_01"):
 *   level: Int (2..6)          order: Int (urutan soal)      active: Boolean (false = disembunyikan)
 *   question: String           options: List<String> (2..4)  correctIndex: Int (0-based)
 *   hint: String               explanation: String
 *   set: Int (1, 2, 3 ...)     kumpulan soal. Tiap Game Over, pemain mendapat set berikutnya (berputar).
 *                              Dokumen tanpa field "set" dianggap set 1.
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

    private class Entry(val set: Int, val order: Int, val q: QuizQuestion)

    private class Picked(val questions: List<QuizQuestion>, val fromPrimary: Boolean, val set: Int, val totalSets: Int)

    /**
     * Memilih satu set soal. [attempt] = berapa kali pemain sudah Game Over di level ini (0 = pertama).
     * Set yang ada di [primary] (server / cache) dipakai lebih dulu; set yang belum ada di sana diambil
     * dari [secondary] (cadangan di APK), jadi pemain tidak pernah kehabisan set walau database belum lengkap.
     */
    private fun pick(primary: List<Entry>, secondary: List<Entry>, attempt: Int): Picked? {
        val p = primary.groupBy { it.set }
        val sc = secondary.groupBy { it.set }
        val sets = (p.keys + sc.keys).toSortedSet().toList()
        if (sets.isEmpty()) return null
        val chosen = sets[Math.floorMod(attempt, sets.size)]
        val fromPrimary = p.containsKey(chosen)
        val list = (p[chosen] ?: sc[chosen] ?: emptyList()).sortedBy { it.order }.map { it.q }
        return Picked(list, fromPrimary, chosen, sets.size)
    }

    private val upgradeTried = mutableSetOf<Int>()

    /** Callback selalu dipanggil tepat satu kali di main thread. */
    fun load(ctx: Context, level: Int, attempt: Int = 0, onResult: (QuizResult) -> Unit) {
        val app = ctx.applicationContext
        var finished = false
        val bundled = readSeedEntries(app, level)

        fun finish(r: QuizResult) {
            if (finished) return
            finished = true
            onResult(r)
        }

        fun fallbackLocal(reason: QuizReason, detail: String = "") {
            val cached = readCache(app, level)
            val pk = pick(cached, bundled, attempt)
            if (pk == null) {
                finish(QuizResult(emptyList(), QuizSource.BUNDLED, reason, detail))
            } else {
                finish(
                    QuizResult(
                        pk.questions,
                        if (pk.fromPrimary) QuizSource.CACHE else QuizSource.BUNDLED,
                        reason, detail, pk.set, pk.totalSets
                    )
                )
            }
        }

        val timeout = Runnable { fallbackLocal(QuizReason.TIMEOUT) }
        main.postDelayed(timeout, TIMEOUT_MS)

        // allowSeed = true: bila koleksi kosong, coba isi otomatis dari assets/quiz_seed.json.
        // Hanya akun admin (email di Firestore Rules) yang berhasil; akun lain ditolak server
        // dan game memakai soal cadangan seperti biasa.
        fun fetch(allowSeed: Boolean) {
            try {
                db.collection(COLLECTION)
                    .whereEqualTo("level", level)          // satu filter saja -> tidak perlu composite index
                    .get()
                    .addOnSuccessListener { snap ->
                        val entries = snap.documents
                            .filter { it.getBoolean("active") != false }
                            .mapNotNull { d ->
                                val q = parseQuestion(
                                    question = d.getString("question"),
                                    options = d.get("options") as? List<*>,
                                    correctIndex = d.getLong("correctIndex")?.toInt(),
                                    hint = d.getString("hint"),
                                    explanation = d.getString("explanation")
                                )
                                q?.let {
                                    Entry(
                                        set = (d.getLong("set") ?: 1L).toInt().coerceAtLeast(1),
                                        order = (d.getLong("order") ?: 0L).toInt(),
                                        q = it
                                    )
                                }
                            }

                        if (entries.isNotEmpty()) {
                            main.removeCallbacks(timeout)
                            writeCache(app, level, entries)     // simpan walau layar sudah memakai cadangan
                            val pk = pick(entries, bundled, attempt)!!
                            finish(
                                QuizResult(
                                    pk.questions,
                                    if (pk.fromPrimary) QuizSource.SERVER else QuizSource.BUNDLED,
                                    QuizReason.NONE, "", pk.set, pk.totalSets
                                )
                            )
                            // Set baru di APK yang belum ada di database -> admin mengirimnya otomatis
                            // (akun lain ditolak Rules, tidak masalah: set cadangan tetap dipakai).
                            val serverMax = entries.maxOf { it.set }
                            val bundledMax = bundled.maxOfOrNull { it.set } ?: 0
                            if (allowSeed && bundledMax > serverMax && upgradeTried.add(level)) {
                                seedItems(app, { it.optInt("level") == level && it.optInt("set", 1) > serverMax }) { _, _ -> }
                            }
                        } else if (allowSeed && !finished) {
                            // koleksi kosong -> isi otomatis, lalu baca ulang dari server
                            seedFromAssets(app) { ok, msg ->
                                if (ok) {
                                    fetch(false)
                                } else {
                                    main.removeCallbacks(timeout)
                                    fallbackLocal(QuizReason.EMPTY, msg)
                                }
                            }
                        } else {
                            main.removeCallbacks(timeout)
                            fallbackLocal(QuizReason.EMPTY)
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
        fetch(true)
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

    private fun writeCache(ctx: Context, level: Int, list: List<Entry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("set", e.set)
                put("order", e.order)
                put("question", e.q.question)
                put("options", JSONArray(e.q.options))
                put("correctIndex", e.q.correctIndex)
                put("hint", e.q.hint)
                put("explanation", e.q.explanation)
            })
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("level_$level", arr.toString()).apply()
    }

    private fun readCache(ctx: Context, level: Int): List<Entry> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("level_$level", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::entryFromJson) }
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

    private fun entryFromJson(o: JSONObject): Entry? {
        val q = fromJson(o) ?: return null
        return Entry(o.optInt("set", 1).coerceAtLeast(1), o.optInt("order", 0), q)
    }

    // ------------------------------------------------------------------ cadangan di APK + seeder

    private fun readSeedJson(ctx: Context): JSONArray? = try {
        val text = ctx.assets.open(SEED_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        JSONObject(text).optJSONArray("questions")
    } catch (e: Exception) {
        null
    }

    private fun readSeedEntries(ctx: Context, level: Int): List<Entry> {
        val arr = readSeedJson(ctx) ?: return emptyList()
        return (0 until arr.length())
            .mapNotNull { arr.optJSONObject(it) }
            .filter { it.optInt("level") == level }
            .mapNotNull(::entryFromJson)
    }

    /**
     * Mengisi database dari assets/quiz_seed.json (id dokumen tetap, jadi aman dijalankan berulang).
     * Hanya akun admin yang lolos Firestore Rules; akun lain akan mendapat "PERMISSION_DENIED".
     */
    fun seedFromAssets(ctx: Context, onDone: (Boolean, String) -> Unit) {
        seedItems(ctx.applicationContext, { true }, onDone)
    }

    /** Menulis soal dari assets yang lolos [filter] ke Firestore. Set 1 memakai id lama (L2_01), set lain L2_S2_01. */
    private fun seedItems(ctx: Context, filter: (JSONObject) -> Boolean, onDone: (Boolean, String) -> Unit) {
        val arr = readSeedJson(ctx)
        if (arr == null || arr.length() == 0) {
            onDone(false, "Berkas $SEED_ASSET tidak ditemukan di assets")
            return
        }
        val batch = db.batch()
        var count = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!filter(o)) continue
            val level = o.optInt("level")
            val order = o.optInt("order")
            val set = o.optInt("set", 1).coerceAtLeast(1)
            val oa = o.optJSONArray("options") ?: continue
            val data = hashMapOf<String, Any>(
                "level" to level,
                "set" to set,
                "order" to order,
                "active" to true,
                "question" to o.optString("question"),
                "options" to (0 until oa.length()).map { oa.optString(it) },
                "correctIndex" to o.optInt("correctIndex"),
                "hint" to o.optString("hint"),
                "explanation" to o.optString("explanation"),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val id = if (set == 1) "L${level}_%02d".format(order) else "L${level}_S${set}_%02d".format(order)
            batch.set(db.collection(COLLECTION).document(id), data)
            count++
        }
        if (count == 0) {
            onDone(true, "Tidak ada soal baru untuk dikirim")
            return
        }
        batch.commit()
            .addOnSuccessListener { onDone(true, "$count soal berhasil dikirim ke database") }
            .addOnFailureListener { onDone(false, it.message ?: "Gagal menulis ke database") }
    }
}
