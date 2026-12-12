package com.example.gameedukasi

import android.os.SystemClock

/**
 * Menyimpan status nyawa yang dipakai bersama oleh MapActivity, MateriActivity dan TantanganActivity,
 * sehingga nyawa tetap berkurang dan tampil walaupun pemain pindah layar saat misi.
 */
object LifeManager {
    const val MAX_LIVES = 4

    var intervalMs = 85_000L      // lama tiap nyawa sampai habis
        private set
    var elapsedMs = 0L
        private set
    var running = false
    private var lastRealtime = 0L

    val totalMs get() = intervalMs * MAX_LIVES
    val remainingMs get() = (totalMs - elapsedMs).coerceAtLeast(0L)
    val exhausted get() = elapsedMs >= totalMs
    val livesLeft get() = (((remainingMs) + intervalMs - 1) / intervalMs).toInt()

    fun start(interval: Long) {
        intervalMs = interval
        elapsedMs = 0L
        lastRealtime = SystemClock.elapsedRealtime()
        running = true
    }

    /** Lanjutkan jam nyawa (tidak berbuat apa-apa kalau sudah berjalan). */
    fun resumeClock() {
        if (!running) {
            running = true
            lastRealtime = SystemClock.elapsedRealtime()
        }
    }

    /** Hentikan jam nyawa setelah menghitung waktu terakhir. */
    fun pauseClock() {
        tick()
        running = false
    }

    /** Tambahkan waktu yang berlalu sejak tick terakhir. Mengembalikan true bila nyawa habis. */
    fun tick(): Boolean {
        if (!running) return exhausted
        val now = SystemClock.elapsedRealtime()
        val delta = (now - lastRealtime).coerceAtLeast(0L)
        lastRealtime = now
        elapsedMs = (elapsedMs + delta).coerceAtMost(totalMs)
        return exhausted
    }

    /** Warna isi hati ke-[index] (0..3): 1 = merah penuh, 0 = putih. */
    fun heartFraction(index: Int): Float =
        (remainingMs.toFloat() / intervalMs - index).coerceIn(0f, 1f)
}