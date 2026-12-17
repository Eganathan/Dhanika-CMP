/** @OnlyCurrentDoc */ // Google asks for access to this one sheet only, not to all of yours.

// Dhanika in your own Google Sheet. This script belongs to the sheet: Extensions > Apps Script.
// It is the only thing between the app and the sheet. Nobody else runs it, and it sends nothing anywhere.
//
// The app posts what changed on a device and gets back what changed elsewhere. Edits made by hand in the sheet count
// as changes too: the hidden tab "_dhanika" holds each row as it was last agreed on, and what differs was edited.
// Which tabs and columns there are is in DhanikaSheetTabs.gs. DESIGN.md has the rules, and why.

var VERSION_ = 1;          // what the app and this script say to each other. Goes up when an older app would get it wrong.
var PAGE_ = 1000;          // records in one answer
var MOST_ = 500;           // changes in one question
var INDEX_ = '_dhanika';
var INDEX_COLUMNS_ = ['id', 'tab', 'rev', 'changed', 'deleted', 'into', 'row', 'created'];

// ---- what the app calls ----

function doGet() {
  return reply_({ ok: true, app: 'dhanika-sheet', v: VERSION_ }); // says what this is, and nothing about the money
}

function doPost(e) {
  var asked;
  try { asked = JSON.parse(e.postData.contents); } catch (error) { return reply_({ ok: false, error: 'bad-request' }); }
  var key = PropertiesService.getScriptProperties().getProperty('KEY');
  if (!asked || !key || typeof asked.key !== 'string' || !same_(asked.key, key)) return reply_({ ok: false, error: 'wrong-key' });
  if (asked.v !== VERSION_) return reply_({ ok: false, error: asked.v > VERSION_ ? 'old-script' : 'old-app', v: VERSION_ });
  if (typeof asked.stamp === 'string' && asked.look === true) return reply_({ ok: true, v: VERSION_, same: asked.stamp === stampNow_(), now: Date.now() });
  var changes = asked.changes === undefined ? [] : asked.changes;
  if (!Array.isArray(changes)) return reply_({ ok: false, error: 'bad-request' });
  if (changes.length > MOST_) return reply_({ ok: false, error: 'too-many', most: MOST_ });

  var lock = LockService.getScriptLock();
  if (!lock.tryLock(25000)) return reply_({ ok: false, error: 'busy' });
  try {
    return reply_(sync_(asked, changes));
  } catch (error) {
    // Nothing is half agreed: the app keeps its changes and sends them again.
    return reply_({ ok: false, error: error.code || 'failed', detail: String(error.message || error) });
  } finally {
    lock.releaseLock();
  }
}

// ---- the quick look ----

// When the app opens it only asks "is it still like this?". The stamp has when the sheet was last updated, by a sync (the revision) or by
// hand (what onEdit noted), and its size in rows, which also shows a row that was deleted: onEdit doesn't hear of that.
// A sync that was cut off leaves WRITING behind, so the next look says no and the full sync mends it.
function stampNow_() {
  var kept = PropertiesService.getScriptProperties();
  if (kept.getProperty('WRITING')) return 'writing';
  var file = SpreadsheetApp.getActiveSpreadsheet();
  return stamp_(kept.getProperty('EPOCH'), kept.getProperty('REV'), kept.getProperty('TOUCHED'), KINDS_.map(function (kind) {
    var sheet = file.getSheetByName(TABS_[kind].name);
    return sheet ? Math.max(1, sheet.getLastRow()) : 0;
  }));
}
function stamp_(epoch, rev, touched, sizes) { return [epoch, rev || 0, touched || 0].concat(sizes).join(':'); }

function sync_(asked, changes) {
  for (var attempt = 1; ; attempt++) {
    var book = open_();
    settle_(book);
    var sent = put_(book, changes);
    if (!save_(book)) { // somebody sorted or deleted rows in this very moment
      if (attempt === 3) throw coded_('busy', 'The sheet is being edited');
      continue;
    }
    return answer_(book, asked, sent);
  }
}

// ---- the sheet, read into memory ----

// book: { tabs: { kind: { sheet, columns, rows: [{ at, cells, id }] } }, index: { id: record }, rev, now }
// An index record is { id, tab, rev, changed, deleted, into, data }. "data" is the row as the app knows it.
function open_() {
  var file = SpreadsheetApp.getActiveSpreadsheet();
  var book = { file: file, zone: file.getSpreadsheetTimeZone(), now: Date.now(), tabs: {}, index: Object.create(null), rev: 0, dirty: Object.create(null), places: Object.create(null) };
  // Read before the rows: an edit that comes after it makes the next quick look say no, and is found then.
  book.touched = PropertiesService.getScriptProperties().getProperty('TOUCHED');
  KINDS_.forEach(function (kind) { book.tabs[kind] = readTab_(file, kind); });

  var sheet = file.getSheetByName(INDEX_);
  if (!sheet) throw coded_('not-set-up', 'Choose Dhanika > Set up in the sheet');
  book.indexSheet = sheet;
  book.indexRows = sheet.getLastRow();
  if (book.indexRows > 1) sheet.getRange(2, 1, book.indexRows - 1, INDEX_COLUMNS_.length).getValues().forEach(function (v, i) {
    if (!v[0]) return;
    var id = String(v[0]);
    var data;
    try { data = JSON.parse(v[6]); } catch (error) { return; } // somebody changed the hidden tab: the row itself is agreed on again
    book.index[id] = { id: id, tab: String(v[1]), rev: Number(v[2]), changed: Number(v[3]), deleted: v[4] === true, into: String(v[5] || ''), data: data, created: Number(v[7]) };
    book.places[id] = i + 2;
    book.rev = Math.max(book.rev, Number(v[2]));
  });

  // Going back to an older version of the sheet also takes the index back. The number kept outside the sheet shows it,
  // and a new epoch tells every device to compare everything once more.
  var kept = PropertiesService.getScriptProperties();
  book.epoch = kept.getProperty('EPOCH');
  book.renamed = Object.create(null);
  var halfway = JSON.parse(kept.getProperty('RENAMED') || '{}');
  Object.keys(halfway).forEach(function (name) { book.renamed[name] = halfway[name]; });
  var known = Number(kept.getProperty('REV') || 0);
  if (!book.epoch || book.rev < known) {
    book.epoch = Utilities.getUuid();
    book.rev = Math.max(book.rev, known);
    kept.setProperty('EPOCH', book.epoch);
  }
  return book;
}

