package com.svaug.todo

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Les petites fenêtres qui peuvent s'ouvrir par-dessus la liste (une seule à la fois). */
private enum class Window { NONE, NEW_LIST, RENAME_LIST, DELETE_LIST, SETTINGS }

/** Tout l'écran : la date, les listes, les tâches, et la barre d'ajout en bas (à portée de pouce). */
@Composable
fun Screen(model: Model, activity: Activity) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val scroll = rememberLazyListState()
    var window by rememberSaveable { mutableStateOf(Window.NONE) }
    var editing by remember { mutableStateOf<Task?>(null) }
    // La date est relue à chaque retour dans l'appli : elle reste juste si l'appli est restée ouverte la nuit
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }

    val list = model.current
    // Les tâches de la liste affichée : celles à faire d'abord, les terminées ensuite
    val (done, todo) = model.state.tasks.filter { it.list == list }.partition { it.done }

    fun delete(ids: Set<String>) {
        val undo = model.remove(ids)
        if (undo.isEmpty()) return   // déjà supprimées : Android signale parfois deux fois le même glissement
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()   // un seul message à la fois
            val text = if (ids.size == 1) "Tâche supprimée" else "${ids.size} tâches supprimées"
            // Long = 10 secondes pour changer d'avis
            val answer = snackbar.showSnackbar(text, actionLabel = "Annuler", duration = SnackbarDuration.Long)
            if (answer == SnackbarResult.ActionPerformed) model.undo(undo)
        }
    }

    Scaffold(
        containerColor = SV.Bg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.statusBarsPadding().displayCutoutPadding()) {
                Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (list == DAY) dateText(today) else list, Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Menu(model, activity, hasTasks = todo.isNotEmpty() || done.isNotEmpty(), hasDone = done.isNotEmpty(),
                        onReset = { delete((todo + done).map { it.id }.toSet()) }, onOpen = { window = it })
                }
                ListChips(model) { window = Window.NEW_LIST }
                model.newVersion?.let { v ->
                    Box(Modifier.padding(horizontal = 16.dp)) { UpdateBanner(v) { Updates.install(activity, model) } }
                }
                Spacer(Modifier.height(8.dp))
            }
        },
        bottomBar = {
            AddBar(model) { text ->
                val count = model.add(text, list)
                // Montrer la dernière tâche ajoutée, même si la liste est longue
                if (count > 0) scope.launch { scroll.animateScrollToItem(todo.size + count - 1) }
            }
        },
    ) { inner ->
        if (todo.isEmpty() && done.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner).padding(32.dp), Alignment.Center) {
                Text(
                    if (list == DAY) "Rien à faire aujourd'hui.\nAjoute une tâche juste en dessous."
                    else "Cette liste est vide.\nAjoute une tâche juste en dessous.",
                    color = SV.Muted, textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(inner), scroll,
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
                        TextButton(onClick = { delete(done.map { it.id }.toSet()) }) { Text("Effacer les terminées", color = SV.accent(list)) }
                    }
                }
                items(done, key = { it.id }) { task ->
                    TaskRow(task, Modifier.animateItem(), { model.toggle(task.id) }, { editing = task }) { delete(setOf(task.id)) }
                }
            }
        }
    }

    editing?.let { task -> EditDialog(model, task) { editing = null } }
    model.shared?.let { SharedDialog(it, model) }
    val close = { window = Window.NONE }
    when (window) {
        Window.NONE -> {}
        Window.NEW_LIST -> NameDialog("Nouvelle liste", "", "Créer", model, close) { model.addList(it) }
        Window.RENAME_LIST -> NameDialog("Renommer la liste", list, "Renommer", model, close) { model.renameList(list, it) }
        Window.DELETE_LIST -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Supprimer « $list » ?", style = MaterialTheme.typography.titleLarge) },
            text = {
                val n = todo.size + done.size
                Text(if (n == 0) "Cette liste est vide." else if (n == 1) "Sa tâche sera supprimée aussi." else "Ses $n tâches seront supprimées aussi.")
            },
            confirmButton = { TextButton({ model.deleteList(list); close() }) { Text("Supprimer la liste", color = SV.Danger) } },
            dismissButton = { TextButton(close) { Text("Annuler", color = SV.Muted) } },
        )
        Window.SETTINGS -> SettingsSheet(model, activity, close)
    }
}

/** « Samedi 19 décembre » */
private fun dateText(date: LocalDate) =
    date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRANCE)).replaceFirstChar { it.uppercase() }

