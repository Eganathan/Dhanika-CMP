/** @OnlyCurrentDoc */ // reads this one sheet only

// For moving an old budget sheet, with a tab for each month, into Dhanika. Paste this file into the Apps Script of the OLD sheet
// (Extensions > Apps Script there), not into Dhanika's sheet. It changes nothing in the old sheet: it only adds the tab "For Dhanika".
//
// In each month tab it looks for the expenses (a list with an Item and an Amount column, or under a heading "Expenses") and the
// income (under a heading "Income"). Every line becomes one transaction, in the columns of Dhanika's Transactions tab.
// Check the tab, then copy its rows into Dhanika's sheet. See README.md, "Moving an old sheet".

var MOVE_TAB_ = 'For Dhanika';
var MOVE_TAG_ = 'Old sheet';
var MONTHS_ = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];

function onOpen() {
  SpreadsheetApp.getUi().createMenu('Move to Dhanika').addItem('List what would move', 'listForDhanika').addToUi();
}

function listForDhanika() {
  var file = SpreadsheetApp.getActiveSpreadsheet();
  var zone = file.getSpreadsheetTimeZone();
  var rows = [];
  var months = [];
  var skipped = [];
  file.getSheets().forEach(function (sheet) {
    var name = sheet.getName();
    if (name === MOVE_TAB_) return;
    var month = monthOf_(name);
    if (!month || sheet.isSheetHidden()) { skipped.push(name); return; }
    var found = readMonth_(sheet, month, zone);
    if (!found.length) { skipped.push(name + ' (nothing found)'); return; }
    var spent = 0, got = 0;
    found.forEach(function (r) { if (r[2] === 'Expense') spent += r[3]; else got += r[3]; });
    months.push([month.year, month.index, name + ': spent ' + round_(spent) + ', received ' + round_(got) + ', lines ' + found.length]);
    rows = rows.concat(found);
  });
  rows.sort(function (a, b) { return b[0] - a[0]; }); // newest first, as in Dhanika

  var out = file.getSheetByName(MOVE_TAB_) || file.insertSheet(MOVE_TAB_);
  out.clear();
  var titles = ['Date', 'Time', 'Type', 'Amount', 'Category', 'Account', 'To account', 'Note', 'Tags', 'From', 'Check'];
  out.getRange(1, 1, 1, titles.length).setValues([titles]).setFontWeight('bold');
  if (rows.length) {
    out.getRange(2, 1, rows.length, titles.length).setValues(rows);
    out.getRange(2, 1, rows.length, 1).setNumberFormat('d mmm yyyy');
    out.getRange(2, 4, rows.length, 1).setNumberFormat('#,##0.00');
  }
  out.setFrozenRows(1);
  file.setActiveSheet(out);

  months.sort(function (a, b) { return a[0] - b[0] || a[1] - b[1]; });
  SpreadsheetApp.getUi().alert('Transactions found: ' + rows.length + '\n\n' + months.map(function (m) { return m[2]; }).join('\n') +
    '\n\nCompare these totals with your months. Not read: ' + (skipped.join(', ') || 'none') +
    '.\n\nIf it looks right, copy columns A to I, from row 2 down, into the Transactions tab of Dhanika\'s sheet, below its last row.');
}

// "Dec 2025", "December-25", "dec25", "2025 Dec": null when a tab isn't a month.
function monthOf_(name) {
  var text = String(name).toLowerCase();
  var at = -1;
  MONTHS_.forEach(function (m, i) { if (at < 0 && new RegExp('(^|[^a-z])' + m).test(text)) at = i; });
  var year = /(^|\D)(20\d\d|\d\d)(\D|$)/.exec(text);
  if (at < 0 || !year) return null;
  var y = Number(year[2]);
  return { year: y < 100 ? 2000 + y : y, index: at };
}

