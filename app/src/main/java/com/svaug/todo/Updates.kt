package com.svaug.todo

import android.app.Activity
import android.content.Intent
import android.net.Uri
import java.net.HttpURLConnection
import java.net.URL

/**
 * Les mises à jour, sur le principe de Hue Musique (variante « essai ») : on demande à GITHUB quelle est la dernière
 * version publiée. Si elle est plus récente, un bandeau apparaît en haut de la liste ; « Installer » télécharge le
 * fichier APK avec le navigateur, et il reste à l'ouvrir pour l'installer par-dessus. Les tâches sont conservées.
 *
 * Différence avec Hue : la recherche se fait aussi toute seule, à l'ouverture de l'appli.
 */
object Updates {
    /**
     * La page « dernière version » : GitHub répond par une redirection vers « …/releases/tag/v1.2.0 », où on lit le numéro.
     * (Son API officielle est limitée à 60 questions par heure et par adresse Internet, souvent partagée en 4G.)
     */
    private const val LATEST = "https://github.com/svaug12345/to-do/releases/latest"

    /** Lien fixe : GitHub renvoie toujours vers le fichier de la dernière version. */
    private const val APK = "https://github.com/svaug12345/to-do/releases/latest/download/ToDo.apk"

    /** Recherche automatique : pas plus d'une fois par heure, inutile de déranger GitHub à chaque ouverture. */
    private const val PAUSE = 60 * 60 * 1000L
    private var lastCheck = 0L

    /** À l'ouverture : discret, aucun message si tout va bien ou s'il n'y a pas de réseau. */
    fun checkQuietly(act: Activity, model: Model) {
        if (System.currentTimeMillis() - lastCheck < PAUSE) return
        check(act, model, quiet = true)
    }

    fun check(act: Activity, model: Model, quiet: Boolean = false) {
        if (!quiet) model.updateMessage = "Recherche en cours…"
        // Android interdit le réseau sur le fil principal (il dessine l'écran) : on travaille sur un fil à part
        Thread {
            val mine = BuildConfig.VERSION_NAME
            var latest: String? = null
            val message = try {
                latest = latestVersion()
                lastCheck = System.currentTimeMillis()
                if (Tasks.isNewer(latest, mine)) "Version $latest disponible (installée : $mine)."
                else "L'appli est à jour (version $mine)."
            } catch (e: Exception) {
                "Recherche impossible. Vérifie ta connexion, puis réessaie."
            }
            // Retour sur le fil principal pour toucher à l'écran
            act.runOnUiThread {
                latest?.let { model.newVersion = if (Tasks.isNewer(it, mine)) it else null }
                if (!quiet) model.updateMessage = message
            }
        }.start()
    }

    private fun latestVersion(): String {
        val connection = URL(LATEST).openConnection() as HttpURLConnection
        connection.connectTimeout = 8000
        connection.readTimeout = 8000
        connection.instanceFollowRedirects = false   // seule l'adresse de destination nous intéresse
        connection.requestMethod = "HEAD"            // et pas le contenu de la page
        try {
            val target = connection.getHeaderField("Location") ?: error("réponse inattendue")
            return target.substringAfter("/tag/v", "").ifEmpty { error("aucune version publiée") }
        } finally {
            connection.disconnect()
        }
    }

    /** Ouvre le téléchargement du fichier APK dans le navigateur. */
    fun install(act: Activity, model: Model) {
        try {
            act.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK)))
        } catch (e: Exception) {
            model.updateMessage = "Aucun navigateur trouvé pour télécharger la mise à jour."
        }
    }
}