function readTab_(file, kind) {
  var tab = TABS_[kind];
  var sheet = file.getSheetByName(tab.name);
  if (!sheet) throw coded_('no-tab', tab.name);
  var values = sheet.getLastRow() ? sheet.getDataRange().getValues() : [[]];
  var titles = values[0].map(function (t) { return String(t).trim().toLowerCase(); });
  var columns = tab.columns.concat(OWN_).map(function (c) { // by its title, so columns can be moved and others added
    var at = titles.indexOf(c.title.toLowerCase());
    if (at < 0) throw coded_('no-column', tab.name + ': ' + c.title);
    return at;
  });
  var rows = [];
  var last = 1;
  values.slice(1).forEach(function (v, i) {
    var cells = columns.map(function (at) { return v[at]; });
    // An empty line, only checkboxes, or a row whose cells were cleared while its hidden ID stayed: that one counts as missing.
    if (cells.slice(0, -OWN_.length).every(function (c) { return c === false || c === null || String(c).trim() === ''; })) return;
    last = i + 2;
    rows.push({ at: i + 2, cells: cells, id: String(cells[cells.length - ID_] || '').trim(), check: String(cells[cells.length - CHECK_] || '') });
  });
  return { kind: kind, sheet: sheet, columns: columns, rows: rows, last: last, size: values.length, byId: Object.create(null) };
}

// ---- edits made by hand ----

function settle_(book) {
  KINDS_.forEach(function (kind) {
    var tab = book.tabs[kind];
    claimIds_(book, tab);
    if (kind !== 'entry') rename_(book, tab);
    names_(book, kind); // what the rows of the next tabs can point to

    tab.rows.slice().forEach(function (row) {
      var agreed = book.index[row.id];
      if (agreed && agreed.deleted) { drop_(book, tab, row); return; } // left over from a sync that was cut off
      if (isYes_(row.cells[row.cells.length - DELETE_])) {
        if (kind !== 'entry' && isUsed_(book, kind, row.id)) { check_(book, tab, row, 'Still used by transactions'); return; }
        if (agreed) agree_(book, kind, row.id, { deleted: true, data: agreed.data, changed: editedAt_(book, row) });
        drop_(book, tab, row);
        return;
      }
      var read = fromCells_(book, kind, row.cells);
      if (read.problem) { check_(book, tab, row, read.problem); return; } // the last good version stays in use
      if (kind !== 'entry') {
        var twins = tab.rows.filter(function (o) { return o !== row && key_(o.cells[0]) === key_(row.cells[0]) && (kind === 'account' || choice_(TABS_.category.columns[1], o.cells[1]) === read.data.kind); });
        if (twins.length && !(agreed && key_(agreed.data.name) === key_(read.data.name)) && (agreed || twins.some(function (o) { return book.index[o.id] || o.at < row.at; }))) { check_(book, tab, row, 'Another one has this name'); return; }
        if (kind === 'category' && agreed && agreed.data.kind !== read.data.kind && isUsed_(book, kind, row.id)) { check_(book, tab, row, 'Type can\'t change while transactions use it'); return; }
      }
      check_(book, tab, row, '');
      if (agreed && text_(read.data) === text_(only_(kind, agreed.data))) {
        // The same record under an older name: only its name is written again.
        var usual = kind === 'entry' && toCells_(book, kind, agreed.data, row);
        if (usual && TABS_.entry.columns.some(function (c, i) { return c.to && key_(usual[i]) !== key_(row.cells[i]); })) { row.cells = usual; (tab.dirty = tab.dirty || {})[row.id] = true; }
        return;
      }
      agree_(book, kind, row.id, { data: over_(agreed && agreed.data, read.data), changed: editedAt_(book, row) });
      tab.dirty = tab.dirty || {};
      tab.dirty[row.id] = true; // written back in its usual form: "food " becomes "Food"
      row.cells = toCells_(book, kind, read.data, row);
    });
    names_(book, kind);
  });
}

// onEdit notes when a row was edited. Without that, such as after a paste from a phone, it was "just now".
function editedAt_(book, row) {
  var at = Number(row.cells[row.cells.length - EDITED_]);
  var agreed = book.index[row.id];
  return at > 0 && at <= book.now && !(agreed && at <= agreed.changed) ? at : book.now;
}

