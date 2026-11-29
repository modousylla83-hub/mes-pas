package com.chifahi.mespas

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Garde les pas dans le téléphone : pour chaque jour, 24 cases (une par heure).
 */
class StepStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("mes_pas", Context.MODE_PRIVATE)

    // ---------- Réglages ----------
    var goal: Int
        get() = prefs.getInt("goal", 10000)
        set(v) = prefs.edit().putInt("goal", v).apply()

    var heightCm: Int
        get() = prefs.getInt("height", 175)
        set(v) = prefs.edit().putInt("height", v).apply()

    var weightKg: Int
        get() = prefs.getInt("weight", 75)
        set(v) = prefs.edit().putInt("weight", v).apply()

    /** Longueur d'un pas en mètres, calculée avec la taille. */
    val strideM: Double get() = heightCm * 0.415 / 100.0

    fun km(steps: Int): Double = steps * strideM / 1000.0
    fun kcal(steps: Int): Int = (steps * weightKg * 0.0005).toInt()
    fun minutes(steps: Int): Int = steps / 100

    // ---------- Données ----------
    @Synchronized
    private fun loadDays(): JSONObject =
        try { JSONObject(prefs.getString("days", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    @Synchronized
    private fun saveDays(o: JSONObject) {
        prefs.edit().putString("days", o.toString()).apply()
    }

    @Synchronized
    fun hours(date: LocalDate): IntArray {
        val arr = loadDays().optJSONArray(date.toString()) ?: return IntArray(24)
        return IntArray(24) { arr.optInt(it, 0) }
    }

    fun total(date: LocalDate): Int = hours(date).sum()

    /** Pas de nuit : de 22 h à 6 h (0 h-6 h et 22 h-24 h du même jour). */
    fun night(date: LocalDate): Int {
        val h = hours(date)
        return (0..5).sumOf { h[it] } + h[22] + h[23]
    }

    @Synchronized
    fun allDates(): List<LocalDate> {
        val o = loadDays()
        val list = mutableListOf<LocalDate>()
        val it = o.keys()
        while (it.hasNext()) {
            try { list.add(LocalDate.parse(it.next())) } catch (_: Exception) {}
        }
        return list.sorted()
    }

    /**
     * Reçoit la valeur du capteur (pas depuis le dernier démarrage du téléphone)
     * et ajoute la différence à l'heure en cours.
     */
    @Synchronized
    fun onSensor(raw: Float) {
        val last = prefs.getFloat("lastRaw", -1f)
        prefs.edit().putFloat("lastRaw", raw).apply()
        if (last < 0f) return // première lecture : on prend juste le point de départ
        var delta = raw - last
        if (delta < 0f) delta = raw // le téléphone a redémarré : compteur remis à 0
        if (delta <= 0f) return
        addSteps(LocalDateTime.now(), delta.toInt())
    }

    @Synchronized
    fun addSteps(at: LocalDateTime, n: Int) {
        val o = loadDays()
        val key = at.toLocalDate().toString()
        val arr = o.optJSONArray(key) ?: JSONArray().apply { repeat(24) { put(0) } }
        arr.put(at.hour, arr.optInt(at.hour, 0) + n)
        o.put(key, arr)
        saveDays(o)
    }

    // ---------- Statistiques ----------
    fun best(): Pair<LocalDate, Int>? =
        allDates().map { it to total(it) }.maxByOrNull { it.second }?.takeIf { it.second > 0 }

    fun average(days: Int): Int {
        val today = LocalDate.now()
        val first = allDates().firstOrNull() ?: return 0
        var sum = 0
        var count = 0
        for (i in 0 until days) {
            val d = today.minusDays(i.toLong())
            if (d.isBefore(first)) break
            sum += total(d); count++
        }
        return if (count == 0) 0 else sum / count
    }

    fun weekTotal(): Int {
        val today = LocalDate.now()
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        var sum = 0
        var d = monday
        while (!d.isAfter(today)) { sum += total(d); d = d.plusDays(1) }
        return sum
    }

    /** Nombre de jours de suite où l'objectif est atteint (sans compter aujourd'hui s'il n'est pas fini). */
    fun streak(): Int {
        var d = LocalDate.now()
        if (total(d) < goal) d = d.minusDays(1)
        var n = 0
        while (total(d) >= goal && n < 3650) { n++; d = d.minusDays(1) }
        return n
    }

    // ---------- Sauvegarde (fichier CSV = tableau texte) ----------
    fun toCsv(): String {
        val sb = StringBuilder("date,total")
        for (h in 0..23) sb.append(",h").append(String.format("%02d", h))
        sb.append('\n')
        for (d in allDates()) {
            val h = hours(d)
            sb.append(d).append(',').append(h.sum())
            h.forEach { sb.append(',').append(it) }
            sb.append('\n')
        }
        return sb.toString()
    }

    /** Remet les données d'une sauvegarde. Garde la plus grande valeur pour chaque heure. */
    @Synchronized
    fun importCsv(text: String): Int {
        val o = loadDays()
        var n = 0
        text.lineSequence().drop(1).forEach { line ->
            val p = line.trim().split(',')
            if (p.size < 26) return@forEach
            val date = try { LocalDate.parse(p[0]) } catch (e: Exception) { return@forEach }
            val old = o.optJSONArray(date.toString())
            val arr = JSONArray()
            for (h in 0..23) {
                val v = p[2 + h].toIntOrNull() ?: 0
                arr.put(maxOf(v, old?.optInt(h, 0) ?: 0))
            }
            o.put(date.toString(), arr)
            n++
        }
        saveDays(o)
        return n
    }
}