/** Le menu ⋮ : ce qui concerne la liste affichée, puis le reste de l'appli. C'est la seule porte vers la liste Pro. */
@Composable
private fun Menu(model: Model, activity: Activity, hasTasks: Boolean, hasDone: Boolean, onReset: () -> Unit, onOpen: (Window) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val list = model.current
    Box {
        IconButton({ open = true }) { Icon(Ic.More, "Menu", tint = SV.Muted) }
        DropdownMenu(open, { open = false }, containerColor = SV.Line) {
            @Composable
            fun Entry(text: String, enabled: Boolean = true, color: Color = SV.Ink, action: () -> Unit) =
                DropdownMenuItem({ Text(text, color = if (enabled) color else SV.Muted) }, { open = false; action() }, enabled = enabled)

            Entry("Remettre la liste à zéro", enabled = hasTasks, action = onReset)
            if (hasDone) Entry("Tout décocher") { model.uncheckAll(list) }
            if (list != DAY && list != PRO) {
                Entry("Renommer la liste") { onOpen(Window.RENAME_LIST) }
                Entry("Supprimer la liste", color = SV.Danger) { onOpen(Window.DELETE_LIST) }
            }
            HorizontalDivider(color = SV.Muted.copy(alpha = 0.3f))
            if (list == PRO) Entry("Fermer la liste Pro") { model.show(DAY) } else Entry("Ouvrir la liste Pro") { model.show(PRO) }
            Entry("Poser le widget") {
                // Android affiche sa propre fenêtre pour placer le widget sur l'écran d'accueil
                val manager = AppWidgetManager.getInstance(activity)
                if (manager.isRequestPinAppWidgetSupported)
                    manager.requestPinAppWidget(ComponentName(activity, ToDoWidgetReceiver::class.java), null, null)
            }
            Entry("Réglages") { onOpen(Window.SETTINGS) }
        }
    }
}

/**
 * Les listes, avec le nombre de tâches qui restent. « Pro » n'apparaît que pendant qu'on l'a ouverte.
 */
@Composable
private fun ListChips(model: Model, onNew: () -> Unit) {
    val names = listOf(DAY) + model.state.lists + if (model.current == PRO) listOf(PRO) else emptyList()
    val scroll = rememberLazyListState()
    LaunchedEffect(model.current) { names.indexOf(model.current).let { if (it >= 0) scroll.animateScrollToItem(it) } }
    LazyRow(state = scroll, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(names, key = { it }) { name ->
            val left = model.state.tasks.count { it.list == name && !it.done }
            Chip(if (left > 0) "$name ($left)" else name, name, model.current == name) { model.show(name) }
        }
        item(key = "+") {
            Box(
                Modifier.height(48.dp).clip(CircleShape).border(1.dp, SV.Line, CircleShape).clickable(onClick = onNew).padding(horizontal = 16.dp),
                Alignment.Center,
            ) { Text("+ Liste", color = SV.Muted, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** Une pastille de liste : pleine quand elle est choisie. */
@Composable
private fun Chip(text: String, list: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (selected) SV.accent(list) else SV.Surface)
            .selectable(selected, role = Role.Tab, onClick = onClick).padding(horizontal = 18.dp),
        Alignment.Center,
    ) { Text(text, color = if (selected) SV.OnAccent else SV.Muted, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
}

/** Choisir une liste dans une fenêtre (modifier une tâche, recevoir un partage). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListChoice(model: Model, chosen: String, onChoose: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(DAY) + model.state.lists + PRO).forEach { name ->
            Box(Modifier.border(1.dp, SV.Line, CircleShape)) { Chip(name, name, chosen == name) { onChoose(name) } }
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
                val accent = SV.accent(task.list)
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
private fun AddBar(model: Model, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val list = model.current
    fun send() {
        if (text.isBlank()) return
        onAdd(text)
        text = ""
    }
    // Arrivée par le « + » du widget : curseur en place et clavier ouvert
    LaunchedEffect(model.wantsKeyboard) {
        if (model.wantsKeyboard) {
            delay(300)   // laisser l'écran s'afficher, sinon Android ignore la demande de clavier
            focus.requestFocus()
            keyboard?.show()
            model.wantsKeyboard = false
        }
    }
    Row(
        Modifier.background(SV.Bg)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))   // au-dessus du clavier
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            text, { text = it }, Modifier.weight(1f).focusRequester(focus),
            placeholder = { Text("Nouvelle tâche") },
            // Plusieurs lignes permises : coller une liste crée une tâche par ligne
            maxLines = 4, shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { send() }),
            colors = fieldColors(list),
        )
        Spacer(Modifier.width(10.dp))
        FilledIconButton(
            { send() }, Modifier.size(56.dp), enabled = text.isNotBlank(),
            colors = IconButtonDefaults.filledIconButtonColors(
                SV.accent(list), SV.OnAccent, disabledContainerColor = SV.Surface, disabledContentColor = SV.Muted,
            ),
        ) { Icon(Ic.Plus, "Ajouter") }
    }
}

@Composable
private fun fieldColors(list: String = DAY) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SV.accent(list), cursorColor = SV.accent(list),
    focusedContainerColor = SV.Surface, unfocusedContainerColor = SV.Surface,
)

/** Modifier le texte d'une tâche, ou la changer de liste. */
@Composable
private fun EditDialog(model: Model, task: Task, onClose: () -> Unit) {
    var text by remember { mutableStateOf(task.text) }
    var list by remember { mutableStateOf(task.list) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Modifier la tâche", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    text, { text = it }, Modifier.fillMaxWidth(), maxLines = 6, shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), colors = fieldColors(list),
                )
                Spacer(Modifier.height(16.dp))
                ListChoice(model, list) { list = it }
            }
        },
        confirmButton = { TextButton({ model.edit(task, text, list); onClose() }, enabled = text.isNotBlank()) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClose) { Text("Annuler", color = SV.Muted) } },
    )
}

/** Donner un nom à une liste (création ou changement de nom). */
@Composable
private fun NameDialog(title: String, initial: String, action: String, model: Model, onClose: () -> Unit, onOk: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    // Deux listes ne peuvent pas avoir le même nom (changer juste les majuscules reste possible)
    val taken = name.isNotBlank() && model.state.find(name) != null && !name.trim().equals(initial, ignoreCase = true)
    val ok = name.isNotBlank() && !taken
    fun validate() { if (ok) { onOk(name); onClose() } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
                placeholder = { Text("Valise, courses, travaux…") },
                isError = taken, supportingText = if (taken) ({ Text("Cette liste existe déjà.") }) else null,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { validate() }), colors = fieldColors(),
            )
        },
        confirmButton = { TextButton({ validate() }, enabled = ok) { Text(action) } },
        dismissButton = { TextButton(onClose) { Text("Annuler", color = SV.Muted) } },
    )
}