// Gives rows typed by hand an ID. A copied row has the ID of the first one, so it gets its own.
function claimIds_(book, tab) {
  var groups = Object.create(null);
  tab.rows.forEach(function (row) {
    if (!row.id || (book.index[row.id] && book.index[row.id].tab !== tab.kind)) newId_(tab, row);
    (groups[row.id] = groups[row.id] || []).push(row);
  });
  Object.keys(groups).forEach(function (id) {
    var rows = groups[id];
    if (rows.length > 1) {
      var agreed = book.index[id] && !book.index[id].deleted ? text_(toCells_(book, tab.kind, book.index[id].data, { cells: [] }).map(plain_).slice(0, -OWN_.length)) : null;
      var first = rows.filter(function (r) { return agreed && text_(r.cells.map(plain_).slice(0, -OWN_.length)) === agreed; })[0] || rows[0];
      rows.forEach(function (row) { if (row !== first) newId_(tab, row); });
      tab.byId[id] = first;
    } else tab.byId[id] = rows[0];
  });
}

function newId_(tab, row) {
  row.id = Utilities.getUuid();
  row.fresh = true;
  row.cells[row.cells.length - ID_] = row.id;
  tab.byId[row.id] = row;
  (tab.dirty = tab.dirty || {})[row.id] = true;
}

// A category renamed in its tab has its new name in every transaction too, or they would point to nothing.
function rename_(book, tab) {
  var old = Object.create(null);
  tab.rows.forEach(function (row) {
    var agreed = book.index[row.id];
    if (!agreed || agreed.deleted) return;
    var read = fromCells_(book, tab.kind, row.cells).data;
    if (!read || kindOf_(tab.kind, read) !== kindOf_(tab.kind, agreed.data)) return;
    var name = read.name;
    var alone = tab.rows.filter(function (o) { return key_(o.cells[0]) === key_(name) && (tab.kind === 'account' || choice_(TABS_.category.columns[1], o.cells[1]) === read.kind); }).length === 1;
    if (alone && key_(name) !== key_(agreed.data.name)) old[kindOf_(tab.kind, agreed.data) + key_(agreed.data.name)] = { name: name, id: row.id };
  });
  if (Object.keys(old).length) renameIn_(book, tab.kind, old);
}

function renameIn_(book, kind, names) {
  // Written down before the rows are: if the script is stopped halfway and somebody renames it again, the rows still find it.
  Object.keys(names).forEach(function (from) { book.renamed[kind + ' ' + (kind === 'category' ? from.split(' ')[0] + ' ' : '') + key_(names[from].name)] = names[from].id; });
  var entries = book.tabs.entry;
  TABS_.entry.columns.forEach(function (column, i) {
    if (column.to !== kind) return;
    entries.rows.forEach(function (row) {
      var type = kind === 'category' ? (choice_(TABS_.entry.columns[2], row.cells[2]) || '') + ' ' : '';
      var to = names[type + key_(row.cells[i])];
      if (!to) return;
      row.cells[i] = to.name;
      (entries.dirty = entries.dirty || {})[row.id || (newId_(entries, row), row.id)] = true;
    });
  });
}

// ---- changes from a device ----

function put_(book, changes) {
  var sent = { refused: [], back: {}, accepted: {} };
  var order = changes.slice().sort(function (a, b) { return KINDS_.indexOf(a && a.tab) - KINDS_.indexOf(b && b.tab); });
  // A category is deleted after its transactions have moved to another one.
  order.filter(function (c) { return !(c && c.deleted && c.tab !== 'entry'); }).forEach(function (c) { putOne_(book, c, sent); });
  order.filter(function (c) { return c && c.deleted && c.tab !== 'entry'; }).forEach(function (c) { putOne_(book, c, sent); });
  return sent;
}

