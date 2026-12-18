// A stand-in for the Google services the script uses, so the same files run on a computer. It changes what is written the way
// a sheet does: "007" becomes 7, "=1" a formula and "2026-12-17" a date, unless the cell is formatted as text.
import { readFileSync } from 'node:fs';
import { createHash, randomUUID } from 'node:crypto';
import vm from 'node:vm';

const offsets = new Map();
const parts = (date, zone) => {
  if (!offsets.has(zone)) offsets.set(zone, new Intl.DateTimeFormat('en-CA', { timeZone: zone, hourCycle: 'h23', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit' }));
  return Object.fromEntries(offsets.get(zone).formatToParts(date).map(p => [p.type, p.value]));
};
export const formatDate = (date, zone, pattern) => {
  const p = parts(date, zone);
  return pattern === 'yyyy-MM-dd' ? `${p.year}-${p.month}-${p.day}` : `${p.hour}:${p.minute}`;
};
export const parseDay = (text, zone) => { // midnight there
  const guess = Date.parse(`${text}T00:00:00Z`);
  for (let h = -14; h <= 14; h += 0.25) {
    const d = new Date(guess + h * 3600e3);
    if (formatDate(d, zone, 'yyyy-MM-dd') === text && formatDate(d, zone, 'HH:mm') === '00:00') return d;
  }
  return new Date(guess);
};

export class Sheet {
  constructor(book, name) { Object.assign(this, { book, name, cells: [], formats: new Map(), maxRows: 1000, maxColumns: 26, writes: 0, hidden: false }); }
  getName() { return this.name; }
  getParent() { return this.book; }
  getMaxRows() { return this.maxRows; }
  getMaxColumns() { return this.maxColumns; }
  getLastRow() { let n = this.cells.length; while (n && !(this.cells[n - 1] ?? []).some(v => v !== '' && v !== undefined)) n--; return n; }
  getLastColumn() { return Math.max(0, ...this.cells.map(r => { let n = r?.length ?? 0; while (n && (r[n - 1] === '' || r[n - 1] === undefined)) n--; return n; })); }
  getDataRange() { return this.getRange(1, 1, Math.max(1, this.getLastRow()), Math.max(1, this.getLastColumn())); }
  getFilter() { return null; }
  insertRowsAfter(row, n) { if (row > this.maxRows) throw new Error('Those rows are out of bounds.'); this.maxRows += n; if (row < this.cells.length) this.cells.splice(row, 0, ...Array.from({ length: n }, () => [])); }
  insertRowsBefore(row, n) { this.maxRows += n; while (this.cells.length < row - 1) this.cells.push([]); this.cells.splice(row - 1, 0, ...Array.from({ length: n }, () => [])); }
  insertColumnsAfter(c, n) { this.maxColumns += n; }
  deleteRows(row, n) {
    if (row < 1 || row + n - 1 > this.maxRows) throw new Error('Those rows are out of bounds.');
    if (n >= this.maxRows - 1) throw new Error('You can\'t delete all the rows that are not frozen.');
    this.writes++; this.cells.splice(row - 1, n); this.maxRows -= n;
  }
  protect() { const p = { setDescription: () => p, setWarningOnly: on => { this.book.protections.push([this.name, on]); return p; } }; return p; }
  getProtections() { return this.book.protections.filter(p => p[0] === this.name); }
  hideSheet() { this.hidden = true; }
  put(row, column, value) { // what typing or setValues does to one cell
    const text = (this.formats.get(column) ?? '') === '@';
    if (typeof value === 'string') {
      if (value.startsWith("'") && !(text && this.book.keepsQuote)) value = value.slice(1);
      else if (value.startsWith('=')) value = '#ERROR!';
      else if (!text) {
        if (/^\s*-?[\d,]*\.?\d+(e\d+)?\s*$/i.test(value)) value = Number(value.replace(/,/g, ''));
        else if (/^(true|false)$/i.test(value)) value = value.toLowerCase() === 'true';
        else if (/^\d{4}-\d\d-\d\d$/.test(value)) value = parseDay(value, this.book.zone);
      }
    }
    while (this.cells.length < row) this.cells.push([]);
    const line = this.cells[row - 1] ??= [];
    while (line.length < column) line.push('');
    line[column - 1] = value;
  }
  getRange(row, column, rows = 1, columns = 1) {
    const sheet = this;
    if (typeof row === 'string') { // only the views and lists use these, and nobody reads them back
      const chain = new Proxy({}, { get: () => () => chain });
      return chain;
    }
    if (row < 1 || column < 1 || rows < 1 || columns < 1 || row + rows - 1 > this.maxRows || column + columns - 1 > this.maxColumns) throw new Error(`The coordinates of the range are outside the dimensions of the sheet: ${this.name} ${row},${column} ${rows}x${columns}`);
    const range = {
      protect: () => sheet.protect(), getSheet: () => sheet, getRow: () => row, getLastRow: () => row + rows - 1,
      getValues: () => Array.from({ length: rows }, (_, i) => Array.from({ length: columns }, (_, j) => { const v = sheet.cells[row - 1 + i]?.[column - 1 + j]; return v === undefined ? '' : v instanceof Date ? new Date(v) : v; })),
      setValues(values) {
        if (values.length !== rows || values.some(r => r.length !== columns)) throw new Error('The number of rows or columns in the data does not match the range.');
        sheet.book.beforeWrite?.(sheet);
        sheet.writes++;
        values.forEach((r, i) => r.forEach((v, j) => sheet.put(row + i, column + j, v)));
        return range;
      },
      setNumberFormat(f) { for (let c = 0; c < columns; c++) sheet.formats.set(column + c, f); return range; },
      sort(by) {
        const body = sheet.cells.splice(row - 1, rows);
        body.sort((a, b) => { for (const { column: c, ascending } of by) { const x = +a[c - 1] || a[c - 1] || '', y = +b[c - 1] || b[c - 1] || ''; if (x < y) return ascending ? -1 : 1; if (x > y) return ascending ? 1 : -1; } return 0; });
        sheet.cells.splice(row - 1, 0, ...body);
      },
    };
    for (const name of ['setBackground', 'setFontColor', 'setFontWeight', 'setHorizontalAlignment', 'setDataValidation', 'setFormula']) range[name] = () => range;
    return range;
  }
}
for (const name of ['setFrozenRows', 'setHiddenGridlines', 'setColumnWidth', 'hideColumns']) Sheet.prototype[name] = () => {};

export function google({ zone = 'Asia/Kolkata', clock = { now: Date.parse('2026-12-17T10:00:00Z') }, keepsQuote = false } = {}) {
  const properties = new Map();
  const book = {
    zone, keepsQuote, sheets: [], protections: [],
    getSpreadsheetTimeZone: () => zone, getId: () => book.id ?? 'sheet-1',
    getSheets: () => [...book.sheets],
    getSheetByName: name => book.sheets.find(s => s.name === name) ?? null,
    insertSheet: (name, at) => { const s = new Sheet(book, name); book.sheets.splice(at, 0, s); return s; },
    deleteSheet: s => book.sheets.splice(book.sheets.indexOf(s), 1),
  };
  book.insertSheet('Sheet1', 0);
  const said = [];
  const rule = new Proxy({}, { get: () => () => rule });
  const locks = { free: true };
  const context = vm.createContext({
    clock,
    HtmlService: { createHtmlOutput: text => ({ text, setWidth() { return this; }, setHeight() { return this; } }) },
    SpreadsheetApp: { ProtectionType: { RANGE: 'range' }, getActiveSpreadsheet: () => book, newDataValidation: () => rule,
      getUi: () => ({ alert: (...t) => { said.push(t.join('\n')); return 'ok'; }, showModalDialog: page => said.push(page.text), prompt: () => ({ getSelectedButton: () => 'ok', getResponseText: () => context.typed }), ButtonSet: { OK: 'ok', OK_CANCEL: 'both' }, Button: { OK: 'ok' } }) },
    PropertiesService: { getScriptProperties: () => ({ getProperty: k => properties.get(k) ?? null, setProperty: (k, v) => properties.set(k, String(v)), deleteProperty: k => properties.delete(k) }) },
    LockService: { getScriptLock: () => ({ tryLock: () => locks.free, releaseLock() {} }) },
    ContentService: { MimeType: { JSON: 'json' }, createTextOutput: text => ({ setMimeType: () => text }) },
    Utilities: { getUuid: randomUUID, formatDate, parseDate: parseDay, DigestAlgorithm: { SHA_256: 'sha256' },
      computeDigest: (a, text) => Array.from(createHash(a).update(text).digest(), b => (b > 127 ? b - 256 : b)), base64EncodeWebSafe: b => Buffer.from(b).toString('base64url') },
  });
  vm.runInContext('Date.now = () => clock.now', context);
  const builtIn = new Set(Object.keys(context));
  for (const file of ['DhanikaSheetTabs.gs', 'DhanikaSheetSync.gs', 'DhanikaSheetSetup.gs']) vm.runInContext(readFileSync(new URL(`../${file}`, import.meta.url), 'utf8'), context);
  context.setUp();
  const g = {
    book, context, clock, properties, said, locks, zone,
    functions: () => Object.keys(context).filter(k => !builtIn.has(k) && typeof context[k] === 'function'),
    tab: name => book.getSheetByName(name),
    post: body => JSON.parse(context.doPost({ postData: { contents: typeof body === 'string' ? body : JSON.stringify(body) } })),
    ask: (more = {}) => g.post({ key: properties.get('KEY'), v: 1, device: 'Test', ...more }),
    // ---- a person in the sheet ----
    titles: name => g.tab(name).cells[0],
    rows: name => g.tab(name).cells.slice(1).map((r, i) => ({ at: i + 2, ...Object.fromEntries(g.titles(name).map((t, j) => [t, r[j] ?? ''])) })).filter(r => g.titles(name).some(t => !['ID', 'Edited'].includes(t) && r[t] !== '' && r[t] !== false)),
    type(name, at, values, { trigger = true } = {}) {
      for (const [title, v] of Object.entries(values)) g.tab(name).put(at, g.titles(name).indexOf(title) + 1, v);
      if (trigger) context.onEdit({ range: g.tab(name).getRange(at, 1, 1, 1) });
    },
    add(name, values) { const at = g.tab(name).getLastRow() + 1; g.type(name, at, values); return at; },
    where: (name, title, value) => g.rows(name).find(r => r[title] === value)?.at,
  };
  return g;
}
