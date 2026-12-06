package com.venice.predictor

import kotlin.math.pow

enum class Game(val id: String, val label: String) {
    APPLE("apple", "تفاحة الحظ"),
    CRYSTAL("crystal", "كريستال")
}

data class Prediction(val main: String, val note: String, val confidence: Int)

object Predictor {

    private val apple = Array(5) { ArrayDeque<Int>() }
    private val crystal = ArrayDeque<Int>()
    private val seen = HashSet<String>()
    private var crystalStreak = 0
    private var lastCrystalPick = -1

    fun count(g: Game): Int =
        if (g == Game.APPLE) apple.sumOf { it.size } else crystal.size / 9

    fun feed(g: Game, raw: String) {
        if (raw.isBlank() || seen.contains(raw)) return
        seen.add(raw)
        if (seen.size > 4000) seen.clear()

        if (g == Game.APPLE) {
            val rows = raw.split('|')
            if (rows.size != 5) return
            rows.forEachIndexed { i, r ->
                val bad = r.indexOf('X')
                if (bad >= 0) {
                    apple[i].addFirst(bad)
                    if (apple[i].size > 100) apple[i].removeLast()
                }
            }
        } else {
            val syms = raw.replace("|", "").mapNotNull { it.digitToIntOrNull() }
            if (syms.size < 9) return
            syms.take(9).forEach { crystal.addFirst(it) }
            while (crystal.size > 400) crystal.removeLast()
            if (lastCrystalPick >= 0) {
                crystalStreak = if (syms.take(9).contains(lastCrystalPick)) 0 else crystalStreak + 1
            }
        }
    }

    fun next(g: Game): Prediction = if (g == Game.APPLE) appleNext() else crystalNext()

    private fun appleNext(): Prediction {
        val rows = (0 until 5).map { r ->
            val h = apple[r]
            val score = DoubleArray(5)
            h.forEachIndexed { i, c -> score[c] += 0.94.pow(i.toDouble()) }
            var best = 0
            for (c in 1..4) if (score[c] < score[best]) best = c
            val tot = score.sum() + 2.5
            val conf = (((tot - score[best]) / tot) * 100).toInt().coerceIn(40, 90)
            best + 1 to conf
        }
        val avgConf = rows.map { it.second }.average().toInt()
        val main = rows.mapIndexed { i, p -> "صف ${i + 1}: ${p.first}" }.joinToString("  ·  ")
        val stop = if (avgConf >= 65) "كمّل لحد الصف 4" else "اطلع بعد الصف 2 أو 3"
        return Prediction(main, "$stop  |  العينات: ${count(Game.APPLE)}", avgConf)
    }

    private fun crystalNext(): Prediction {
        val score = DoubleArray(9) { 0.0 }
        crystal.forEachIndexed { i, s ->
            if (s in 0..8) score[s] += 0.96.pow(i.toDouble())
        }
        val last = crystal.firstOrNull() ?: -1
        for (s in 0..8) if (s == last) score[s] += 0.8
        val ranked = (0..8).sortedBy { score[it] }
        val picks = ranked.take(3)
        lastCrystalPick = picks[0]

        val tot = score.sum() + 9.0
        val conf = (((tot - score[picks[0]]) / tot) * 100).toInt().coerceIn(35, 88)
        val bet = when {
            crystalStreak >= 5 -> "x3"
            crystalStreak >= 3 -> "x2"
            else -> "x1"
        }
        return Prediction(
            "الرموز: " + picks.joinToString(" ، ") { (it + 1).toString() },
            "الرهان: $bet  |  خسائر متتالية: $crystalStreak  |  العينات: ${count(Game.CRYSTAL)}",
            conf
        )
    }

    fun reset() {
        apple.forEach { it.clear() }
        crystal.clear()
        seen.clear()
        crystalStreak = 0
        lastCrystalPick = -1
    }
}
