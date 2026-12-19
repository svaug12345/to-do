package com.svaug.todo

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** Le point d'entrée : Android ouvre cet écran, qui affiche l'interface décrite dans Screen.kt. */
class MainActivity : ComponentActivity() {
    private val model get() = (application as App).model

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dessiner jusque sous les barres du téléphone, avec leurs icônes en clair (notre fond est sombre)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        // savedInstanceState non nul = écran recréé (rotation) : le partage a déjà été pris en compte
        if (savedInstanceState == null) receive(intent)
        setContent { ToDoTheme { Screen(model, this) } }
    }

    /** Un partage arrive alors que l'appli est déjà ouverte. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receive(intent)
    }

    override fun onResume() {
        super.onResume()
        Updates.checkQuietly(this, model)
    }

    private fun receive(intent: Intent) {
        // Rouvrir l'appli depuis les applis récentes rejoue le dernier partage : on l'ignore
        val replay = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action != Intent.ACTION_SEND || replay) return
        model.shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { Tasks.parse(it).isNotEmpty() }
    }
}