// One row for each line: the columns of Dhanika's Transactions, the cell it came from, and what to check.
function readMonth_(sheet, month, zone) {
  var values = sheet.getDataRange().getValues();
  var rows = [];
  var first = new Date(month.year, month.index, 1);
  var key = function (v) { return String(v === null || v === undefined ? '' : v).trim().toLowerCase(); };
  var cell = function (r, c) { return sheet.getName() + '!' + columnName_(c + 1) + (r + 1); };
  var used = {};

  var line = function (r, c, type, amount, note, date, category) {
    if (used[r + ':' + c]) return;
    used[r + ':' + c] = true;
    var check = [];
    var day = dayOf_(date, month);
    if (!day) { day = first; check.push('date is the 1st of the month'); }
    else if (day.getFullYear() !== month.year || day.getMonth() !== month.index) check.push('date is outside ' + sheet.getName());
    rows.push([day, '', type, round_(amount), category, 'Cash', '', String(note).trim(), MOVE_TAG_, cell(r, c), check.join('; ')]);
  };

  // The expense lists: a row of titles with Item and Amount, or the heading "Expenses" with the item in its column and the amount beside it.
  values.forEach(function (row, r) {
    row.forEach(function (v, c) {
      var title = key(v);
      var table = /^items?$/.test(title) || title === 'expenses';
      if (!table) return;
      var above = [r - 1, r - 2].map(function (i) { return i >= 0 ? key(values[i][c]) + ' ' + key(values[i][c + 1]) : ''; }).join(' ');
      if (/home/.test(title + ' ' + above)) return; // its total is one line of the main list already
      var heads = values[r].map(key);
      var near = function (re, from) { for (var i = from; i < Math.min(heads.length, from + 6); i++) if (re.test(heads[i])) return i; return -1; };
      var amount = near(/amount|^amt$|cost|price/, c + 1);
      var date = near(/date|day/, c + 1);
      var note = near(/note|remark/, c + 1);
      var income = near(/income/, c + 1);
      if (title === 'expenses' && amount < 0) { // only a heading: the titles may be on the next row
        var next = (values[r + 1] || []).map(key);
        if (/^items?$/.test(next[c])) return; // that row is read as its own table
        amount = c + 1;
      }
      if (amount < 0) return;
      var blank = 0;
      for (var i = r + 1; i < values.length && blank < 2; i++) {
        var name = values[i][c];
        var n = key(name);
        if (n === '' && !(Number(values[i][amount]) > 0)) { blank++; continue; }
        blank = 0;
        if (/^total|^income$|^liab|^invest|^pending|^debt|^safety/.test(n)) break;
        if (Number(values[i][amount]) > 0) line(i, amount, 'Expense', Number(values[i][amount]), [name, note >= 0 ? values[i][note] : ''].filter(String).join(' — '), date >= 0 ? values[i][date] : null, 'Other');
        if (income >= 0 && Number(values[i][income]) > 0) line(i, income, 'Income', Number(values[i][income]), name, date >= 0 ? values[i][date] : null, 'Other income');
      }
    });
  });

  // The income block: a heading "Income" with lines of a name and an amount. What is carried over and the totals are not income.
  values.forEach(function (row, r) {
    row.forEach(function (v, c) {
      if (key(v) !== 'income') return;
      for (var i = r + 1; i < Math.min(values.length, r + 15); i++) {
        var name = key(values[i][c]);
        if (/^total|^liab|^invest|^expenses|cash in hand/.test(name)) break;
        if (!name || /opening|balance|carried|previous/.test(name)) continue;
        for (var j = c + 1; j < Math.min(values[i].length, c + 4); j++) {
          if (Number(values[i][j]) > 0) { line(i, j, 'Income', Number(values[i][j]), values[i][c], null, /salary|pay/.test(name) ? 'Salary' : 'Other income'); break; }
        }
      }
    });
  });
  return rows;
}

// A date cell, or text such as 5/3/24, read as day, then month, as in India.
function dayOf_(v, month) {
  if (Object.prototype.toString.call(v) === '[object Date]') return isNaN(v.getTime()) ? null : v;
  var m = /^(\d{1,2})[\/.-](\d{1,2})(?:[\/.-](\d{2,4}))?$/.exec(String(v === null || v === undefined ? '' : v).trim());
  if (!m) return null;
  var y = m[3] ? Number(m[3]) : month.year;
  var day = new Date(y < 100 ? 2000 + y : y, Number(m[2]) - 1, Number(m[1]));
  return day.getDate() === Number(m[1]) ? day : null;
}

function round_(n) { return Math.round(n * 100) / 100; }
function columnName_(n) { var s = ''; for (; n > 0; n = Math.floor((n - 1) / 26)) s = String.fromCharCode(65 + (n - 1) % 26) + s; return s; }
