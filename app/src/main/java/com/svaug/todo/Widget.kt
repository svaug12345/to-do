package com.svaug.todo

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Le widget : les tâches « Du jour » qui restent à faire. Le rond coche, le texte ouvre l'appli, le « + » ouvre le clavier.
 * Il s'écrit avec Glance, qui ressemble à Compose mais avec ses propres briques (d'où les imports différents).
 * La liste Pro n'y apparaît jamais.
 */
class ToDoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = (context.applicationContext as App).model
        provideContent { Content(model.state.tasks.filter { it.list == DAY && !it.done }) }
    }
}

/** Ce qu'Android appelle quand le widget est posé ou doit se redessiner. */
class ToDoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ToDoWidget()
}

private val taskId = ActionParameters.Key<String>("id")

/** Appelé quand on touche un rond du widget, même appli fermée. */
class CheckAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[taskId] ?: return
        val model = (context.applicationContext as App).model
        withContext(Dispatchers.Main) { if (model.state.tasks.any { it.id == id && !it.done }) model.toggle(id) }
    }
}

private fun style(color: Color, size: Int = 15, weight: FontWeight = FontWeight.Normal) =
    TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = weight)

@Composable
private fun Content(tasks: List<Task>) {
    val context = LocalContext.current
    val open = actionStartActivity(Intent(context, MainActivity::class.java).setAction(MainActivity.OPEN_DAY))
    val add = actionStartActivity(Intent(context, MainActivity::class.java).setAction(MainActivity.ADD))
    Column(GlanceModifier.fillMaxSize().background(SV.Bg).cornerRadius(24.dp).padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 8.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (tasks.isEmpty()) DAY else "$DAY (${tasks.size})",
                GlanceModifier.defaultWeight().padding(start = 8.dp).clickable(open),
                style(SV.Ink, 16, FontWeight.Bold), maxLines = 1,
            )
            Box(GlanceModifier.size(48.dp).clickable(add), Alignment.Center) {
                Image(ImageProvider(R.drawable.ic_plus), "Ajouter une tâche", GlanceModifier.size(26.dp), colorFilter = ColorFilter.tint(ColorProvider(SV.Teal)))
            }
        }
        if (tasks.isEmpty()) {
            Box(GlanceModifier.fillMaxSize().clickable(add), Alignment.Center) { Text("Rien à faire", style = style(SV.Muted)) }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(tasks, itemId = { it.id.hashCode().toLong() }) { task ->
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(GlanceModifier.size(44.dp).clickable(actionRunCallback<CheckAction>(actionParametersOf(taskId to task.id))), Alignment.Center) {
                            Image(ImageProvider(R.drawable.ic_circle), "Terminer : ${task.text}", GlanceModifier.size(24.dp), colorFilter = ColorFilter.tint(ColorProvider(SV.Teal)))
                        }
                        Text(task.text, GlanceModifier.defaultWeight().padding(vertical = 8.dp, horizontal = 4.dp).clickable(open), style(SV.Ink), maxLines = 2)
                    }
                }
            }
        }
    }
}
