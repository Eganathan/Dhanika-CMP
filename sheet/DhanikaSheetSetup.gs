// The menu in the sheet, the tabs and how they look. Nothing here runs when the app syncs, except format_ and onEdit.

function onOpen() {
  SpreadsheetApp.getUi().createMenu('Dhanika')
    .addItem('Set up, or repair', 'setUp')
    .addItem('Connect a device', 'connect')
    .addItem('Sort by date', 'sortByDate')
    .addSeparator()
    .addItem('Test this sheet', 'testThisSheet')
    .addItem('Change the Web app URL', 'changeAddress')
    .addItem('Disconnect every device', 'newKey')
    .addToUi();
}

// Notes when somebody edits a row, so the newest change wins and not the last one to sync. The script's own writes don't come here.
function onEdit(e) {
  var sheet = e.range.getSheet();
  var kind = KINDS_.filter(function (k) { return TABS_[k].name === sheet.getName(); })[0];
  if (!kind) return;
  PropertiesService.getScriptProperties().setProperty('TOUCHED', String(Date.now()) + '-' + Math.floor(Math.random() * 1e6)); // for the quick look
  var first = Math.max(2, e.range.getRow());
  var count = e.range.getLastRow() - first + 1;
  if (count < 1) return;
  var titles = sheet.getRange(1, 1, 1, sheet.getLastColumn()).getValues()[0];
  var at = titles.indexOf('Edited');
  if (at < 0) return;
  var now = Date.now();
  var stamps = [];
  for (var i = 0; i < count; i++) stamps.push([now]);
  sheet.getRange(first, at + 1, count, 1).setValues(stamps);
}

// Safe to run again: it adds what is missing and deletes nothing.
function setUp() {
  var file = SpreadsheetApp.getActiveSpreadsheet();
  var first = !file.getSheetByName(INDEX_) && file.getSheets().length === 1 && file.getSheets()[0].getLastRow() === 0 ? file.getSheets()[0] : null;
  var kinds = ['entry', 'category', 'account'];
  kinds.forEach(function (kind) { if (!file.getSheetByName(TABS_[kind].name)) file.insertSheet(TABS_[kind].name, file.getSheets().length); }); // all of them first: the lists to pick from are in each other
  kinds.forEach(function (kind) { setUpTab_(file, kind); });
  setUpMonth_(file);
  setUpYear_(file);
  if (!file.getSheetByName(DEVICES_)) {
    var devices = file.insertSheet(DEVICES_, file.getSheets().length);
    devices.getRange(1, 1, 1, 4).setValues([['Device', 'Last sync', 'Transactions', 'Result']]);
    devices.getRange(2, 2, 50, 1).setNumberFormat('d mmm yyyy, hh:mm');
    look_(devices, 4, [180, 170, 110, 200]);
  }
  if (!file.getSheetByName(INDEX_)) {
    var index = file.insertSheet(INDEX_, file.getSheets().length);
    index.getRange(1, 1, 1, INDEX_COLUMNS_.length).setValues([INDEX_COLUMNS_]);
    index.protect().setDescription('Dhanika needs this tab as it is').setWarningOnly(true);
    index.hideSheet();
  }
  if (!keyHere_()) makeKey_();
  if (first) file.deleteSheet(first); // the empty one a new file starts with
}

function setUpTab_(file, kind) {
  var tab = TABS_[kind];
  var all = tab.columns.concat(OWN_);
  var sheet = file.getSheetByName(tab.name);
  var titles = sheet.getLastColumn() ? sheet.getRange(1, 1, 1, sheet.getLastColumn()).getValues()[0].map(function (t) { return String(t).trim().toLowerCase(); }) : [];
  var width = titles.length;
  var columns = all.map(function (c) {
    var at = titles.indexOf(c.title.toLowerCase());
    if (at >= 0) return at;
    if (width + 1 > sheet.getMaxColumns()) sheet.insertColumnsAfter(sheet.getMaxColumns(), 1);
    sheet.getRange(1, width + 1, 1, 1).setValues([[c.title]]);
    return width++;
  });
  look_(sheet, width, null);
  if (!sheet.getProtections(SpreadsheetApp.ProtectionType.RANGE).length) sheet.getRange(1, 1, 1, width).protect().setDescription('Dhanika finds its columns by these names').setWarningOnly(true); // asks first, and lets you
  format_(sheet, kind, columns, 2, sheet.getMaxRows() - 1, true);
  all.forEach(function (c, i) {
    sheet.setColumnWidth(columns[i] + 1, c.key === 'note' ? 260 : c.title === 'Check' ? 220 : c.as === 'ref' || c.as === 'name' || c.as === 'tags' ? 150 : 110);
    if (c.as === 'stamp' || c.as === 'id') sheet.hideColumns(columns[i] + 1);
  });
}