function putOne_(book, change, sent) {
  var refuse = function (why) { sent.refused.push({ id: change && typeof change.id === 'string' ? change.id.slice(0, 80) : '', why: why }); };
  if (!change || KINDS_.indexOf(change.tab) < 0 || typeof change.id !== 'string' || !/^[A-Za-z0-9_-]{1,80}$/.test(change.id)) return refuse('bad-record');
  var changed = Math.min(Number(change.changed), book.now); // a clock that runs ahead must not win for ever
  if (!(changed >= 0)) return refuse('bad-time');
  var kind = change.tab;
  var tab = book.tabs[kind];
  var agreed = book.index[change.id];
  if (agreed && agreed.tab !== kind) return refuse('bad-record');
  if (agreed && agreed.into) { sent.back[change.id] = true; return; } // it became part of another one

  if (JSON.stringify(change.data || {}).length > 20000) return refuse('too-big');

  var row = tab.byId[change.id];
  // The same time with other contents can't be told apart, so the sheet wins on every device. Sent twice, it is the same once.
  if (agreed && changed <= agreed.changed && !(changed === agreed.changed && !row && !agreed.deleted && !change.deleted)) {
    if (changed < agreed.changed || change.deleted !== undefined && !!change.deleted !== agreed.deleted || !change.deleted && text_(change.data) !== text_(agreed.data)) sent.back[change.id] = true;
    return;
  }

  if (change.deleted) {
    if (!agreed) { agree_(book, kind, change.id, { deleted: true, data: {}, changed: changed }); sent.accepted[change.id] = true; return; }
    if (kind !== 'entry' && isUsed_(book, kind, change.id)) { // another device used it in the meantime: it stays
      if (!agreed.deleted) agree_(book, kind, change.id, { data: agreed.data, changed: book.now });
      return;
    }
    agree_(book, kind, change.id, { deleted: true, data: agreed.data, changed: changed });
    sent.accepted[change.id] = true;
    if (row) drop_(book, tab, row);
    if (kind !== 'entry') names_(book, kind);
    return;
  }

  if (!change.data || typeof change.data !== 'object' || Array.isArray(change.data)) return refuse('bad-record');
  var data = JSON.parse(JSON.stringify(change.data));
  TABS_[kind].columns.forEach(function (c) { if (c.to && data[c.key]) data[c.key] = follow_(book, data[c.key]); });
  var why = wrong_(book, kind, change.id, data);
  if (why) return refuse(why);

  if (kind !== 'entry') {
    var twin = book.names[kind][kindOf_(kind, data) + key_(data.name)];
    if (twin && twin !== change.id) {
      if (!agreed && joins_(kind, data, book.index[twin].data)) { // two devices made "Pets" on their own: it is one
        agree_(book, kind, change.id, { deleted: true, into: twin, data: data, changed: changed });
        sent.back[change.id] = true;
        sent.back[twin] = true;
        return;
      }
      for (var n = 2; book.names[kind][kindOf_(kind, data) + key_(data.name + ' ' + n)]; n++);
      data.name = data.name + ' ' + n;
    }
    if (agreed && !agreed.deleted && key_(agreed.data.name) !== key_(data.name)) {
      var names = Object.create(null);
      names[kindOf_(kind, agreed.data) + key_(agreed.data.name)] = { name: data.name, id: change.id };
      renameIn_(book, kind, names);
    }
  }

  var made = row || { at: 0, id: change.id, cells: [], check: '' };
  made.cells = toCells_(book, kind, data, made);
  if (!row) { tab.rows.push(made); tab.byId[change.id] = made; }
  (tab.dirty = tab.dirty || {})[change.id] = true;
  made.check = '';
  made.cells[made.cells.length - CHECK_] = '';
  var read = fromCells_(book, kind, made.cells); // what the sheet makes of it is what everybody gets
  var full = over_(data, read.data || data);
  agree_(book, kind, change.id, { data: full, changed: changed });
  if (text_(full) === text_(change.data)) sent.accepted[change.id] = true;
  if (kind !== 'entry') names_(book, kind);
}

// Two with one name are one, unless that would lose money: two accounts that each hold something stay two.
function joins_(kind, data, other) {
  if (kind === 'category') return true;
  if (data.type !== other.type) return false;
  return !(data.openingMinor || data.adjustMinor) || (data.openingMinor === other.openingMinor && data.adjustMinor === other.adjustMinor);
}

function follow_(book, id) {
  for (var steps = 0; steps < 20 && book.index[id] && book.index[id].into; steps++) id = book.index[id].into;
  return id;
}

// Why a record can't be in the sheet, or null. A category or account that was deleted elsewhere comes back for it.
function wrong_(book, kind, id, data) {
  var columns = TABS_[kind].columns;
  for (var i = 0; i < columns.length; i++) {
    var c = columns[i];
    var v = data[c.key];
    if (v === undefined || v === null) {
      if (c.empty) { data[c.key] = null; continue; }
      if (c.or !== undefined) { data[c.key] = c.or; continue; }
      if (c.as === 'text') { data[c.key] = c.key === 'icon' ? null : ''; continue; }
      if (c.as === 'flag') { data[c.key] = false; continue; }
      if (c.as === 'tags') { data[c.key] = []; continue; }
      return 'missing-' + c.key;
    }
    var fine = c.as === 'money' ? isWhole_(v) && Math.abs(v) < 1e15 && (c.below || v >= 0)
      : c.as === 'number' || c.as === 'colour' ? isWhole_(v)
      : c.as === 'flag' ? typeof v === 'boolean'
      : c.as === 'choice' ? c.of.indexOf(v) >= 0
      : c.as === 'day' ? isDay_(v)
      : c.as === 'time' ? /^([01]\d|2[0-3]):[0-5]\d$/.test(v)
      : c.as === 'tags' ? Array.isArray(v) && v.every(function (t) { return typeof t === 'string'; })
      : c.as === 'name' ? typeof v === 'string' && v.trim() !== '' && v.length <= 200
      : c.as === 'text' ? typeof v === 'string' && v.length <= 5000
      : typeof v === 'string';
    if (!fine) return 'bad-' + c.key;
  }
  if (kind !== 'entry') {
    data.name = data.name.trim();
    var agreed = book.index[id];
    if (kind === 'category' && agreed && agreed.data.kind && agreed.data.kind !== data.kind && isUsed_(book, kind, id)) return 'type-in-use';
    return null;
  }
  if (data.kind === 'Transfer') {
    if (data.category !== null || !data.to || data.to === data.account) return 'bad-transfer';
  } else if (data.to !== null || !data.category) return 'bad-' + (data.category ? 'to' : 'category');
  var points = [['category', data.category], ['account', data.account], ['account', data.to]];
  for (var p = 0; p < points.length; p++) {
    var to = points[p][1];
    if (!to) continue;
    var found = book.index[to];
    if (!found || found.tab !== points[p][0] || !found.data.name) return 'unknown-' + points[p][0];
    if (points[p][0] === 'category' && found.data.kind !== data.kind) return 'bad-category';
  }
  points.forEach(function (point) { if (point[1]) revive_(book, point[0], point[1]); });
  return null;
}