/** Du texte vient d'être partagé vers To Do : on montre ce qui sera ajouté et on demande dans quelle liste. */
@Composable
private fun SharedDialog(text: String, model: Model) {
    val lines = Tasks.parse(text)
    var list by remember { mutableStateOf(DAY) }
    AlertDialog(
        onDismissRequest = { model.shared = null },
        title = {
            Text(if (lines.size == 1) "Ajouter cette tâche" else "Ajouter ces ${lines.size} tâches", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column {
                LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lines) { Text(it, color = SV.Ink) }
                }
                Spacer(Modifier.height(16.dp))
                ListChoice(model, list) { list = it }
            }
        },
        confirmButton = { TextButton({ model.add(text, list); model.show(list); model.shared = null }) { Text("Ajouter") } },
        dismissButton = { TextButton({ model.shared = null }) { Text("Annuler", color = SV.Muted) } },
    )
}

/** Les réglages : mise à jour et Google Sheet. */
@Composable
private fun SettingsSheet(model: Model, activity: Activity, onClose: () -> Unit) {
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SV.Surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text("Mises à jour", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(model.updateMessage ?: "Version ${BuildConfig.VERSION_NAME} installée.", color = SV.Muted)
            Spacer(Modifier.height(12.dp))
            if (model.newVersion != null) {
                Button({ Updates.install(activity, model) }, Modifier.fillMaxWidth()) { Text("Télécharger la version ${model.newVersion}") }
                Spacer(Modifier.height(8.dp))
                Text("Ouvre ensuite le fichier téléchargé pour l'installer. Tes tâches sont conservées.", color = SV.Muted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Button({ Updates.check(activity, model) }, Modifier.fillMaxWidth()) { Text("Chercher une mise à jour") }
            }

            Spacer(Modifier.height(28.dp))
            Text("Google Sheet", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            if (model.url == null) {
                var address by rememberSaveable { mutableStateOf("") }
                val found = Sync.findAddress(address)
                Text("Connecte l'appli à ton classeur « To Do » pour que Claude puisse lire et compléter tes listes.", color = SV.Muted)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    address, { address = it }, Modifier.fillMaxWidth(), maxLines = 3, shape = MaterialTheme.shapes.medium,
                    label = { Text("Adresse du script Google") }, isError = address.isNotBlank() && found == null,
                    supportingText = { Text("Elle commence par https://script.google.com/macros/s/ et finit par /exec") }, colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                Button({ found?.let { model.connect(it) } }, Modifier.fillMaxWidth(), enabled = found != null) { Text("Connecter") }
            } else {
                Text(model.syncMessage ?: "Connecté.", color = SV.Muted)
                Spacer(Modifier.height(12.dp))
                Button({ model.syncMessage = "Synchronisation en cours…"; Sync.soon(activity) }, Modifier.fillMaxWidth()) { Text("Synchroniser maintenant") }
                TextButton({ model.disconnect() }, Modifier.fillMaxWidth()) { Text("Déconnecter", color = SV.Muted) }
            }
        }
    }
}