// How each column looks, and the lists to pick from. Typing something else is allowed: "Check" then says what is wrong.
function format_(sheet, kind, columns, from, count, blank) {
  var all = TABS_[kind].columns.concat(OWN_);
  if (count < 1) return;
  sheet.getRange(from, 1, count, Math.max.apply(null, columns) + 1).setBackground(null).setFontColor(null).setFontWeight('normal');
  all.forEach(function (c, i) {
    var range = sheet.getRange(from, columns[i] + 1, count, 1);
    range.setNumberFormat(c.as === 'money' ? '#,##0.00' : c.as === 'day' ? 'd mmm yyyy' : c.as === 'number' || c.as === 'stamp' ? '0' : c.as === 'flag' ? 'General' : '@');
    range.setHorizontalAlignment(c.as === 'money' || c.as === 'number' ? 'right' : 'left');
    if (c.as === 'choice') range.setDataValidation(SpreadsheetApp.newDataValidation().requireValueInList(c.of, true).setAllowInvalid(true).build());
    if (c.as === 'ref') range.setDataValidation(SpreadsheetApp.newDataValidation().requireValueInRange(sheet.getParent().getSheetByName(TABS_[c.to].name).getRange('A2:A'), true).setAllowInvalid(true).build());
    if (c.as === 'flag' && !blank) range.setDataValidation(SpreadsheetApp.newDataValidation().requireCheckbox().build());
    if (c.title === 'Check') range.setFontColor('#B3261E');
  });
}

function look_(sheet, width, widths) {
  sheet.setFrozenRows(1);
  sheet.setHiddenGridlines(true);
  sheet.getRange(1, 1, 1, width).setBackground('#1F2A44').setFontColor('#FFFFFF').setFontWeight('bold');
  (widths || []).forEach(function (w, i) { sheet.setColumnWidth(i + 1, w); });
}

// One list of transactions, and views that read it. A view holds formulas only, so nothing in it can be lost.
// Change the date in B1 to see another month.
function setUpMonth_(file) {
  if (file.getSheetByName('Month')) return;
  var s = file.insertSheet('Month', 0);
  var T = 'Transactions!';
  var between = T + '$A$2:$A,">="&$B$2,' + T + '$A$2:$A,"<="&$B$3';
  s.getRange('A1:A6').setValues([['Month'], ['From'], ['To'], ['Income'], ['Spent'], ['Left over']]);
  s.getRange('B1').setFormula('=TODAY()');
  s.getRange('B2').setFormula('=EOMONTH($B$1,-1)+1');
  s.getRange('B3').setFormula('=EOMONTH($B$1,0)');
  s.getRange('B4').setFormula('=SUMIFS(' + T + '$D$2:$D,' + T + '$C$2:$C,"Income",' + between + ')');
  s.getRange('B5').setFormula('=SUMIFS(' + T + '$D$2:$D,' + T + '$C$2:$C,"Expense",' + between + ')');
  s.getRange('B6').setFormula('=B4-B5');
  var days = 'where A >= date \'"&TEXT($B$2,"yyyy-mm-dd")&"\' and A <= date \'"&TEXT($B$3,"yyyy-mm-dd")&"\'';
  s.getRange('A8:B8').setValues([['Where it went', 'Spent']]);
  s.getRange('A9').setFormula('=IFERROR(QUERY(' + T + '$A$2:$I,"select E, sum(D) ' + days + ' and C = \'Expense\' group by E order by sum(D) desc label sum(D) \'\'",0),"Nothing yet")');
  s.getRange('D1:I1').setValues([['Date', 'Type', 'Amount', 'Category', 'Account', 'Note']]);
  s.getRange('D2').setFormula('=IFERROR(QUERY(' + T + '$A$2:$I,"select A, C, D, E, F, H ' + days + ' order by A desc",0),"Nothing yet")');
  s.getRange('B1').setNumberFormat('mmmm yyyy');
  s.getRange('B2:B3').setNumberFormat('d mmm yyyy');
  s.getRange('B4:B6').setNumberFormat('#,##0.00');
  s.getRange('B9:B').setNumberFormat('#,##0.00');
  s.getRange('D2:D').setNumberFormat('d mmm yyyy');
  s.getRange('F2:F').setNumberFormat('#,##0.00');
  look_(s, 2, [150, 140, 30, 110, 90, 110, 140, 130, 280]);
  s.setFrozenRows(0);
  ['A8:B8', 'D1:I1'].forEach(function (a) { s.getRange(a).setBackground('#1F2A44').setFontColor('#FFFFFF').setFontWeight('bold'); });
  s.getRange('A6:B6').setFontWeight('bold');
}