function revive_(book, kind, id) {
  var found = book.index[id];
  var tab = book.tabs[kind];
  if (!found.deleted && tab.byId[id]) return;
  var data = found.data;
  var taken = book.names[kind][kindOf_(kind, data) + key_(data.name)];
  if (taken && taken !== id) { data = JSON.parse(JSON.stringify(data)); data.name += ' (back)'; }
  var row = { at: 0, id: id, cells: [], check: '' };
  row.cells = toCells_(book, kind, data, row);
  tab.rows.push(row);
  tab.byId[id] = row;
  (tab.dirty = tab.dirty || {})[id] = true;
  agree_(book, kind, id, { data: data, changed: book.now });
  names_(book, kind);
}

// ---- what is agreed ----

function agree_(book, kind, id, what) {
  var before = book.index[id];
  book.index[id] = {
    id: id, tab: kind, rev: ++book.rev, deleted: what.deleted === true, into: what.into || '', data: what.data,
    changed: before ? Math.max(what.changed, before.changed) : what.changed,
    created: before ? before.created : book.now,
  };
  book.dirty[id] = true;
}

// Names that rows can point to: { category: { "expense food": id }, account: { "cash": id } }
function names_(book, kind) {
  if (kind === 'entry') return;
  book.names = book.names || {};
  var names = book.names[kind] = Object.create(null);
  book.tabs[kind].rows.forEach(function (row) {
    var agreed = book.index[row.id];
    if (agreed && !agreed.deleted) names[kindOf_(kind, agreed.data) + key_(agreed.data.name)] = names[kindOf_(kind, agreed.data) + key_(agreed.data.name)] || row.id;
  });
}

function kindOf_(kind, data) { return kind === 'category' ? data.kind + ' ' : ''; }

function isUsed_(book, kind, id) {
  return Object.keys(book.index).some(function (i) {
    var r = book.index[i];
    return r.tab === 'entry' && !r.deleted && (kind === 'category' ? r.data.category === id : r.data.account === id || r.data.to === id);
  });
}

function drop_(book, tab, row) {
  tab.rows.splice(tab.rows.indexOf(row), 1);
  delete tab.byId[row.id];
  if (tab.dirty) delete tab.dirty[row.id];
  if (row.at) (tab.gone = tab.gone || []).push(row);
}

function check_(book, tab, row, problem) {
  if (row.check === problem) return;
  row.check = problem;
  row.cells[row.cells.length - CHECK_] = problem;
  (tab.checks = tab.checks || []).push(row);
}

// ---- between the app's values and cells ----

function toCells_(book, kind, data, row) {
  var cells = TABS_[kind].columns.map(function (c) {
    var v = data[c.key];
    if (v === null || v === undefined) return c.as === 'flag' ? false : '';
    if (c.as === 'money') return v / 100;
    if (c.as === 'day') return Utilities.parseDate(v, book.zone, 'yyyy-MM-dd');
    if (c.as === 'colour') return '#' + ('00000' + (v % 0x1000000).toString(16)).slice(-6).toUpperCase();
    if (c.as === 'tags') return v.join('; ');
    if (c.as === 'ref') return book.index[v] ? book.index[v].data.name : '';
    return v;
  });
  return cells.concat([false, row.check || '', '', row.id]);
}

