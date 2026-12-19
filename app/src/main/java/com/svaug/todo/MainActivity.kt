package com.svaug.todo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Le point d'entrée : Android ouvre cet écran, qui affiche l'interface décrite dans Screen.kt. */
class MainActivity : ComponentActivity() {
    private val model get() = (application as App).model
    private var leftAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dessiner jusque sous les barres du téléphone, avec leurs icônes en clair (notre fond est sombre)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (savedInstanceState == null) {   // sinon, simple rotation de l'écran : rien à refaire
            model.show(DAY)
            receive(intent)
        }
        setContent { ToDoTheme { Screen(model, this) } }
    }

    /** L'appli était déjà ouverte : un partage arrive, ou on vient du widget. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    override fun onStart() {
        super.onStart()
        // Après 10 minutes d'absence, retour à « Du jour » : la liste Pro se referme toute seule
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > 10 * 60 * 1000) model.show(DAY)
    }

    override fun onResume() {
        super.onResume()
        Updates.checkQuietly(this, model)
        if (model.url != null) {
            Sync.soon(this)              // voir tout de suite ce que Claude a ajouté
            Sync.everyHalfHour(this)     // sans effet si c'est déjà programmé
        }
    }

    override fun onStop() {
        super.onStop()
        leftAt = SystemClock.elapsedRealtime()
    }

    private fun receive(intent: Intent) {
        // Rouvrir l'appli depuis les applis récentes rejoue la dernière demande : on l'ignore
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        when (intent.action) {
            OPEN_DAY -> model.show(DAY)
            ADD -> { model.show(DAY); model.wantsKeyboard = true }
            Intent.ACTION_SEND -> {
                val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: return
                val address = Sync.findAddress(text)
                if (address != null) model.connect(address)   // on a partagé l'adresse du script Google
                else if (Tasks.parse(text).isNotEmpty()) model.shared = text
            }
        }
    }

    companion object {
        const val OPEN_DAY = "com.svaug.todo.DU_JOUR"
        const val ADD = "com.svaug.todo.AJOUTER"
    }
}
