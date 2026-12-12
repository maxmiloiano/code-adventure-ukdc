package com.example.gameedukasi

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/** Satu baris data Leaderboard. */
data class LeaderEntry(
    val uid: String,
    val name: String,
    val points: Int,
    val level: Int
)

/**
 * Menyinkronkan progres game (GamePrefs) dengan Firestore.
 *  - users/{uid}        : data lengkap pemain (privat, hanya pemilik)
 *  - leaderboard/{uid}  : data publik untuk papan peringkat (nama, poin, level) - TANPA email
 */
object ProgressManager {
    private const val PREFS = "GamePrefs"

    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private fun userRef() = auth.currentUser?.uid?.let { db.collection("users").document(it) }

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun displayName(): String {
        val u = auth.currentUser
        val n = u?.displayName
        if (!n.isNullOrBlank()) return n
        return u?.email?.substringBefore("@") ?: "Pemain"
    }

    /** Upload progres lokal ke Firestore (users + leaderboard). onDone(true) jika server menerima. */
    fun syncUp(ctx: Context, onDone: ((Boolean) -> Unit)? = null) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            onDone?.invoke(false)
            return
        }
        val p = prefs(ctx)
        val totalPoints = p.getInt("TOTAL_POINTS", 0)
        val unlocked = p.getInt("UNLOCKED_LEVEL", 1)

        val data = hashMapOf<String, Any>(
            "totalPoints" to totalPoints,
            "unlockedLevel" to unlocked,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        for (level in 1..6) {
            data["level${level}Stars"] = p.getInt("LEVEL_${level}_STARS", 0)
            data["level${level}Points"] = p.getInt("LEVEL_${level}_POINTS", 0)
            data["level${level}DoneAt"] = p.getLong("LEVEL_${level}_DONE_AT", 0L)
        }

        val board = hashMapOf<String, Any>(
            "name" to displayName(),
            "totalPoints" to totalPoints,
            "unlockedLevel" to unlocked,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        // scoreAt = waktu SERVER saat poin pemain terakhir berubah. Dipakai sebagai penentu
        // urutan bila dua pemain berpoin sama: yang lebih dulu mencapai poin itu lebih tinggi.
        val pointsChanged = p.getInt("SYNCED_POINTS", -1) != totalPoints
        if (pointsChanged) board["scoreAt"] = FieldValue.serverTimestamp()

        val batch = db.batch()
        batch.set(db.collection("users").document(uid), data, SetOptions.merge())
        batch.set(db.collection("leaderboard").document(uid), board, SetOptions.merge())
        batch.commit().addOnCompleteListener {
            if (it.isSuccessful) p.edit().putInt("SYNCED_POINTS", totalPoints).apply()
            onDone?.invoke(it.isSuccessful)
        }
    }

    /**
     * Download progres dari Firestore ke GamePrefs (saat login).
     * onDone selalu dipanggil, termasuk saat gagal/offline.
     */
    fun syncDown(ctx: Context, onDone: () -> Unit) {
        val ref = userRef() ?: return onDone()
        ref.get()
            .addOnSuccessListener { snap ->
                val p = prefs(ctx)
                if (snap.exists()) {
                    p.edit().apply {
                        putInt("UNLOCKED_LEVEL", (snap.getLong("unlockedLevel") ?: 1L).toInt().coerceIn(1, 6))
                        putInt("TOTAL_POINTS", (snap.getLong("totalPoints") ?: 0L).toInt())
                        putInt("SYNCED_POINTS", (snap.getLong("totalPoints") ?: 0L).toInt())
                        for (level in 1..6) {
                            putInt("LEVEL_${level}_STARS", (snap.getLong("level${level}Stars") ?: 0L).toInt())
                            putInt("LEVEL_${level}_POINTS", (snap.getLong("level${level}Points") ?: 0L).toInt())
                            putLong("LEVEL_${level}_DONE_AT", snap.getLong("level${level}DoneAt") ?: 0L)
                        }
                        apply()
                    }
                    syncUp(ctx)   // pastikan dokumen leaderboard ikut terisi
                } else {
                    // Dokumen belum ada: mulai dari nol dan buat dokumennya
                    p.edit().apply {
                        putInt("UNLOCKED_LEVEL", 1)
                        putInt("TOTAL_POINTS", 0)
                        putInt("SYNCED_POINTS", -1)
                        for (level in 1..6) {
                            putInt("LEVEL_${level}_STARS", 0)
                            putInt("LEVEL_${level}_POINTS", 0)
                            putLong("LEVEL_${level}_DONE_AT", 0L)
                        }
                        apply()
                    }
                    val user = auth.currentUser
                    ref.set(
                        hashMapOf<String, Any>(
                            "name" to (user?.displayName ?: ""),
                            "email" to (user?.email ?: ""),
                            "createdAt" to FieldValue.serverTimestamp()
                        ),
                        SetOptions.merge()
                    )
                    syncUp(ctx)
                }
                onDone()
            }
            .addOnFailureListener { onDone() }
    }

    /**
     * Ambil 10 pemain teratas: poin tertinggi dulu; bila poin sama, yang lebih dulu mencapainya
     * (scoreAt paling awal) di atas. Butuh indeks gabungan (totalPoints turun, scoreAt naik).
     */
    fun fetchLeaderboard(onResult: (List<LeaderEntry>?) -> Unit) {
        db.collection("leaderboard")
            .orderBy("totalPoints", Query.Direction.DESCENDING)
            .orderBy("scoreAt", Query.Direction.ASCENDING)
            .limit(10)
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents.map { d ->
                    LeaderEntry(
                        uid = d.id,
                        name = d.getString("name") ?: "Pemain",
                        points = (d.getLong("totalPoints") ?: 0L).toInt(),
                        level = (d.getLong("unlockedLevel") ?: 1L).toInt()
                    )
                }
                onResult(list)
            }
            .addOnFailureListener { onResult(null) }
    }

    /**
     * Peringkat pemain = jumlah pemain berpoin lebih besar
     * + jumlah pemain berpoin sama yang lebih dulu mencapainya + 1. onResult(null) jika gagal.
     */
    fun fetchMyRank(myPoints: Int, onResult: (Int?) -> Unit) {
        val uid = auth.currentUser?.uid
        if (uid == null) { onResult(null); return }
        val board = db.collection("leaderboard")

        board.whereGreaterThan("totalPoints", myPoints)
            .count()
            .get(AggregateSource.SERVER)
            .addOnSuccessListener { higher ->
                val base = higher.count.toInt() + 1
                board.document(uid).get()
                    .addOnSuccessListener { me ->
                        val myTime = me.getTimestamp("scoreAt")
                        if (myTime == null) {
                            onResult(base)
                        } else {
                            board.whereEqualTo("totalPoints", myPoints)
                                .whereLessThan("scoreAt", myTime)
                                .count()
                                .get(AggregateSource.SERVER)
                                .addOnSuccessListener { earlier -> onResult(base + earlier.count.toInt()) }
                                .addOnFailureListener { onResult(base) }
                        }
                    }
                    .addOnFailureListener { onResult(base) }
            }
            .addOnFailureListener { onResult(null) }
    }
}
