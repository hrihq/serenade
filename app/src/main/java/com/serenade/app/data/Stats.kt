package com.serenade.app.data

import java.util.Calendar

/** Periode recap. */
enum class RecapPeriod { MONTH, YEAR, ALL }

/**
 * Statistik dari log pemutaran: artis/lagu teratas, total menit,
 * aktivitas bulanan — untuk beranda personal dan layar recap.
 */
object Stats {

    fun filter(events: List<PlayEvent>, period: RecapPeriod, now: Long = System.currentTimeMillis()): List<PlayEvent> {
        if (period == RecapPeriod.ALL) return events
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        if (period == RecapPeriod.YEAR) {
            cal.set(Calendar.MONTH, 0)
            cal.set(Calendar.DAY_OF_MONTH, 1)
        } else {
            cal.set(Calendar.DAY_OF_MONTH, 1)
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        return events.filter { it.atMs >= start }
    }

    /** Artis teratas: (nama, jumlah putar), urut menurun. */
    fun topArtists(events: List<PlayEvent>, limit: Int = 5): List<Pair<String, Int>> =
        events.groupingBy { it.song.artist.ifBlank { "Unknown" } }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }

    /** Lagu teratas: (lagu, jumlah putar), urut menurun. */
    fun topSongs(events: List<PlayEvent>, limit: Int = 5): List<Pair<Song, Int>> {
        val counts = HashMap<String, Int>()
        val songs = HashMap<String, Song>()
        for (e in events) {
            counts[e.song.videoId] = (counts[e.song.videoId] ?: 0) + 1
            songs[e.song.videoId] = e.song
        }
        return counts.entries.sortedByDescending { it.value }
            .take(limit)
            .mapNotNull { (id, n) -> songs[id]?.let { it to n } }
    }

    fun totalPlays(events: List<PlayEvent>): Int = events.size

    /** Perkiraan menit didengar (dari durasi lagu yang diputar). */
    fun totalMinutes(events: List<PlayEvent>): Int =
        (events.sumOf { it.song.durationSec.toLong() } / 60).toInt()

    /** Menit didengar REAL dari akumulasi waktu player (LibraryStore). */
    fun realMinutes(totalMs: Long, months: Map<String, Long>, period: RecapPeriod, now: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val year = cal.get(Calendar.YEAR)
        val ms = when (period) {
            RecapPeriod.ALL -> totalMs
            RecapPeriod.YEAR -> months.filterKeys { it.startsWith("$year-") }.values.sum()
            RecapPeriod.MONTH -> months["$year-${(cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"] ?: 0L
        }
        return (ms / 60_000).toInt()
    }

    fun uniqueArtists(events: List<PlayEvent>): Int =
        events.map { it.song.artist.ifBlank { "Unknown" } }.distinct().size

    /** Jumlah putar per bulan (index 0 = Januari) untuk tahun tertentu. */
    fun monthly(events: List<PlayEvent>, year: Int): IntArray {
        val out = IntArray(12)
        val cal = Calendar.getInstance()
        for (e in events) {
            cal.timeInMillis = e.atMs
            if (cal.get(Calendar.YEAR) == year) out[cal.get(Calendar.MONTH)]++
        }
        return out
    }

    fun currentYear(): Int = Calendar.getInstance().get(Calendar.YEAR)

    /** Bulan dengan pemutaran terbanyak (index 0-11, -1 bila kosong). */
    fun mostActiveMonth(months: IntArray): Int {
        var best = -1
        var bestN = 0
        for (i in months.indices) if (months[i] > bestN) { bestN = months[i]; best = i }
        return best
    }
}