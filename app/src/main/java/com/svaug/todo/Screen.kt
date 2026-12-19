package com.svaug.todo

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Tout l'écran : la date, les deux listes, les tâches, et la barre d'ajout en bas (à portée de pouce). */
@Composable
fun Screen(model: Model, activity: Activity) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var about by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    // La date est relue à chaque retour dans l'appli : elle reste juste si l'appli est restée ouverte la nuit
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }

    // Les tâches de la liste affichée : celles à faire d'abord, les terminées ensuite
    val (done, todo) = model.tasks.filter { it.pro == model.pro }.partition { it.done }

    fun delete(ids: Set<Long>) {
        val removed = model.remove(ids)
        if (removed.isEmpty()) return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()   // une suppression à la fois à l'écran
            val text = if (removed.size == 1) "Tâche supprimée" else "${removed.size} tâches supprimées"
            val answer = snackbar.showSnackbar(text, actionLabel = "Annuler", duration = SnackbarDuration.Long)   // 10 secondes
            if (answer == SnackbarResult.ActionPerformed) model.restore(removed)
        }
    }

    Scaffold(
        containerColor = SV.Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp)) {
                Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(dateText(today), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { about = true }) {
                        Icon(Ic.Info, "À propos et mises à jour", tint = SV.Muted)
                    }
                }
                Spacer(Modifier.height(8.dp))
                ListSwitch(model)
                model.newVersion?.let { UpdateBanner(it) { Updates.install(activity, model) } }
                Spacer(Modifier.height(8.dp))
            }
        },
        bottomBar = {
            AddBar(model.pro) { text ->
                val count = model.add(text, model.pro)
                // Montrer la dernière tâche ajoutée, même si la liste est longue
                if (count > 0) scope.launch { listState.animateScrollToItem(todo.size + count - 1) }
            }
        },
    ) { inner ->
        if (todo.isEmpty() && done.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner).padding(32.dp), Alignment.Center) {
                Text(
                    if (model.pro) "Aucune tâche pro.\nAjoute la première juste en dessous."
                    else "Rien à faire pour l'instant.\nAjoute ta première tâche juste en dessous.",
                    color = SV.Muted, textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(inner), listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(todo, key = { it.id }) { task ->
                    TaskRow(task, Modifier.animateItem(), { model.toggle(task.id) }, { editing = task }) { delete(setOf(task.id)) }
                }
                if (done.isNotEmpty()) item(key = "terminees") {
                    Row(Modifier.animateItem().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (done.size == 1) "1 terminée" else "${done.size} terminées",
                            color = SV.Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { delete(done.map { it.id }.toSet()) }) { Text("Tout effacer", color = SV.accent(model.pro)) }
                    }
                }
                items(done, key = { it.id }) { task ->
                    TaskRow(task, Modifier.animateItem(), { model.toggle(task.id) }, { editing = task }) { delete(setOf(task.id)) }
                }
            }
        }
    }

    editing?.let { EditDialog(it, onClose = { editing = null }) { text, pro -> model.edit(it.id, text, pro) } }
    model.shared?.let { SharedDialog(it, model) }
    if (about) AboutSheet(model, activity) { about = false }
}

/** « Samedi 19 décembre » */
private fun dateText(date: LocalDate) =
    date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }

/** Le choix Perso / Pro, avec le nombre de tâches qui restent dans chaque liste. */
@Composable
private fun ListSwitch(model: Model) {
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(SV.Surface).padding(4.dp).selectableGroup()) {
        listOf(false, true).forEach { pro ->
            val selected = model.pro == pro
            val left = model.tasks.count { it.pro == pro && !it.done }
            Box(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(CircleShape)
                    .background(if (selected) SV.accent(pro) else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { model.show(pro) },
                Alignment.Center,
            ) {
                Text(
                    (if (pro) "Pro" else "Perso") + if (left > 0) " ($left)" else "",
                    style = MaterialTheme.typography.labelLarge, color = if (selected) SV.OnAccent else SV.Muted,
                )
            }
        }
    }
}

@Composable
private fun UpdateBanner(version: String, onInstall: () -> Unit) {
    Surface(color = SV.TealSoft, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Version $version disponible", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onInstall) { Text("Installer") }
        }
    }
}

/**
 * Une tâche. Trois gestes : le rond la coche, le texte l'ouvre pour la modifier, la croix la supprime
 * (glisser la ligne sur le côté la supprime aussi).
 */