// { data } or { problem }, which is shown to the person in the column "Check".
function fromCells_(book, kind, cells) {
  var data = {};
  var problem = null;
  TABS_[kind].columns.forEach(function (c, i) {
    if (problem) return;
    var v = cells[i];
    var empty = v === '' || v === null || v === undefined || (typeof v === 'string' && v.trim() === '');
    var out;
    if (empty && c.as !== 'flag') {
      if (c.empty) out = null;
      else if (c.or !== undefined) out = c.or;
      else if (c.as === 'text') out = c.key === 'icon' ? null : '';
      else if (c.as === 'tags') out = [];
      else if (c.as === 'colour') out = 0xFF8C8577;
      else { problem = c.title + ' is missing'; return; }
    } else if (c.as === 'money') {
      var n = typeof v === 'number' ? v : /^-?[\d,]+(\.\d+)?$/.test(String(v).trim()) ? Number(String(v).replace(/,/g, '')) : NaN;
      if (!isFinite(n) || Math.abs(n) >= 1e13) { problem = c.title + ' is not a number'; return; }
      if (n < 0 && !c.below) { problem = c.title + ' is below zero'; return; }
      out = Math.round(n * 100) || 0;
    } else if (c.as === 'number') {
      out = Math.round(Number(v));
      if (!isFinite(out)) { problem = c.title + ' is not a number'; return; }
    } else if (c.as === 'day') {
      out = isDate_(v) ? Utilities.formatDate(v, book.zone, 'yyyy-MM-dd') : String(v).trim();
      if (!isDay_(out)) { problem = c.title + ' is not a date'; return; }
    } else if (c.as === 'time') {
      var t = /^(\d{1,2}):(\d\d)(:\d\d)?$/.exec(isDate_(v) ? Utilities.formatDate(v, book.zone, 'HH:mm') : String(v).trim());
      if (!t || Number(t[1]) > 23 || Number(t[2]) > 59) { problem = c.title + ' is not a time like 13:30'; return; }
      out = ('0' + t[1]).slice(-2) + ':' + t[2];
    } else if (c.as === 'choice') {
      out = choice_(c, v);
      if (!out) { problem = c.title + ' can be ' + c.of.join(', '); return; }
    } else if (c.as === 'flag') {
      out = empty && c.or !== undefined && v !== false ? c.or : isYes_(v);
    } else if (c.as === 'colour') {
      var hex = /^#?([0-9a-f]{6})$/i.exec(String(v).trim());
      if (!hex) { problem = c.title + ' looks like #D9772B'; return; }
      out = 0xFF000000 + parseInt(hex[1], 16);
    } else if (c.as === 'tags') {
      out = String(v).split(/[;\n]/).map(function (t) { return t.trim(); }).filter(function (t, i, all) { return t && all.indexOf(t) === i; });
    } else if (c.as === 'ref') {
      if (c.to === 'category' && data.kind === 'Transfer') { problem = 'A transfer has no category'; return; }
      if (c.key === 'to' && data.kind !== 'Transfer') { problem = 'Only a transfer has a To account'; return; }
      out = book.names[c.to][(c.to === 'category' ? data.kind + ' ' : '') + key_(v)];
      if (!out) { // renamed, and cut off halfway
        out = book.renamed[c.to + ' ' + (c.to === 'category' ? data.kind + ' ' : '') + key_(v)];
        if (out && (!book.index[out] || book.index[out].deleted || (c.to === 'category' && book.index[out].data.kind !== data.kind))) out = null;
      }
      if (!out) { problem = 'No ' + (c.to === 'category' ? data.kind.toLowerCase() + ' category' : 'account') + ' is named "' + String(v).trim() + '"'; return; }
    } else {
      out = isDate_(v) ? Utilities.formatDate(v, book.zone, 'yyyy-MM-dd') : String(v).trim().replace(/^'(?=[='])/, ''); // the quote of safe_, if the sheet kept it
    }
    data[c.key] = out;
  });
  if (!problem && kind === 'entry') {
    if (data.kind !== 'Transfer' && !data.category) problem = 'Category is missing';
    else if (data.kind === 'Transfer' && !data.to) problem = 'To account is missing';
    else if (data.kind === 'Transfer' && data.to === data.account) problem = 'A transfer needs two accounts';
  }
  return problem ? { problem: problem } : { data: data };
}

function choice_(column, value) {
  var text = key_(value).replace(/[\s_-]/g, '');
  if (!text) return column.or;
  return column.of.filter(function (o) { return o.toLowerCase() === text; })[0];
}
function key_(text) { return String(text === null || text === undefined ? '' : text).trim().toLowerCase(); }
function isYes_(v) { return v === true || /^(true|yes|y|x|1)$/i.test(String(v).trim()); }
function isDate_(v) { return Object.prototype.toString.call(v) === '[object Date]' && !isNaN(v.getTime()); }
function isWhole_(v) { return typeof v === 'number' && isFinite(v) && Math.floor(v) === v; }
function isDay_(text) {
  var m = /^(\d{4})-(\d\d)-(\d\d)$/.exec(text);
  if (!m || Number(m[1]) < 1900) return false;
  var d = new Date(Date.UTC(Number(m[1]), Number(m[2]) - 1, Number(m[3])));
  return d.getUTCMonth() === Number(m[2]) - 1 && d.getUTCDate() === Number(m[3]);
}
function plain_(v) { return isDate_(v) ? v.getTime() : v; }

// The fields this script knows, and back over those it doesn't: a newer app may have more, and they must survive.
function only_(kind, data) {
  var out = {};
  TABS_[kind].columns.forEach(function (c) { out[c.key] = data[c.key] === undefined ? null : data[c.key]; });
  return out;
}
function over_(before, now) {
  var out = {};
  Object.keys(before || {}).forEach(function (k) { out[k] = before[k]; });
  Object.keys(now).forEach(function (k) { out[k] = now[k]; });
  return out;
}

// The same contents give the same text, whatever the order of the fields.
function text_(value) {
  if (Array.isArray(value)) return '[' + value.map(text_).join(',') + ']';
  if (value && typeof value === 'object') return '{' + Object.keys(value).sort().map(function (k) { return JSON.stringify(k) + ':' + text_(value[k]); }).join(',') + '}';
  return JSON.stringify(value === undefined ? null : value);
}

// ---- writing ----

// Rows first, then what is agreed about them. Cut off between the two, the next sync sees rows that differ and agrees on them again.
// False when rows moved since they were read: nothing was written.
function save_(book) {
  var tabs = KINDS_.map(function (kind) { return book.tabs[kind]; });
  var writes = tabs.some(function (tab) { return tab.gone || tab.checks || (tab.dirty && Object.keys(tab.dirty).length); });
  if (writes && !tabs.every(stillThere_)) return false;
  var kept = PropertiesService.getScriptProperties();
  if (writes || Object.keys(book.dirty).length) {
    kept.setProperty('WRITING', String(book.now));
    var renamed = JSON.stringify(book.renamed);
    if (renamed !== '{}' && renamed.length < 2500) kept.setProperty('RENAMED', renamed); // a property holds 9 KB
  }
  // A deletion is agreed first: with the row gone and nothing agreed, it would look like an accident.
  saveIndex_(book, function (record) { return record.deleted; });
  tabs.forEach(saveTab_);
  saveIndex_(book, function () { return true; });
  kept.setProperty('REV', String(book.rev));
  kept.deleteProperty('RENAMED');
  kept.deleteProperty('WRITING');
  return true;
}