function setUpYear_(file) {
  if (file.getSheetByName('Year')) return;
  var s = file.insertSheet('Year', 1);
  var T = 'Transactions!';
  s.getRange('A1:D1').setValues([['Month', 'Income', 'Spent', 'Left over']]);
  s.getRange('F1').setValues([['Year']]);
  s.getRange('G1').setFormula('=YEAR(TODAY())');
  for (var m = 1; m <= 12; m++) {
    var row = m + 1;
    var sum = function (type) { return '=SUMIFS(' + T + '$D$2:$D,' + T + '$C$2:$C,"' + type + '",' + T + '$A$2:$A,">="&$A' + row + ',' + T + '$A$2:$A,"<="&EOMONTH($A' + row + ',0))'; };
    s.getRange('A' + row).setFormula('=DATE($G$1,' + m + ',1)');
    s.getRange('B' + row).setFormula(sum('Income'));
    s.getRange('C' + row).setFormula(sum('Expense'));
    s.getRange('D' + row).setFormula('=B' + row + '-C' + row);
  }
  s.getRange('A14').setValues([['Total']]);
  ['B', 'C', 'D'].forEach(function (c) { s.getRange(c + '14').setFormula('=SUM(' + c + '2:' + c + '13)'); });
  s.getRange('A2:A13').setNumberFormat('mmmm');
  s.getRange('B2:D14').setNumberFormat('#,##0.00');
  look_(s, 4, [130, 120, 120, 120, 30, 60, 80]);
  s.getRange('A14:D14').setFontWeight('bold');
}

function sortByDate() {
  var sheet = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(TABS_.entry.name);
  var titles = sheet.getRange(1, 1, 1, sheet.getLastColumn()).getValues()[0];
  if (sheet.getLastRow() > 2) sheet.getRange(2, 1, sheet.getLastRow() - 1, sheet.getLastColumn())
    .sort([{ column: titles.indexOf('Date') + 1, ascending: false }, { column: titles.indexOf('Time') + 1, ascending: false }]);
}

// ---- connecting ----

var QR_PAGE_ = 'https://tools.eknath.dev/tools/barcode/play/#type=qr&mode=present&text=';

function makeKey_() {
  var bytes = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, Utilities.getUuid() + Utilities.getUuid());
  var key = Utilities.base64EncodeWebSafe(bytes).slice(0, 22);
  var kept = PropertiesService.getScriptProperties();
  kept.setProperty('KEY', key);
  kept.setProperty('KEY_SHEET', SpreadsheetApp.getActiveSpreadsheet().getId());
  return key;
}

// The key, only if it was made for this sheet. A copy of a sheet keeps the script's settings, the key and the
// address included: a copy, such as one of the template, makes its own key and finds its own address.
function keyHere_() {
  var kept = PropertiesService.getScriptProperties();
  var key = kept.getProperty('KEY');
  var here = SpreadsheetApp.getActiveSpreadsheet().getId(), made = kept.getProperty('KEY_SHEET');
  if (key && !made) { kept.setProperty('KEY_SHEET', here); return key; } // a key from before keys had a sheet: it belongs here
  return key && made === here ? key : null;
}

// The address of this script's web app. Google often gives only the /dev address, which the app can't use: then the person pastes it, once.
function ownAddress_() {
  try { var url = ScriptApp.getService().getUrl(); return url && connectionCode_(url, 'x') ? url : null; } catch (e) { return null; }
}

// The address without what is always the same, and the key: short enough for a QR code that a phone reads easily.
function connectionCode_(address, key) {
  var path = /^https:\/\/script\.google\.com\/((?:a\/)?macros\/(?:[A-Za-z0-9.-]+\/)?s\/[A-Za-z0-9_-]+)\/exec$/.exec(address);
  return path ? 'dhanika:' + path[1] + ':' + key : null;
}