@Composable
private fun TaskRow(task: Task, modifier: Modifier, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = { if (it != SwipeToDismissBoxValue.Settled) onDelete(); true },
        positionalThreshold = { width -> width * 0.4f },   // il faut glisser sur 40 % de la largeur, pour éviter les accidents
    )
    SwipeToDismissBox(
        swipe, modifier = modifier,
        backgroundContent = {
            // Visible seulement pendant le geste, derrière la ligne
            if (swipe.dismissDirection != SwipeToDismissBoxValue.Settled) {
                val fromLeft = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Box(
                    Modifier.fillMaxSize().clip(MaterialTheme.shapes.medium).background(SV.Danger).padding(horizontal = 20.dp),
                    if (fromLeft) Alignment.CenterStart else Alignment.CenterEnd,
                ) { Text("Supprimer", color = SV.OnAccent, style = MaterialTheme.typography.labelLarge) }
            }
        },
    ) {
        Surface(color = SV.Surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val accent = SV.accent(task.pro)
                // Zone tactile de 48 dp (taille d'un doigt), rond dessiné de 26 dp
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .toggleable(task.done, role = Role.Checkbox) { onToggle() }
                        .semantics { contentDescription = "Terminée : ${task.text}" },
                    Alignment.Center,
                ) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(if (task.done) accent else Color.Transparent)
                            .border(BorderStroke(2.dp, accent), CircleShape),
                        Alignment.Center,
                    ) { if (task.done) Icon(Ic.Check, null, Modifier.size(18.dp), tint = SV.OnAccent) }
                }
                Text(
                    task.text,
                    Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(onClickLabel = "Modifier", onClick = onEdit)
                        .padding(horizontal = 4.dp, vertical = 12.dp),
                    color = if (task.done) SV.Muted else SV.Ink,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                )
                IconButton(onDelete) { Icon(Ic.Close, "Supprimer : ${task.text}", Modifier.size(20.dp), tint = SV.Muted) }
            }
        }
    }
}

/** La barre du bas. Elle remonte avec le clavier et garde le curseur : on enchaîne les tâches sans la retoucher. */
@Composable
private fun AddBar(pro: Boolean, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun send() {
        if (text.isBlank()) return
        onAdd(text)
        text = ""
    }
    Row(
        Modifier.background(SV.Bg)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))   // au-dessus du clavier
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            text, { text = it }, Modifier.weight(1f),
            placeholder = { Text(if (pro) "Nouvelle tâche pro" else "Nouvelle tâche perso") },
            // Plusieurs lignes permises : coller une liste crée une tâche par ligne
            maxLines = 4, shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { send() }),
            colors = fieldColors(pro),
        )
        Spacer(Modifier.width(10.dp))
        FilledIconButton(
            { send() }, Modifier.size(56.dp), enabled = text.isNotBlank(),
            colors = IconButtonDefaults.filledIconButtonColors(
                SV.accent(pro), SV.OnAccent, disabledContainerColor = SV.Surface, disabledContentColor = SV.Muted,
            ),
        ) { Icon(Ic.Plus, "Ajouter") }
    }
}

@Composable
private fun fieldColors(pro: Boolean) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SV.accent(pro), cursorColor = SV.accent(pro),
    focusedContainerColor = SV.Surface, unfocusedContainerColor = SV.Surface,
)

/** Modifier le texte d'une tâche, ou la changer de liste. */
@Composable
private fun EditDialog(task: Task, onClose: () -> Unit, onSave: (String, Boolean) -> Unit) {
    var text by remember { mutableStateOf(task.text) }
    var pro by remember { mutableStateOf(task.pro) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Modifier la tâche", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), maxLines = 6, shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), colors = fieldColors(pro),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                        .toggleable(pro, role = Role.Switch) { pro = it }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tâche pro", Modifier.weight(1f), color = SV.Ink)
                    Switch(pro, null, colors = SwitchDefaults.colors(checkedTrackColor = SV.Warm, checkedThumbColor = SV.OnAccent))
                }
            }
        },
        confirmButton = { TextButton({ onSave(text, pro); onClose() }, enabled = text.isNotBlank()) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClose) { Text("Annuler", color = SV.Muted) } },
    )
}

/** Du texte vient d'être partagé vers To Do : on montre ce qui sera ajouté et on demande dans quelle liste. */
@Composable
private fun SharedDialog(text: String, model: Model) {
    val lines = Tasks.parse(text)
    fun choose(pro: Boolean) {
        model.add(text, pro)
        model.show(pro)
        model.shared = null
    }
    AlertDialog(
        onDismissRequest = { model.shared = null },
        title = {
            Text(if (lines.size == 1) "Ajouter cette tâche" else "Ajouter ces ${lines.size} tâches", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lines) { Text(it, color = SV.Ink) }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { pro ->
                    Button({ choose(pro) }, colors = ButtonDefaults.buttonColors(SV.accent(pro), SV.OnAccent)) { Text(if (pro) "Pro" else "Perso") }
                }
            }
        },
        dismissButton = { TextButton({ model.shared = null }) { Text("Annuler", color = SV.Muted) } },
    )
}

/** Le panneau « À propos » : version installée et recherche de mise à jour. */
@Composable
private fun AboutSheet(model: Model, activity: Activity, onClose: () -> Unit) {
    ModalBottomSheet(onClose, containerColor = SV.Surface) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text("To Do", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(model.updateState ?: "Version ${BuildConfig.VERSION_NAME} installée.", color = SV.Muted)
            Spacer(Modifier.height(16.dp))
            if (model.newVersion != null) {
                Button({ Updates.install(activity, model) }, Modifier.fillMaxWidth()) { Text("Télécharger la version ${model.newVersion}") }
                Spacer(Modifier.height(8.dp))
                Text("Ouvre ensuite le fichier téléchargé pour l'installer. Tes tâches sont conservées.", color = SV.Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Button({ Updates.check(activity, model) }, Modifier.fillMaxWidth()) { Text("Chercher une mise à jour") }
            }
            Spacer(Modifier.height(24.dp))
            Text("Ajouter plusieurs tâches d'un coup", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                "Partage une liste vers To Do depuis une autre appli, ou colle-la dans la barre du bas : chaque ligne devient une tâche.",
                color = SV.Muted, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