function stillThere_(tab) {
  var rows = tab.rows.concat(tab.gone || []).filter(function (r) { return r.at; });
  if (!rows.length) return true;
  var most = Math.max.apply(null, rows.map(function (r) { return r.at; }));
  if (tab.sheet.getLastRow() < most) return false;
  var ids = tab.sheet.getRange(1, tab.columns[tab.columns.length - 1] + 1, most, 1).getValues();
  return rows.every(function (r) {
    var now = String(ids[r.at - 1][0] || '').trim();
    return now === r.id || (now === '' && tab.dirty && tab.dirty[r.id]) || (tab.dirty && tab.dirty[r.id] && rows.some(function (o) { return o.id === now; }));
  });
}

// What changed is written in place, what is gone is removed, and what is new goes in by its date, newest first.
// Nothing is sorted: rows that jump while somebody types would be worse than one that is out of order. The menu can sort.
function saveTab_(tab) {
  var dirty = tab.dirty || {};
  var at = function (r) { return r.at; };
  var down = function (a, b) { return a.at - b.at; };
  runs_(tab.rows.filter(function (r) { return r.at && dirty[r.id]; }).sort(down), at).forEach(function (rows) { writeRows_(tab, rows); });
  runs_(tab.rows.filter(function (r) { return r.at && r.fresh; }).sort(down), at).forEach(function (rows) { format_(tab.sheet, tab.kind, tab.columns, rows[0].at, rows.length); });
  (tab.checks || []).forEach(function (r) {
    if (r.at && tab.byId[r.id] === r && !dirty[r.id]) tab.sheet.getRange(r.at, tab.columns[tab.columns.length - CHECK_] + 1, 1, 1).setValues([[r.check]]);
  });

  // From the bottom up, so the rows above keep their places.
  runs_((tab.gone || []).sort(down), at).reverse().forEach(function (rows) {
    if (rows.length >= tab.sheet.getMaxRows() - 1) tab.sheet.insertRowsAfter(tab.sheet.getMaxRows(), 20); // a sheet keeps one row that isn't frozen
    tab.sheet.deleteRows(rows[0].at, rows.length);
    tab.rows.forEach(function (r) { if (r.at > rows[0].at) r.at -= rows.length; });
    tab.last -= rows.length;
    tab.size -= rows.length;
  });

  var added = tab.rows.filter(function (r) { return !r.at; });
  if (!added.length) return;
  var old = tab.rows.filter(function (r) { return r.at; }).sort(down);
  var end = Math.max(1, old.length ? old[old.length - 1].at : 1) + 1;
  var groups = {};
  if (tab.kind === 'entry') added.sort(function (a, b) { return later_(a, b) ? -1 : later_(b, a) ? 1 : 0; });
  added.forEach(function (r) {
    var below = tab.kind === 'entry' && old.filter(function (o) { return isDate_(o.cells[0]) && !later_(o, r); })[0];
    var place = below ? below.at : end;
    (groups[place] = groups[place] || []).push(r);
  });
  var places = Object.keys(groups).map(Number).sort(function (a, b) { return b - a; });
  if (places.length > 30) { groups = {}; groups[end] = added; places = [end]; } // a long time offline: one write, and not in order
  places.forEach(function (place) {
    var rows = groups[place];
    if (place < end) tab.sheet.insertRowsBefore(place, rows.length);
    else {
      var need = end - 1 + rows.length - tab.sheet.getMaxRows();
      if (need > 0) tab.sheet.insertRowsAfter(tab.sheet.getMaxRows(), need + 100);
    }
    rows.forEach(function (r, i) { r.at = place + i; });
    tab.size = place < end ? tab.size + rows.length : Math.max(tab.size, end - 1 + rows.length);
    format_(tab.sheet, tab.kind, tab.columns, place, rows.length);
    writeRows_(tab, rows);
  });
}

function later_(a, b) { // by day, then by time. A row without a time is the earliest of its day.
  var one = a.cells[0].getTime(), other = b.cells[0].getTime();
  return one > other || (one === other && String(a.cells[1]) > String(b.cells[1]));
}

// Only the columns that are ours, so what somebody keeps beside them stays.
function writeRows_(tab, rows) {
  var order = tab.columns.map(function (at, i) { return { at: at, i: i }; }).sort(function (a, b) { return a.at - b.at; });
  runs_(order, function (c) { return c.at; }).forEach(function (columns) {
    tab.sheet.getRange(rows[0].at, columns[0].at + 1, rows.length, columns.length).setValues(rows.map(function (row) {
      return columns.map(function (c) { return safe_(row.cells[c.i]); });
    }));
  });
}

