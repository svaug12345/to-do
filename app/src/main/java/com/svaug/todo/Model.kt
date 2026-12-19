package com.svaug.todo

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** L'appli elle-même : elle garde le modèle en vie, partagé entre l'écran, le widget et la synchronisation. */
class App : Application() {
    val model by lazy { Model(this) }
}

/**
 * L'état de l'appli. Tout ce qui est « mutableStateOf » est surveillé par Compose :
 * dès que la valeur change, l'écran se redessine tout seul. À modifier depuis le fil principal uniquement.
 */
class Model(private val context: Context) {
    // Petit espace de rangement privé de l'appli, sur le téléphone
    private val prefs = context.getSharedPreferences("todo", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var state by mutableStateOf(load()); private set

    /** La liste affichée. L'appli s'ouvre toujours sur « Du jour ». */
    var current by mutableStateOf(DAY)
        private set

    /** Texte reçu par « Partager », en attente du choix de la liste. */
    var shared by mutableStateOf<String?>(null)
    /** Le « + » du widget demande d'ouvrir directement le clavier. */
    var wantsKeyboard by mutableStateOf(false)

    // --- Google Sheet
    /** Adresse du script Google. C'est une clé d'accès : elle reste sur le téléphone, jamais dans le code. */
    var url by mutableStateOf(prefs.getString("url", null)); private set
    /** Modifications faites ici et pas encore reçues par le Google Sheet (hors réseau, par exemple). */
    var pending: List<JSONObject> = loadPending(); private set
    var syncMessage by mutableStateOf<String?>(null)

    // --- mises à jour (remplis par Updates.kt)
    var newVersion by mutableStateOf<String?>(null)
    var updateMessage by mutableStateOf<String?>(null)

    // ------------------------------------------------ enregistrement

    private fun load(): State {
        val json = prefs.getString("state", null) ?: return State()
        return try {
            State.fromJson(JSONObject(json))
        } catch (e: Exception) {
            // Enregistrement illisible : on en garde une copie plutôt que de l'écraser au prochain ajout
            prefs.edit().putString("state_illisible", json).apply()
            State()
        }
    }

    private fun loadPending(): List<JSONObject> = try {
        val a = JSONArray(prefs.getString("pending", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }
    } catch (e: Exception) { emptyList() }

    private fun save() {
        prefs.edit().putString("state", state.toJson().toString()).putString("pending", JSONArray(pending).toString())
            .putString("url", url).apply()
        if (state.find(current) == null) current = DAY   // la liste affichée a été supprimée ailleurs
        scope.launch { ToDoWidget().updateAll(context) }
    }

    /** Toute modification passe par ici : on l'applique tout de suite, et on la met de côté pour le Google Sheet. */
    private fun act(ops: List<JSONObject>) {
        if (ops.isEmpty()) return
        state = ops.fold(state) { s, op -> s.apply(op) }
        if (url != null) {
            pending = pending + ops
            Sync.soon(context)
        }
        save()
    }

    private fun op(name: String, vararg fields: Pair<String, Any>) =
        JSONObject().put("op", name).also { o -> fields.forEach { (k, v) -> o.put(k, v) } }

    private fun newId() = UUID.randomUUID().toString()

    // ------------------------------------------------ actions

    fun show(list: String) { current = state.find(list) ?: DAY }

    /** Ajoute une tâche par ligne de texte. Rend le nombre de tâches ajoutées. */
    fun add(text: String, list: String): Int {
        val ops = Tasks.parse(text).map { op("add", "id" to newId(), "list" to list, "text" to it) }
        act(ops)
        return ops.size
    }

    fun toggle(id: String) {
        val task = state.tasks.find { it.id == id } ?: return
        act(listOf(op("set", "id" to id, "done" to !task.done)))
    }

    fun uncheckAll(list: String) =
        act(state.tasks.filter { it.list == list && it.done }.map { op("set", "id" to it.id, "done" to false) })

    fun edit(task: Task, text: String, list: String) {
        if (text.isBlank()) return
        // On n'envoie que ce qui a changé, pour ne pas écraser une modification faite entre-temps dans le Google Sheet
        val o = op("set", "id" to task.id)
        if (text.trim() != task.text) o.put("text", text.trim())
        if (list != task.list) o.put("list", list)
        if (o.length() > 2) act(listOf(o))
    }

    /** Supprime des tâches, et rend de quoi annuler. */
    fun remove(ids: Set<String>): List<JSONObject> {
        val undo = Tasks.undo(state.tasks, ids, ::newId)
        if (undo.isNotEmpty()) act(ids.map { op("del", "id" to it) })
        return undo
    }

    fun undo(ops: List<JSONObject>) = act(ops)

    fun addList(name: String) {
        if (name.isBlank()) return
        if (state.find(name) == null) act(listOf(op("addList", "list" to name.trim())))
        show(name)
    }

    fun renameList(list: String, to: String) {
        act(listOf(op("renameList", "list" to list, "to" to to.trim())))
        show(to)
    }

    fun deleteList(list: String) {
        act(listOf(op("delList", "list" to list)))
        current = DAY
    }

    // ------------------------------------------------ Google Sheet

    /** Branche l'appli sur le Google Sheet : tout ce qui est sur le téléphone y est envoyé, et inversement. */
    fun connect(address: String) {
        url = address
        pending = state.lists.map { op("addList", "list" to it) } +
            state.tasks.map { op("add", "id" to it.id, "list" to it.list, "text" to it.text, "done" to it.done) }
        syncMessage = "Connexion en cours…"
        save()
        Sync.soon(context)
        Sync.everyHalfHour(context)
    }

    fun disconnect() {
        url = null
        pending = emptyList()
        syncMessage = null
        save()
        Sync.stop(context)
    }

    /**
     * Réponse du Google Sheet : il fait référence. On y rejoue ce qui a été modifié ici pendant l'échange
     * (tout sauf les `sent` premières modifications, qu'il a déjà prises en compte).
     */
    fun synced(server: State, sent: Int, message: String) {
        pending = pending.drop(sent)
        state = pending.fold(server) { s, op -> s.apply(op) }
        syncMessage = message
        save()
    }
}
