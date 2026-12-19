package com.svaug.todo

import org.json.JSONArray
import org.json.JSONObject

/** Une tâche. `pro` dit dans quelle liste elle se trouve : vrai = Pro, faux = Perso. */
data class Task(val id: Long, val text: String, val pro: Boolean, val done: Boolean = false)

/** Une tâche supprimée, avec sa place dans la liste : c'est ce qui permet le bouton « Annuler ». */
data class Removed(val index: Int, val task: Task)

/**
 * Le rangement des tâches, sans rien d'Android dedans : de simples fonctions qui prennent du texte ou une liste
 * et en rendent une nouvelle. C'est ce qui permet de les tester automatiquement (voir TasksTest.kt).
 */
object Tasks {

    // ------------------------------------------------ enregistrement (format JSON, lisible par un humain)

    fun toJson(tasks: List<Task>): String {
        val array = JSONArray()
        tasks.forEach {
            array.put(JSONObject().put("id", it.id).put("text", it.text).put("pro", it.pro).put("done", it.done))
        }
        return array.toString()
    }

    fun fromJson(json: String): List<Task> {
        val array = JSONArray(json)
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Task(o.getLong("id"), o.getString("text"), o.optBoolean("pro"), o.optBoolean("done"))
        }
    }

    // ------------------------------------------------ texte collé ou partagé → tâches

    // Ce qu'on retire en début de ligne : « - », « • », « 1. », « 2) », « [ ] », « ☐ »…
    private val bullet = Regex("""^\s*(?:[-*•–—]\s+|\d{1,2}[.)]\s+)?(?:\[[ xX]?]\s*|[☐☑✅]\s*)?""")

    /**
     * Découpe un texte en tâches : une par ligne, sans les puces, numéros, cases ni gras.
     * « - Appeler Paul » devient « Appeler Paul ». Dans une liste de plusieurs lignes, les titres (« # … ») sont ignorés.
     */
    fun parse(text: String): List<String> {
        val lines = text.lines().filter { it.isNotBlank() }
        return lines
            .filterNot { lines.size > 1 && it.trimStart().startsWith("#") }
            .map { it.replace(bullet, "").replace("**", "").trim() }
            .filter { it.isNotEmpty() }
    }

    // ------------------------------------------------ suppression et annulation

    /** Retire les tâches choisies ; rend la nouvelle liste et de quoi revenir en arrière. */
    fun remove(tasks: List<Task>, ids: Set<Long>): Pair<List<Task>, List<Removed>> {
        val removed = tasks.mapIndexedNotNull { i, t -> if (t.id in ids) Removed(i, t) else null }
        return tasks.filterNot { it.id in ids } to removed
    }

    /** Remet les tâches supprimées à leur place (ou à la fin si la liste a raccourci entre-temps). */
    fun restore(tasks: List<Task>, removed: List<Removed>): List<Task> {
        val list = tasks.toMutableList()
        removed.sortedBy { it.index }.forEach { list.add(it.index.coerceAtMost(list.size), it.task) }
        return list
    }

    // ------------------------------------------------ numéros de version

    /** Vrai si `latest` est plus récent que `mine`. On compare nombre par nombre : 1.10.0 est après 1.9.0. */
    fun isNewer(latest: String, mine: String): Boolean {
        fun numbers(v: String) = v.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val a = numbers(latest)
        val b = numbers(mine)
        for (i in 0 until maxOf(a.size, b.size)) {
            val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (diff != 0) return diff > 0
        }
        return false
    }
}