// A note such as "=1+1" stays a note. The sheet takes the quote as "this is text" and doesn't keep it.
function safe_(v) { return typeof v === 'string' && /^[=']/.test(v) ? "'" + v : v; }

// Neighbours together: one write for many rows is much faster than many writes.
function runs_(list, place) {
  var runs = [];
  list.forEach(function (item) {
    var run = runs[runs.length - 1];
    if (run && place(item) === place(run[run.length - 1]) + 1) run.push(item); else runs.push([item]);
  });
  return runs;
}

function saveIndex_(book, which) {
  var ids = Object.keys(book.dirty).filter(function (id) { return which(book.index[id]); });
  if (!ids.length) return;
  var line = function (id) { var r = book.index[id]; return [r.id, r.tab, r.rev, r.changed, r.deleted, r.into, JSON.stringify(r.data), r.created]; };
  var known = ids.filter(function (id) { return book.places[id]; }).sort(function (a, b) { return book.places[a] - book.places[b]; });
  runs_(known, function (id) { return book.places[id]; }).forEach(function (run) {
    book.indexSheet.getRange(book.places[run[0]], 1, run.length, INDEX_COLUMNS_.length).setValues(run.map(line));
  });
  var fresh = ids.filter(function (id) { return !book.places[id]; });
  if (fresh.length) {
    var need = book.indexRows + fresh.length - book.indexSheet.getMaxRows();
    if (need > 0) book.indexSheet.insertRowsAfter(book.indexSheet.getMaxRows(), need + 200);
    book.indexSheet.getRange(book.indexRows + 1, 1, fresh.length, 2).setNumberFormat('@');
    book.indexSheet.getRange(book.indexRows + 1, 6, fresh.length, 2).setNumberFormat('@');
    book.indexSheet.getRange(book.indexRows + 1, 1, fresh.length, INDEX_COLUMNS_.length).setValues(fresh.map(line));
    fresh.forEach(function (id, i) { book.places[id] = book.indexRows + 1 + i; });
    book.indexRows += fresh.length;
  }
  ids.forEach(function (id) { delete book.dirty[id]; });
}

// ---- the answer ----

function answer_(book, asked, sent) {
  var again = asked.epoch !== book.epoch || !(Number(asked.since) >= 0) || Number(asked.since) > book.rev;
  var since = again ? 0 : Number(asked.since);
  var all = Object.keys(book.index).map(function (id) { return book.index[id]; });
  var news = all.filter(function (r) { return r.rev > since; }).sort(function (a, b) { return a.rev - b.rev; });
  var page = news.slice(0, PAGE_);
  var more = news.length > PAGE_;
  var out = {};
  page.forEach(function (r) { if (!sent.accepted[r.id]) out[r.id] = r; });
  Object.keys(sent.back).forEach(function (id) { if (book.index[id]) out[id] = book.index[id]; });

  var missing = all.filter(function (r) { return !r.deleted && !book.tabs[r.tab].byId[r.id]; });
  var checks = KINDS_.reduce(function (n, kind) { return n + book.tabs[kind].rows.filter(function (r) { return r.check; }).length; }, 0);
  var reply = {
    ok: true, v: VERSION_, epoch: book.epoch, again: again && asked.epoch !== undefined && asked.epoch !== null,
    rev: more ? page[page.length - 1].rev : book.rev, more: more, now: book.now,
    records: Object.keys(out).map(function (id) {
      var r = out[id];
      var record = { tab: r.tab, id: r.id, changed: r.changed, data: r.data };
      if (r.deleted) { record.deleted = true; delete record.data; }
      if (r.into) record.into = follow_(book, r.into);
      return record;
    }),
    refused: sent.refused,
    missing: missing.map(function (r) { return { tab: r.tab, id: r.id }; }).slice(0, PAGE_), // rows that are gone from the sheet. The app asks before it deletes.
    checks: checks,
    totals: totals_(all),
    stamp: more ? null : stamp_(book.epoch, book.rev, book.touched, KINDS_.map(function (kind) { return book.tabs[kind].size; })),
  };
  if (!more) noteDevice_(book, asked, reply);
  return reply;
}

// What the app compares with its own numbers before it says "in sync".
function totals_(records) {
  var t = { categories: 0, accounts: 0, entries: 0, expense: 0, income: 0, transfer: 0 };
  records.forEach(function (r) {
    if (r.deleted) return;
    if (r.tab === 'category') t.categories++;
    else if (r.tab === 'account') t.accounts++;
    else { t.entries++; t[r.data.kind.toLowerCase()] += r.data.amountMinor; }
  });
  return t;
}

function noteDevice_(book, asked, reply) {
  var sheet = book.file.getSheetByName(DEVICES_);
  if (!sheet) return;
  var name = String(asked.device || 'A device').replace(/^[=+\-@'\s]+/, '').slice(0, 60) || 'A device';
  var values = sheet.getLastRow() > 1 ? sheet.getRange(2, 1, sheet.getLastRow() - 1, 1).getValues() : [];
  var at = values.map(function (v) { return String(v[0]); }).indexOf(name);
  sheet.getRange(at < 0 ? values.length + 2 : at + 2, 1, 1, 4).setValues([[name, new Date(book.now), reply.totals.entries,
    reply.refused.length ? reply.refused.length + ' not accepted' : reply.missing.length ? reply.missing.length + ' rows missing' : reply.checks ? reply.checks + ' rows to check' : 'In sync']]);
}

function reply_(data) { return ContentService.createTextOutput(JSON.stringify(data)).setMimeType(ContentService.MimeType.JSON); }
function coded_(code, message) { var e = new Error(message); e.code = code; return e; }
function same_(a, b) { // takes as long for a nearly right key as for a wrong one
  var differs = a.length ^ b.length;
  for (var i = 0; i < b.length; i++) differs |= a.charCodeAt(i % (a.length || 1)) ^ b.charCodeAt(i);
  return differs === 0;
}
