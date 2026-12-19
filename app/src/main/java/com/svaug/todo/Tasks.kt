package com.svaug.todo

import org.json.JSONArray
import org.json.JSONObject

/** La liste principale, toujours là. */
const val DAY = "Du jour"

/** La liste du travail : elle existe toujours, mais l'écran ne la montre que si on l'ouvre. */
const val PRO = "Pro"

data class Task(val id: String, val list: String, val text: String, val done: Boolean = false)

/** Tout le contenu de l'appli : les listes spécifiques (sans « Du jour » ni « Pro ») et les tâches. */
data class State(val lists: List<String> = emptyList(), val tasks: List<Task> = emptyList()) {

    /** « du jour » et « Du jour » désignent la même liste. Rend null si la liste n'existe pas. */
    fun find(name: String) = (listOf(DAY, PRO) + lists).find { it.equals(name.trim(), ignoreCase = true) }

    fun toJson(): JSONObject = JSONObject()
        .put("lists", JSONArray(lists))
        .put("tasks", JSONArray().also { a ->
            tasks.forEach { a.put(JSONObject().put("id", it.id).put("list", it.list).put("text", it.text).put("done", it.done)) }
        })

    /**
     * Applique une modification et rend le nouvel état. Les modifications (« ops ») sont de petits messages JSON, les
     * mêmes que ceux envoyés au Google Sheet : le script google/Code.gs suit exactement les mêmes règles.
     */
    fun apply(op: JSONObject): State {
        val id = op.optString("id")
        val list = op.optString("list")
        return when (op.getString("op")) {
            "add" -> {
                if (tasks.any { it.id == id }) return this
                val with = addList(list)
                val task = Task(id, with.find(list) ?: DAY, op.getString("text"), op.optBoolean("done"))
                // « before » : se placer juste avant cette tâche (sert à annuler une suppression)
                val at = tasks.indexOfFirst { it.id == op.optString("before") }
                with.copy(tasks = tasks.toMutableList().apply { add(if (at >= 0) at else size, task) })
            }
            "set" -> {
                val with = if (op.has("list")) addList(list) else this
                with.copy(tasks = tasks.map { t ->
                    if (t.id != id) t else t.copy(
                        text = op.optString("text", t.text),
                        done = op.optBoolean("done", t.done),
                        list = if (op.has("list")) with.find(list) ?: DAY else t.list,
                    )
                })
            }
            "del" -> copy(tasks = tasks.filterNot { it.id == id })
            "addList" -> addList(list)
            "renameList" -> {
                val to = op.getString("to")
                fun new(name: String) = if (name.equals(list, true)) to else name
                State(lists.map(::new), tasks.map { it.copy(list = new(it.list)) })
            }
            "delList" -> State(lists.filterNot { it.equals(list, true) }, tasks.filterNot { it.list.equals(list, true) })
            else -> this
        }
    }

    private fun addList(name: String) = if (name.isBlank() || find(name) != null) this else copy(lists = lists + name.trim())

    companion object {
        fun fromJson(o: JSONObject): State {
            val lists = o.getJSONArray("lists")
            val tasks = o.getJSONArray("tasks")
            return State(
                (0 until lists.length()).map { lists.getString(it) },
                (0 until tasks.length()).map { i ->
                    val t = tasks.getJSONObject(i)
                    Task(t.getString("id"), t.getString("list"), t.getString("text"), t.optBoolean("done"))
                },
            )
        }
    }
}

/** Des règles toutes simples, sans rien d'Android dedans : c'est ce qui permet de les tester (TasksTest.kt). */
object Tasks {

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

    /**
     * Prépare l'annulation d'une suppression : les ops qui remettent chaque tâche à sa place.
     * `before` est la liste complète d'avant ; chaque tâche reçoit un nouvel identifiant, donné par `newId`
     * (sinon l'écran se souviendrait que la ligne avait été glissée hors de vue).
     */
    fun undo(before: List<Task>, removed: Set<String>, newId: () -> String): List<JSONObject> {
        val ids = removed.associateWith { newId() }
        // De la dernière à la première : la tâche suivante est ainsi toujours déjà en place
        return before.indices.reversed().filter { before[it].id in removed }.map { i ->
            val t = before[i]
            val next = before.getOrNull(i + 1)?.id
            JSONObject().put("op", "add").put("id", ids[t.id]).put("list", t.list).put("text", t.text).put("done", t.done)
                .put("before", next?.let { ids[it] ?: it } ?: "")
        }
    }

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