function connect() {
  var ui = SpreadsheetApp.getUi();
  var kept = PropertiesService.getScriptProperties();
  if (!keyHere_()) { kept.deleteProperty('ADDRESS'); setUp(); }
  var address = kept.getProperty('ADDRESS') || ownAddress_();
  if (address) kept.setProperty('ADDRESS', address);
  if (!address) {
    var asked = ui.prompt('Connect a device', 'Paste the Web app URL that Deploy showed. It ends in /exec. Not deployed yet? Extensions > Apps Script > Deploy > New deployment > Web app, with access for Anyone.', ui.ButtonSet.OK_CANCEL);
    if (asked.getSelectedButton() !== ui.Button.OK) return;
    address = asked.getResponseText().trim();
    if (!connectionCode_(address, 'x')) { ui.alert('That is not the Web app URL. It starts with https://script.google.com/ and ends in /exec.'); return; }
    kept.setProperty('ADDRESS', address);
  }
  var code = connectionCode_(address, keyHere_());
  ui.showModalDialog(HtmlService.createHtmlOutput(connectPage_(code)).setWidth(420).setHeight(330), 'Connect a device');
}

// The QR code is drawn by tools.eknath.dev. What is after # stays in the browser: the page gets the code, its server never does.
function connectPage_(code) {
  return '<div style="font:15px/1.5 Arial,sans-serif;color:#1F2A44">' +
    '<p>Copy this code into Dhanika:</p>' +
    '<textarea readonly rows="4" aria-label="Connection code" onfocus="this.select()" style="width:100%;box-sizing:border-box;font:13px monospace">' + code + '</textarea>' +
    '<p>On a phone: <a href="' + QR_PAGE_ + encodeURIComponent(code) + '" target="_blank" rel="noopener noreferrer">show it as a QR code</a>, point the phone\'s camera at it, copy the text and paste it in Dhanika.</p>' +
    '<p><b>Keep it to yourself.</b> Whoever has it can read and change what is in this sheet.</p></div>';
}

// For when the web app was deployed again and has another address.
function changeAddress() {
  PropertiesService.getScriptProperties().deleteProperty('ADDRESS');
  connect();
}

function newKey() {
  var ui = SpreadsheetApp.getUi();
  if (ui.alert('Disconnect every device?', 'Each one needs a new connection code. Nothing in the sheet changes.', ui.ButtonSet.OK_CANCEL) !== ui.Button.OK) return;
  makeKey_();
  ui.alert('Done. Choose "Connect a device" for a new code.');
}

// Checks on real Google what the tests on a computer can only assume. It uses a tab of its own and removes it.
function testThisSheet() {
  var file = SpreadsheetApp.getActiveSpreadsheet();
  var zone = file.getSpreadsheetTimeZone();
  var sheet = file.insertSheet('Dhanika test', file.getSheets().length);
  var wrong = [];
  try {
    var texts = ['plain', '=1+1', "'quoted'", '007', '1-2', '13:30', 'TRUE', '+91 98', '2026-12-17', '1e5', '₹ अ 😀', 'two\nlines', '-5'];
    sheet.getRange(1, 1, texts.length, 1).setNumberFormat('@').setValues(texts.map(function (t) { return [safe_(t)]; }));
    sheet.getRange(1, 1, texts.length, 1).getValues().forEach(function (v, i) { if (v[0] !== texts[i]) wrong.push('text ' + JSON.stringify(texts[i]) + ' became ' + JSON.stringify(v[0])); });
    var days = ['2026-01-01', '2026-03-29', '2026-10-25', '2024-02-29', '1999-12-31'];
    sheet.getRange(1, 2, days.length, 1).setValues(days.map(function (d) { return [Utilities.parseDate(d, zone, 'yyyy-MM-dd')]; }));
    sheet.getRange(1, 2, days.length, 1).getValues().forEach(function (v, i) { var d = isDate_(v[0]) ? Utilities.formatDate(v[0], zone, 'yyyy-MM-dd') : String(v[0]); if (d !== days[i]) wrong.push('day ' + days[i] + ' became ' + d); });
    var sums = [0.1, 0.29, 1234567.89, 99999999.99];
    sheet.getRange(1, 3, sums.length, 1).setValues(sums.map(function (n) { return [n]; }));
    sheet.getRange(1, 3, sums.length, 1).getValues().forEach(function (v, i) { if (Math.round(v[0] * 100) !== Math.round(sums[i] * 100)) wrong.push('amount ' + sums[i] + ' became ' + v[0]); });
    ['Month', 'Year'].forEach(function (name) {
      var tab = file.getSheetByName(name);
      if (!tab) return;
      tab.getDataRange().getDisplayValues().forEach(function (row) { row.forEach(function (v) { if (/^#(ERROR|REF|NAME|VALUE|N\/A)/.test(v)) wrong.push(name + ' shows ' + v); }); });
    });
  } finally {
    file.deleteSheet(sheet);
  }
  SpreadsheetApp.getUi().alert(wrong.length ? 'Something differs:\n\n' + wrong.join('\n') : 'Everything works as expected.');
}
