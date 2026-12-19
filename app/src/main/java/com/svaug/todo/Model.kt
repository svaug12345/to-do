package com.svaug.todo

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** L'appli elle-même : elle garde le modèle en vie même quand l'écran est recréé (rotation, par exemple). */
class App : Application() {
    val model by lazy { Model(this) }
}

/**
 * L'état de l'appli. Tout ce qui est « mutableStateOf » est surveillé par Compose :
 * dès que la valeur change, l'écran se redessine tout seul.
 */
class Model(context: Context) {
    // Petit espace de rangement privé de l'appli, sur le téléphone
    private val prefs = context.getSharedPreferences("todo", Context.MODE_PRIVATE)

    var tasks by mutableStateOf(load()); private set

    /** La liste affichée : vrai = Pro, faux = Perso. Retenue d'une ouverture à l'autre. */
    var pro by mutableStateOf(prefs.getBoolean("pro", false)); private set

    /** Texte reçu par « Partager », en attente du choix Perso / Pro. */
    var shared by mutableStateOf<String?>(null)

    // --- mises à jour (remplis par Updates.kt)
    /** Numéro de la version plus récente trouvée sur GitHub, ou null. */
    var newVersion by mutableStateOf<String?>(null)
    /** Message affiché dans « À propos » après une recherche. */
    var updateState by mutableStateOf<String?>(null)

    private fun load(): List<Task> {
        val json = prefs.getString("tasks", null) ?: return emptyList()
        return try {
            Tasks.fromJson(json)
        } catch (e: Exception) {
            // Enregistrement illisible : on en garde une copie plutôt que de l'écraser au prochain ajout
            prefs.edit().putString("tasks_illisible", json).apply()
            emptyList()
        }
    }

    /** Toute modification passe par ici : on change la liste ET on l'enregistre aussitôt. */
    private fun change(list: List<Task>) {
        tasks = list
        prefs.edit().putString("tasks", Tasks.toJson(list)).apply()
    }

    private fun nextId() = (tasks.maxOfOrNull { it.id } ?: 0L) + 1

    fun show(pro: Boolean) {
        this.pro = pro
        prefs.edit().putBoolean("pro", pro).apply()
    }

    /** Ajoute une tâche par ligne de texte. Rend le nombre de tâches ajoutées. */
    fun add(text: String, pro: Boolean): Int {
        val first = nextId()
        val new = Tasks.parse(text).mapIndexed { i, line -> Task(first + i, line, pro) }
        if (new.isNotEmpty()) change(tasks + new)
        return new.size
    }

    fun toggle(id: Long) = change(tasks.map { if (it.id == id) it.copy(done = !it.done) else it })

    fun edit(id: Long, text: String, pro: Boolean) {
        if (text.isBlank()) return
        change(tasks.map { if (it.id == id) it.copy(text = text.trim(), pro = pro) else it })
    }

    fun remove(ids: Set<Long>): List<Removed> {
        val (list, removed) = Tasks.remove(tasks, ids)
        change(list)
        return removed
    }

    fun restore(removed: List<Removed>) {
        // Nouveaux numéros : sinon l'écran se souviendrait que la ligne avait été glissée hors de vue
        val first = maxOf(nextId(), removed.maxOf { it.task.id } + 1)
        change(Tasks.restore(tasks, removed.mapIndexed { i, r -> r.copy(task = r.task.copy(id = first + i)) }))
    }
}
