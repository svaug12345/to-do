package com.svaug.todo

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * La synchronisation avec le Google Sheet (celui que Claude lit et complète).
 * Le téléphone envoie ses modifications, le script Google les applique et renvoie tout le contenu.
 * WorkManager s'occupe du reste : attendre le réseau, réessayer, travailler appli fermée.
 */
object Sync {
    /** Une adresse de script Google déployé. Sert aussi à la reconnaître quand on la partage vers l'appli. */
    private val address = Regex("""https://script\.google\.com/macros/s/[\w-]+/exec""")

    fun findAddress(text: String) = address.find(text)?.value

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Dans la seconde. Plusieurs modifications rapprochées partent ensemble. */
    fun soon(context: Context) {
        val work = OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).setInitialDelay(800, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.REPLACE, work)
    }

    /** En fond, pour que le widget montre aussi ce que Claude a ajouté. */
    fun everyHalfHour(context: Context) {
        val work = PeriodicWorkRequestBuilder<SyncWorker>(30, TimeUnit.MINUTES).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("sync-reguliere", ExistingPeriodicWorkPolicy.KEEP, work)
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork("sync")
        WorkManager.getInstance(context).cancelUniqueWork("sync-reguliere")
    }

    /** L'échange lui-même : envoie les modifications, rend le contenu du Google Sheet. */
    fun exchange(url: String, ops: List<JSONObject>): State {
        val post = URL(url).openConnection() as HttpURLConnection
        post.connectTimeout = 15000
        post.readTimeout = 30000
        // Google répond par « va chercher la réponse à cette autre adresse » : on la suit nous-mêmes, en lecture
        post.instanceFollowRedirects = false
        post.requestMethod = "POST"
        post.doOutput = true
        post.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        val body = try {
            post.outputStream.use { it.write(JSONObject().put("ops", JSONArray(ops)).toString().toByteArray()) }
            val next = post.getHeaderField("Location")
            if (post.responseCode in 300..399 && next != null) {
                val get = URL(next).openConnection() as HttpURLConnection
                get.connectTimeout = 15000
                get.readTimeout = 30000
                try { get.inputStream.bufferedReader().use { it.readText() } } finally { get.disconnect() }
            } else post.inputStream.bufferedReader().use { it.readText() }
        } finally {
            post.disconnect()
        }
        val answer = JSONObject(body)   // une page web au lieu de JSON (accès refusé) provoque une erreur ici
        check(answer.optBoolean("ok")) { answer.optString("error") }
        return State.fromJson(answer)
    }

    // Un seul échange à la fois, sinon deux réponses pourraient se croiser
    private val one = Mutex()

    suspend fun run(model: Model): Boolean = one.withLock {
        val (url, sent) = withContext(Dispatchers.Main) { model.url to model.pending }
        if (url == null) return true
        try {
            val server = withContext(Dispatchers.IO) { exchange(url, sent) }
            withContext(Dispatchers.Main) {
                val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                if (model.url == url) model.synced(server, sent.size, "Synchronisé à $time.")
            }
            true
        } catch (e: IOException) {
            withContext(Dispatchers.Main) { model.syncMessage = "Google ne répond pas. Nouvel essai automatique ; tes tâches sont gardées ici." }
            false
        } catch (e: org.json.JSONException) {
            withContext(Dispatchers.Main) { model.syncMessage = "Accès refusé par Google. Le script doit être déployé avec l'accès « Tout le monde »." }
            true   // réessayer n'y changerait rien
        } catch (e: IllegalStateException) {
            withContext(Dispatchers.Main) { model.syncMessage = "Le script Google a signalé une erreur : ${e.message}" }
            true
        }
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ok = Sync.run((applicationContext as App).model)
        return if (ok || runAttemptCount >= 5) Result.success() else Result.retry()
    }
}
