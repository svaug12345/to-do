/**
 * To Do : le pont entre l'appli du téléphone et ce classeur Google.
 *
 * Onglet « Tâches » : une ligne par tâche (Liste | Tâche | Fait | Identifiant).
 * Onglet « Listes » : le nom des listes spécifiques, même vides.
 * Pour ajouter une tâche à la main (ou par Claude) : remplir Liste et Tâche, laisser Identifiant vide.
 *
 * Le téléphone envoie ses modifications (« ops »), le script les applique et renvoie tout le contenu.
 * L'adresse du déploiement sert de clé : ne la publie nulle part.
 */
const DAY = 'Du jour';
const PRO = 'Pro';

/** Ouvrir l'adresse dans un navigateur : permet de vérifier le déploiement, sans montrer aucune tâche. */
function doGet() {
  return ContentService.createTextOutput('Le pont To Do fonctionne. Colle cette adresse dans l\'appli.');
}

/** Appelé par l'appli. */
function doPost(e) {
  // Un seul échange à la fois, pour que deux écritures ne se mélangent pas
  const lock = LockService.getScriptLock();
  lock.waitLock(20000);
  try {
    const ops = JSON.parse(e.postData.contents).ops || [];
    const before = read();
    const state = { lists: before.lists.slice(), tasks: before.tasks.map(t => Object.assign({}, t)) };
    ops.forEach(op => applyOp(state, op));
    // On ne réécrit le classeur que si quelque chose a changé
    if (before.incomplete || JSON.stringify(state) !== JSON.stringify({ lists: before.lists, tasks: before.tasks })) write(state, before.rows);
    return json({ ok: true, lists: state.lists, tasks: state.tasks });
  } catch (error) {
    return json({ ok: false, error: String(error) });
  } finally {
    lock.releaseLock();
  }
}

function json(o) {
  return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);
}

// ---------------------------------------------------------------- règles (les mêmes que dans Tasks.kt)

const same = (a, b) => a.toLowerCase() === b.toLowerCase();

/** « du jour » tapé à la main désigne la même liste que « Du jour » ; une liste inconnue est créée. */
function listName(state, name) {
  const n = String(name || '').trim() || DAY;
  const known = [DAY, PRO].concat(state.lists).find(l => same(l, n));
  if (known) return known;
  state.lists.push(n);
  return n;
}

function applyOp(state, op) {
  const i = state.tasks.findIndex(t => t.id === op.id);
  switch (op.op) {
    case 'add': {
      if (i >= 0) return;   // déjà reçue : le téléphone a renvoyé la même demande après une coupure
      const task = { id: op.id, list: listName(state, op.list), text: op.text, done: !!op.done };
      const at = state.tasks.findIndex(t => t.id === op.before);
      state.tasks.splice(at >= 0 ? at : state.tasks.length, 0, task);
      return;
    }
    case 'set':
      if (i < 0) return;
      if ('text' in op) state.tasks[i].text = op.text;
      if ('done' in op) state.tasks[i].done = op.done;
      if ('list' in op) state.tasks[i].list = listName(state, op.list);
      return;
    case 'del':
      if (i >= 0) state.tasks.splice(i, 1);
      return;
    case 'addList':
      listName(state, op.list);
      return;
    case 'renameList':
      state.lists = state.lists.map(l => same(l, op.list) ? op.to : l);
      state.tasks.forEach(t => { if (same(t.list, op.list)) t.list = op.to; });
      return;
    case 'delList':
      state.lists = state.lists.filter(l => !same(l, op.list));
      state.tasks = state.tasks.filter(t => !same(t.list, op.list));
  }
}

// ---------------------------------------------------------------- lecture et écriture du classeur

function tab(name, headers) {
  const book = SpreadsheetApp.getActiveSpreadsheet();
  let sheet = book.getSheetByName(name);
  if (!sheet) {
    sheet = book.insertSheet(name);
    sheet.getRange(1, 1, 1, headers.length).setValues([headers]);
  }
  return sheet;
}
const tasksTab = () => tab('Tâches', ['Liste', 'Tâche', 'Fait', 'Identifiant']);
const listsTab = () => tab('Listes', ['Nom']);

function rowsOf(sheet, width) {
  const n = sheet.getLastRow() - 1;   // sans la ligne de titres
  return n > 0 ? sheet.getRange(2, 1, n, width).getDisplayValues() : [];
}

function read() {
  const state = { lists: [], tasks: [] };
  const listRows = rowsOf(listsTab(), 1);
  listRows.forEach(r => { if (r[0].trim()) listName(state, r[0]); });
  const taskRows = rowsOf(tasksTab(), 4);
  const seen = {};
  let incomplete = false;
  taskRows.forEach(r => {
    const text = r[1].trim();
    if (!text) return;
    let id = r[3].trim();
    // Ligne ajoutée à la main ou par Claude, ou recopiée : on lui donne son propre identifiant
    if (!id || seen[id]) { id = Utilities.getUuid(); incomplete = true; }
    seen[id] = true;
    const done = ['TRUE', 'VRAI', 'OUI', 'X', '1', 'FAIT'].indexOf(r[2].trim().toUpperCase()) >= 0;
    state.tasks.push({ id: id, list: listName(state, r[0]), text: text, done: done });
  });
  return { lists: state.lists, tasks: state.tasks, incomplete: incomplete, rows: { tasks: taskRows.length, lists: listRows.length } };
}

function write(state, old) {
  // Une apostrophe devant =, + ou - : le texte reste du texte, Google n'essaie pas de le calculer
  const safe = s => /^[=+\-']/.test(s) ? "'" + s : s;
  put(tasksTab(), state.tasks.map(t => [safe(t.list), safe(t.text), t.done, t.id]), old.tasks, 4);
  put(listsTab(), state.lists.map(l => [safe(l)]), old.lists, 1);
}

function put(sheet, rows, oldCount, width) {
  if (rows.length) {
    const range = sheet.getRange(2, 1, rows.length, width);
    range.setNumberFormat('@');   // format texte : « 1/2 » ne devient pas une date
    if (width === 4) {
      const done = sheet.getRange(2, 3, rows.length, 1);
      done.setNumberFormat('General');
      done.setDataValidation(SpreadsheetApp.newDataValidation().requireCheckbox().build());   // cases à cocher
    }
    range.setValues(rows);
  }
  // Lignes en trop : la liste a raccourci
  if (oldCount > rows.length) {
    const extra = sheet.getRange(2 + rows.length, 1, oldCount - rows.length, width);
    extra.clearContent();
    extra.clearDataValidations();
  }
}
