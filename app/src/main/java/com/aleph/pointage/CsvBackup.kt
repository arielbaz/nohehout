package com.aleph.pointage

import java.time.LocalDate

/**
 * Export et import CSV des pointages (séparateur « ; », encodage UTF-8 avec BOM).
 * Colonnes : date ; seder (1 ou 2) ; arrivée HH:MM ; départ HH:MM ; retard en minutes ; note.
 * Règles d'import : une case vide est remplie sans rien demander ; un conflit
 * (heure déjà saisie, différente du fichier) est tranché par l'utilisateur.
 */
object CsvBackup {

    class Row(val date: LocalDate, val index: Int, val arrival: Int?, val departure: Int?, val note: String = "")

    class Conflict(val date: LocalDate, val index: Int, val field: String, val current: Int, val incoming: Int) {
        /** false = garder la valeur actuelle (par défaut), true = prendre celle du fichier. */
        var useNew = false
    }

    class Plan(val rows: List<Row>, val skipped: Int, val conflicts: List<Conflict>)

    private const val HEADER = "date;seder;arrivee;depart;retard_min;note"

    /** Texte CSV et nombre de lignes exportées. */
    fun export(): Pair<String, Int> {
        val sb = StringBuilder("﻿").append(HEADER).append('\n')
        var count = 0
        val settings = DataStore.settings()
        DataStore.allDays().toSortedMap().forEach { (date, day) ->
            for (i in 0..1) {
                val r = day.session(i)
                if (r.arrival == null && r.departure == null) continue
                sb.append(date).append(';').append(i + 1).append(';')
                    .append(r.arrival?.let { DataStore.formatTime(it) } ?: "").append(';')
                    .append(r.departure?.let { DataStore.formatTime(it) } ?: "").append(';')
                    .append(if (r.arrival != null) DataStore.sessionLate(r, i, settings) else "").append(';')
                    .append(day.note.replace(';', ',').replace('\n', ' ')).append('\n')
                count++
            }
        }
        return sb.toString() to count
    }

    private fun parseTime(s: String): Int? {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").find(s.trim()) ?: return null
        val v = m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
        return if (v in 0..1439) v else null
    }

    fun parse(text: String): Pair<List<Row>, Int> {
        val rows = mutableListOf<Row>()
        var skipped = 0
        text.removePrefix("﻿").lines().forEachIndexed { idx, line ->
            if (line.isBlank()) return@forEachIndexed
            if (idx == 0 && line.trim().startsWith("date", ignoreCase = true)) return@forEachIndexed
            val f = if (line.contains(';')) line.split(';') else line.split(',')
            val date = runCatching { LocalDate.parse(f.getOrElse(0) { "" }.trim()) }.getOrNull()
            val index = when (f.getOrElse(1) { "" }.trim()) { "1" -> 0; "2" -> 1; else -> -1 }
            val a = parseTime(f.getOrElse(2) { "" })
            val d = parseTime(f.getOrElse(3) { "" })
            val note = f.getOrElse(5) { "" }.trim()
            if (date == null || index < 0 || (a == null && d == null)) {
                skipped++
            } else {
                rows.add(Row(date, index, a, d, note))
            }
        }
        return rows to skipped
    }

    fun plan(text: String): Plan {
        val (rows, skipped) = parse(text)
        val conflicts = mutableListOf<Conflict>()
        rows.forEach { row ->
            val cur = DataStore.loadDay(row.date).session(row.index)
            if (row.arrival != null && cur.arrival != null && cur.arrival != row.arrival) {
                conflicts.add(Conflict(row.date, row.index, "a", cur.arrival, row.arrival))
            }
            if (row.departure != null && cur.departure != null && cur.departure != row.departure) {
                conflicts.add(Conflict(row.date, row.index, "d", cur.departure, row.departure))
            }
        }
        return Plan(rows, skipped, conflicts)
    }

    /**
     * Écrit l'import. replaceAll = true : tout écraser ; false : tout garder ;
     * null : suivre le choix fait pour chaque conflit.
     */
    fun apply(plan: Plan, replaceAll: Boolean?): Int {
        val settings = DataStore.settings()
        val conflictAt = plan.conflicts.associateBy { Triple(it.date, it.index, it.field) }
        val working = linkedMapOf<LocalDate, DayRecord>()
        fun takeNew(row: Row, field: String, current: Int?, incoming: Int?): Int? {
            if (incoming == null) return current
            if (current == null) return incoming
            if (current == incoming) return current
            val c = conflictAt[Triple(row.date, row.index, field)]
            val useNew = replaceAll ?: (c?.useNew == true)
            return if (useNew) incoming else current
        }
        plan.rows.forEach { row ->
            val day = working[row.date] ?: DataStore.loadDay(row.date)
            val rec = day.session(row.index)
            val arrival = takeNew(row, "a", rec.arrival, row.arrival)
            val departure = takeNew(row, "d", rec.departure, row.departure)
            val updated = rec.copy(arrival = arrival, departure = departure)
            val late = if (arrival != null) DataStore.sessionLate(updated, row.index, settings) else null
            val note = if (row.note.isNotBlank()) row.note else day.note
            working[row.date] = day.withSession(row.index, updated.copy(late = late)).withNote(note)
        }
        working.forEach { (date, day) -> DataStore.saveDay(date, day) }
        return plan.rows.size
    }
}
