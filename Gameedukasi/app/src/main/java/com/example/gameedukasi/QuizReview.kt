package com.example.gameedukasi

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Menyimpan hasil pengerjaan Tantangan terakhir per level di perangkat (soal + jawaban pemain),
 * supaya pemain bisa membuka lagi Pembahasan kapan saja, termasuk saat offline.
 */
object QuizReview {
    private const val PREFS = "QuizReview"

    /** chosen = indeks jawaban yang dipilih pemain, -1 bila waktu habis / tidak dijawab. */
    data class Entry(val question: QuizQuestion, val chosen: Int) {
        val isCorrect get() = chosen == question.correctIndex
    }

    fun save(ctx: Context, level: Int, questions: List<QuizQuestion>, answers: IntArray) {
        val arr = JSONArray()
        questions.forEachIndexed { i, q ->
            arr.put(JSONObject().apply {
                put("question", q.question)
                put("options", JSONArray(q.options))
                put("correctIndex", q.correctIndex)
                put("hint", q.hint)
                put("explanation", q.explanation)
                put("chosen", answers.getOrElse(i) { -1 })
            })
        }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("level_$level", arr.toString()).apply()
    }

    /** null bila belum ada data (mis. level diselesaikan sebelum fitur ini ada). */
    fun load(ctx: Context, level: Int): List<Entry>? {
        val raw = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("level_$level", null) ?: return null
        return try {
            val arr = JSONArray(raw)
            val list = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val oa = o.optJSONArray("options") ?: return@mapNotNull null
                val opts = (0 until oa.length()).map { oa.optString(it) }
                val ci = o.optInt("correctIndex", -1)
                if (opts.size < 2 || ci !in opts.indices) return@mapNotNull null
                Entry(
                    QuizQuestion(
                        o.optString("question"), opts, ci,
                        o.optString("hint"), o.optString("explanation")
                    ),
                    o.optInt("chosen", -1)
                )
            }
            list.ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }

    /** Hapus semua jawaban Tantangan: di HP dan di users/{uid}/quiz_answers (dipakai saat Reset Progress). */
    fun clearAll(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()
        for (level in 2..6) {
            batch.delete(db.collection("users").document(uid).collection("quiz_answers").document("L$level"))
        }
        batch.commit()
    }

    // ------------------------------------------------------------------ database (Firestore)

    private fun answersRef(level: Int) = FirebaseAuth.getInstance().currentUser?.uid?.let { uid ->
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .collection("quiz_answers").document("L$level")
    }

    /**
     * Simpan jawaban pemain ke users/{uid}/quiz_answers/L{level}.
     * Bila sedang offline, Firestore menyimpannya dulu dan mengirim otomatis saat tersambung.
     */
    fun syncUp(level: Int, questions: List<QuizQuestion>, answers: IntArray, correct: Int) {
        val ref = answersRef(level) ?: return
        val items = questions.mapIndexed { i, q ->
            hashMapOf<String, Any>(
                "question" to q.question,
                "options" to q.options,
                "correctIndex" to q.correctIndex,
                "hint" to q.hint,
                "explanation" to q.explanation,
                "chosen" to answers.getOrElse(i) { -1 }
            )
        }
        val data = hashMapOf<String, Any>(
            "level" to level,
            "total" to questions.size,
            "correct" to correct,
            "items" to items,
            "answeredAt" to FieldValue.serverTimestamp()
        )
        ref.set(data)
    }

    /** Ambil jawaban dari database (mis. pemain login di HP lain). null bila tidak ada / gagal. */
    fun fetchRemote(ctx: Context, level: Int, onResult: (List<Entry>?) -> Unit) {
        val ref = answersRef(level)
        if (ref == null) {
            onResult(null)
            return
        }
        ref.get()
            .addOnSuccessListener { doc ->
                val raw = doc.get("items") as? List<*>
                val list = raw?.mapNotNull { any ->
                    val m = any as? Map<*, *> ?: return@mapNotNull null
                    val opts = (m["options"] as? List<*>)?.map { it.toString() } ?: return@mapNotNull null
                    val ci = (m["correctIndex"] as? Number)?.toInt() ?: return@mapNotNull null
                    if (opts.size < 2 || ci !in opts.indices) return@mapNotNull null
                    Entry(
                        QuizQuestion(
                            m["question"]?.toString().orEmpty(), opts, ci,
                            m["hint"]?.toString().orEmpty(),
                            m["explanation"]?.toString().orEmpty()
                        ),
                        (m["chosen"] as? Number)?.toInt() ?: -1
                    )
                }
                if (list.isNullOrEmpty()) {
                    onResult(null)
                } else {
                    save(ctx, level, list.map { it.question }, IntArray(list.size) { list[it].chosen })
                    onResult(list)
                }
            }
            .addOnFailureListener { onResult(null) }
    }
}
