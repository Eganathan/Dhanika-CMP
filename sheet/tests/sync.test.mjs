import test from 'node:test';
import assert from 'node:assert/strict';
import { google, formatDate } from './google.mjs';
import { Device, category, account, entry } from './device.mjs';

const start = (options = {}) => {
  const g = google(options);
  const device = (name, o) => new Device(name, g.clock, o);
  const sync = (...devices) => devices.forEach(d => { g.clock.now += 1000; d.sync(q => g.post(q), g.properties.get('KEY')); });
  const same = (...devices) => { const [first, ...rest] = devices; for (const d of rest) assert.deepEqual(d.view(), first.view(), `${d.name} and ${first.name}`); for (const d of devices) assert.equal(d.inStep, true, `${d.name} in step`); };
  const a = device('Phone'), b = device('Laptop');
  a.food = a.save('category', category('Food')); a.fun = a.save('category', category('Fun')); a.pay = a.save('category', category('Salary', { kind: 'Income' }));
  a.cash = a.save('account', account('Cash')); a.bank = a.save('account', account('Bank', { type: 'Bank', openingMinor: -500000 }));
  return { g, a, b, device, sync, same };
};

test('a transaction reaches another device, whole, and the sheet shows it in plain words', () => {
  const { g, a, b, sync, same } = start();
  a.save('entry', entry(a.food, a.cash, { note: 'Lunch, "two" of us', tags: ['trip', 'goa'] }));
  a.save('entry', entry(null, a.bank, { kind: 'Transfer', to: a.cash, amountMinor: 100000, time: null }));
  a.save('entry', entry(a.pay, a.bank, { kind: 'Income', amountMinor: 5000001 }));
  sync(a, b); same(a, b);
  const lunch = g.rows('Transactions').find(r => r.Note.startsWith('Lunch'));
  assert.deepEqual([formatDate(lunch.Date, g.zone, 'yyyy-MM-dd'), lunch.Time, lunch.Type, lunch.Amount, lunch.Category, lunch.Account, lunch.Tags], ['2026-12-17', '13:30', 'Expense', 250.5, 'Food', 'Cash', 'trip; goa']);
});

test('syncing again with nothing new changes nothing and writes no rows', () => {
  const { g, a, b, sync } = start();
  a.save('entry', entry(a.food, a.cash)); sync(a, b, a, b);
  const rev = a.since, writes = ['Transactions', 'Categories', 'Accounts', '_dhanika'].map(n => g.tab(n).writes);
  sync(a, b, a, b);
  assert.equal(a.since, rev);
  assert.deepEqual(['Transactions', 'Categories', 'Accounts', '_dhanika'].map(n => g.tab(n).writes), writes);
});

test('an answer that gets lost: the same changes again add nothing twice', () => {
  const { g, a, b, sync, same } = start();
  a.save('entry', entry(a.food, a.cash));
  assert.throws(() => a.sync(q => { g.post(q); throw new Error('no answer'); }, g.properties.get('KEY')), /no answer/);
  sync(a, b, a); same(a, b);
  assert.equal(g.rows('Transactions').length, 1);
});

test('the newest change wins, also when the older one syncs last', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash, { note: 'first' })); sync(a, b);
  g.clock.now += 1000; a.edit(id, { note: 'older' });
  g.clock.now += 1000; b.edit(id, { note: 'newer' });
  sync(b, a, b); same(a, b);
  assert.equal(a.records.get(id).data.note, 'newer');
});

test('a wrong clock on one device neither wins for ever nor loses for ever', () => {
  for (const ahead of [-3 * 864e5, 3 * 864e5]) {
    const { g, a, device, sync, same } = start();
    const c = device('Wrong clock', { ahead });
    const id = a.save('entry', entry(a.food, a.cash)); sync(a, c);
    g.clock.now += 5000; c.edit(id, { note: 'c' }); sync(c, a); same(a, c);
    assert.equal(a.records.get(id).data.note, 'c');
    g.clock.now += 5000; a.edit(id, { note: 'a' }); sync(a, c); same(a, c);
    assert.equal(c.records.get(id).data.note, 'a');
  }
});

test('a deletion reaches the others, and a later edit elsewhere brings it back', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash)), other = a.save('entry', entry(a.food, a.cash)); sync(a, b);
  g.clock.now += 1000; a.remove(id); a.remove(other);
  g.clock.now += 1000; b.edit(other, { note: 'I need this' });
  sync(a, b, a); same(a, b);
  assert.deepEqual(a.all('entry').map(r => r.id), [other]);
  assert.equal(g.rows('Transactions').length, 1);
});

test('two devices that start on their own have one Food and one Cash after it', () => {
  const { g, a, b, sync, same } = start();
  const food = b.save('category', category('food ')), cash = b.save('account', account('Cash'));
  b.save('entry', entry(food, cash, { note: 'from b' })); a.save('entry', entry(a.food, a.cash, { note: 'from a' }));
  sync(a, b, a, b); same(a, b);
  assert.equal(b.all('category').filter(r => r.data.name === 'Food').length, 1);
  assert.equal(b.all('account').filter(r => r.data.name === 'Cash').length, 1);
  assert.equal(b.users(a.food).length, 2);
  assert.equal(g.rows('Categories').length, 3);
});

test('two accounts of one name that both hold money stay two, so nothing disappears', () => {
  const { a, b, sync, same } = start();
  b.save('account', account('Bank', { type: 'Bank', openingMinor: 900 }));
  sync(a, b, a); same(a, b);
  assert.deepEqual(a.all('account').map(r => [r.data.name, r.data.openingMinor]).sort(), [['Bank 2', 900], ['Bank', -500000], ['Cash', 0]]);
});

test('a category that is deleted while another device uses it comes back', () => {
  const { g, a, b, sync, same } = start(); sync(a, b);
  a.remove(a.fun); g.clock.now += 1000;
  const id = b.save('entry', entry(a.fun, a.cash));
  sync(a, b, a); same(a, b);
  assert.equal(a.records.get(a.records.get(id).data.category).data.name, 'Fun');
  // And the other way round: the use is known before the deletion arrives.
  a.remove(id); a.remove(a.fun); const again = b.save('entry', entry(a.fun, a.cash));
  sync(b, a, b); same(a, b);
  assert.equal(a.records.get(again).data.category, a.fun);
});

test('a deleted category moves its transactions, also over many parts', () => {
  const { g, device, sync, same } = start();
  const a = device('Small parts', { page: 7 }), b = device('Other');
  const x = a.save('category', category('X')), y = a.save('category', category('Y')), cash = a.save('account', account('Cash'));
  for (let i = 0; i < 30; i++) a.save('entry', entry(x, cash, { note: `n${i}` }));
  sync(a, b); a.remove(x, y); sync(a, b); same(a, b);
  assert.deepEqual(b.all('category').map(r => r.data.name), ['Y']);
  assert.ok(g.rows('Transactions').every(r => r.Category === 'Y'));
});

// ---- by hand, in the sheet ----

test('an edit in the sheet reaches every device', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash)); sync(a, b);
  g.type('Transactions', 2, { Amount: 99.99, Note: 'by hand', Category: ' fun', Time: '9:05' });
  sync(a, b); same(a, b);
  assert.deepEqual(['amountMinor', 'note', 'category', 'time'].map(k => b.records.get(id).data[k]), [9999, 'by hand', a.fun, '09:05']);
});

test('a row typed by hand is a transaction, with as little as a day, amount, category and account', () => {
  const { g, a, b, sync, same } = start(); sync(a);
  g.add('Transactions', { Date: '2026-12-01', Amount: '1,250', Category: 'Food', Account: 'cash' });
  sync(a, b); same(a, b);
  const [e] = b.all('entry');
  assert.deepEqual([e.data.day, e.data.amountMinor, e.data.kind, e.data.category, e.data.account], ['2026-12-01', 125000, 'Expense', a.food, a.cash]);
  assert.match(g.rows('Transactions')[0].ID, /^[0-9a-f-]{36}$/);
});

test('a mistake is marked, reaches nobody and breaks nothing; mending it clears the mark', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash)); sync(a, b);
  for (const [wrong, says] of [[{ Amount: 'lots' }, /Amount is not a number/], [{ Amount: -5 }, /below zero/], [{ Amount: 250.5, Category: 'Foood' }, /No expense category is named "Foood"/], [{ Category: '' }, /Category is missing/],
    [{ Category: 'Food', Date: 'someday' }, /Date is not a date/], [{ Date: '2026-12-17', Time: '25:00' }, /Time is not/], [{ Time: '', Type: 'Gift' }, /Type can be/], [{ Type: 'Transfer' }, /transfer has no category/]]) {
    g.type('Transactions', 2, wrong); sync(a, b);
    assert.match(g.rows('Transactions')[0].Check, says);
    assert.equal(b.records.get(id).data.amountMinor, 25050);
  }
  g.type('Transactions', 2, { Type: 'Expense' }); sync(a, b); same(a, b);
  assert.equal(g.rows('Transactions')[0].Check, '');
});

test('an edit in the sheet counts from when it was made, not from when it was found', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash)); sync(a, b);
  g.clock.now += 1000; g.type('Transactions', 2, { Note: 'sheet, monday' });
  g.clock.now += 1000; a.edit(id, { note: 'phone, tuesday' }); sync(a, b, a); same(a, b);
  assert.equal(b.records.get(id).data.note, 'phone, tuesday');
  g.clock.now += 1000; a.edit(id, { note: 'phone, wednesday' });
  g.clock.now += 1000; g.type('Transactions', 2, { Note: 'sheet, thursday' }); sync(a, b, a); same(a, b);
  assert.equal(b.records.get(id).data.note, 'sheet, thursday');
});

test('a copied row is a new transaction, and the first one stays itself', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', entry(a.food, a.cash, { note: 'one' })); sync(a, b);
  const t = g.tab('Transactions'); t.cells.splice(1, 0, [...t.cells[1]]); // the copy is above it
  g.type('Transactions', 2, { Note: 'two' });
  sync(a, b); same(a, b);
  assert.equal(b.all('entry').length, 2);
  assert.equal(b.records.get(id).data.note, 'one');
});

test('the Delete box deletes, and a row that just disappears is asked about', () => {
  const { g, a, b, sync, same } = start();
  const ids = ['x', 'y', 'z'].map(note => a.save('entry', entry(a.food, a.cash, { note }))); sync(a, b);
  g.type('Transactions', g.where('Transactions', 'Note', 'x'), { Delete: true }); sync(a, b); same(a, b);
  assert.deepEqual(b.all('entry').map(r => r.data.note).sort(), ['y', 'z']);

  g.tab('Transactions').deleteRows(g.where('Transactions', 'Note', 'y'), 1); sync(a);
  assert.deepEqual(a.missing, [{ tab: 'entry', id: ids[1] }]);
  assert.equal(a.inStep, false); assert.equal(a.all('entry').length, 2, 'nothing is deleted before the answer');
  a.settleMissing(false); sync(a, b); same(a, b);
  assert.equal(g.rows('Transactions').length, 2);

  g.tab('Transactions').deleteRows(g.where('Transactions', 'Note', 'z'), 1); sync(a); a.settleMissing(true); sync(a, b); same(a, b);
  assert.deepEqual(b.all('entry').map(r => r.data.note), ['y']);
});

test('clearing the cells of rows, or all rows, is the same as them being gone', () => {
  const { g, a, b, sync, same } = start();
  for (const note of ['x', 'y']) a.save('entry', entry(a.food, a.cash, { note }));
  sync(a, b);
  for (const at of [2, 3]) g.type('Transactions', at, Object.fromEntries(['Date', 'Time', 'Type', 'Amount', 'Category', 'Account', 'Note', 'Tags'].map(t => [t, ''])));
  sync(a); assert.equal(a.missing.length, 2);
  a.settleMissing(false); sync(a, b); same(a, b);
  assert.equal(g.rows('Transactions').length, 2);
});

test('a category renamed in its tab, or on a device, is renamed everywhere and keeps its transactions', () => {
  const { g, a, b, sync, same } = start();
  a.save('entry', entry(a.food, a.cash)); sync(a, b);
  g.type('Categories', g.where('Categories', 'Name', 'Food'), { Name: 'Eating' }); sync(a, b); same(a, b);
  assert.equal(b.records.get(a.food).data.name, 'Eating'); assert.equal(g.rows('Transactions')[0].Category, 'Eating');
  b.edit(a.food, { name: 'Meals' }); b.edit(a.cash, { name: 'Wallet' }); sync(b, a); same(a, b);
  assert.deepEqual([g.rows('Transactions')[0].Category, g.rows('Transactions')[0].Account, g.rows('Transactions')[0].Check], ['Meals', 'Wallet', '']);
});

test('a name that is taken is marked, and two names can be swapped', () => {
  const { g, a, b, sync, same } = start();
  const x = a.save('entry', entry(a.food, a.cash)), y = a.save('entry', entry(a.fun, a.cash)); sync(a, b);
  const food = g.where('Categories', 'Name', 'Food'), fun = g.where('Categories', 'Name', 'Fun');
  g.type('Categories', food, { Name: 'Fun' }); sync(a);
  assert.match(g.rows('Categories').find(r => r.at === food).Check, /this name/);
  assert.equal(a.records.get(x).data.category, a.food);
  g.type('Categories', fun, { Name: 'Food' }); sync(a, b); same(a, b);
  assert.deepEqual([b.records.get(a.food).data.name, b.records.get(a.fun).data.name], ['Fun', 'Food']);
  assert.deepEqual([b.records.get(x).data.category, b.records.get(y).data.category], [a.food, a.fun]);
});

test('columns can be moved, added and have formulas beside them; rows can be sorted', () => {
  const { g, a, b, sync, same } = start();
  for (let i = 1; i <= 5; i++) a.save('entry', entry(a.food, a.cash, { note: `n${i}`, day: `2026-12-0${i}` }));
  sync(a, b);
  const t = g.tab('Transactions');
  t.cells.forEach((r, i) => r.splice(2, 0, i ? `mine ${r[7]}` : 'My column')); // in between
  t.formats = new Map([...t.formats].map(([c, f]) => [c >= 3 ? c + 1 : c, f]));
  t.cells = [t.cells[0], ...t.cells.slice(1).reverse()];
  b.edit(b.all('entry').find(r => r.data.note === 'n3').id, { amountMinor: 100 });
  sync(b, a); same(a, b);
  const row = g.rows('Transactions').find(r => r.Note === 'n3');
  assert.deepEqual([row.Amount, row['My column']], [1, 'mine n3']);
});

test('a missing column or tab stops the sync with its name, and repairing brings it back', () => {
  const { g, a, b, sync, same } = start();
  a.save('entry', entry(a.food, a.cash)); sync(a);
  g.tab('Transactions').put(1, g.titles('Transactions').indexOf('Amount') + 1, 'Sum');
  assert.deepEqual([g.ask().error, g.ask().detail], ['no-column', 'Transactions: Amount']);
  g.tab('Transactions').put(1, g.titles('Transactions').indexOf('Sum') + 1, 'Amount'); sync(a, b); same(a, b);
  g.book.deleteSheet(g.tab('Accounts'));
  assert.equal(g.ask().error, 'no-tab');
  g.context.setUp(); sync(a); assert.equal(a.missing.length, 2);
  a.settleMissing(false); sync(a, b); same(a, b);
  assert.equal(g.rows('Accounts').length, 2);
});

test('new rows go in by date, newest first', () => {
  const { g, a, sync } = start();
  for (const day of ['2026-12-05', '2026-12-09', '2026-12-01']) { a.save('entry', entry(a.food, a.cash, { day })); sync(a); }
  for (const day of ['2026-12-07', '2026-12-10', '2026-11-01']) a.save('entry', entry(a.food, a.cash, { day }));
  sync(a);
  assert.deepEqual(g.rows('Transactions').map(r => formatDate(r.Date, g.zone, 'yyyy-MM-dd')), ['2026-12-10', '2026-12-09', '2026-12-07', '2026-12-05', '2026-12-01', '2026-11-01']);
});

test('somebody sorts the sheet in the middle of a sync: it starts again, and no row gets the data of another', () => {
  const { g, a, b, sync, same } = start();
  for (let i = 0; i < 6; i++) a.save('entry', entry(a.food, a.cash, { note: `n${i}`, amountMinor: i * 100 }));
  sync(a, b);
  const t = g.tab('Transactions');
  const original = t.getRange.bind(t); let sorted = false;
  t.getRange = (...args) => { if (!sorted && args[0] === 1 && args[2] > 1 && args[1] > 5) { sorted = true; t.cells = [t.cells[0], ...t.cells.slice(1).reverse()]; } return original(...args); };
  a.edit(a.all('entry')[0].id, { note: 'changed' });
  sync(a, b); assert.equal(sorted, true); same(a, b);
  assert.equal(new Set(b.all('entry').map(r => r.data.note)).size, 6);
});

// ---- things that go wrong ----

test('cut off at any write, the next sync ends in the right place', () => {
  for (let at = 1; at <= 14; at++) {
    const { g, a, b, sync, same } = start();
    const x = a.save('entry', entry(a.food, a.cash, { note: 'x' })), y = a.save('entry', entry(a.food, a.cash, { note: 'y' })); sync(a, b);
    a.edit(x, { note: 'x2' }); a.remove(y); a.save('entry', entry(a.fun, a.bank, { note: 'z' })); a.edit(a.food, { name: 'Meals' });
    let n = 0; g.book.beforeWrite = () => { if (++n === at) throw new Error('Exceeded maximum execution time'); };
    let failed = false;
    try { sync(a); } catch { failed = true; }
    g.book.beforeWrite = null;
    sync(a, b, a); same(a, b);
    assert.deepEqual(b.all('entry').map(r => r.data.note).sort(), ['x2', 'z'], `cut off at write ${at}, failed ${failed}`);
    assert.equal(g.rows('Transactions').length, 2, `at ${at}`);
  }
});

test('going back to an older version of the sheet loses nothing that a device has', () => {
  const { g, a, b, sync, same } = start();
  a.save('entry', entry(a.food, a.cash, { note: 'old' })); sync(a, b);
  const was = g.book.sheets.map(s => [s, structuredClone(s.cells), s.maxRows]);
  a.save('entry', entry(a.food, a.cash, { note: 'new' })); a.edit(a.all('entry')[0].id, { note: 'old, edited' }); sync(a, b);
  for (const [s, cells, max] of was) { s.cells = cells; s.maxRows = max; }
  sync(a, b, a); same(a, b);
  assert.deepEqual(b.all('entry').map(r => r.data.note).sort(), ['new', 'old, edited']);
  assert.equal(g.rows('Transactions').length, 2);
});

test('the hidden tab emptied or damaged by somebody: rows are agreed on again, none twice', () => {
  for (const damage of [t => { t.cells.length = 1; }, t => { t.cells[2][6] = 'oops'; }, t => { t.cells.slice(1).forEach(r => { r[6] = ''; }); }]) {
    const { g, a, b, sync, same } = start();
    for (const note of ['x', 'y']) a.save('entry', entry(a.food, a.cash, { note })); sync(a, b);
    damage(g.tab('_dhanika'));
    sync(a, b, a, b); same(a, b);
    assert.equal(g.rows('Transactions').length, 2); assert.equal(b.all('category').length, 3);
  }
});

test('texts that a sheet likes to change stay what they were', () => {
  for (const keepsQuote of [false, true]) {
    const { g, a, b, sync, same } = start({ keepsQuote });
    const notes = ['=1+1', '=IMPORTXML("https://example.com")', "'quoted'", '007', '1-2', '13:30', 'TRUE', '+91 98', '-5', '2026-12-17', '1e5', '₹ अ 😀', 'two\nlines', '#REF!', 'x'.repeat(5000)];
    const ids = notes.map(note => a.save('entry', entry(a.food, a.cash, { note })));
    const odd = a.save('category', category('=Odd')), num = a.save('category', category('2024')); a.save('entry', entry(odd, a.cash)); a.save('entry', entry(num, a.cash, { tags: ['2025', '=x'] }));
    sync(a, b, a, b, a); same(a, b);
    ids.forEach((id, i) => assert.equal(b.records.get(id).data.note, notes[i]));
    assert.ok(g.rows('Transactions').every(r => r.Note !== '#ERROR!'));
  }
});

test('days stay on their day in every time zone, also where clocks change', () => {
  for (const zone of ['Asia/Kolkata', 'America/New_York', 'America/Sao_Paulo', 'Pacific/Auckland', 'Pacific/Kiritimati', 'Europe/London', 'UTC']) {
    const { a, b, sync, same } = start({ zone });
    const days = ['2026-01-01', '2026-03-08', '2026-03-29', '2026-10-25', '2026-11-01', '2024-02-29', '1999-12-31'];
    const ids = days.map(day => a.save('entry', entry(a.food, a.cash, { day }))); sync(a, b, a); same(a, b);
    ids.forEach((id, i) => assert.equal(b.records.get(id).data.day, days[i], zone));
  }
});

test('every amount comes back to the last paisa', () => {
  const { a, b, sync, same } = start();
  const amounts = [0, 1, 10, 29, 57, 115, 1999, 100000001, 999999999999];
  for (let i = 0; i < 300; i++) amounts.push(Math.floor(Math.random() * 1e10));
  const ids = amounts.map(amountMinor => a.save('entry', entry(a.food, a.cash, { amountMinor }))); sync(a, b, a); same(a, b);
  ids.forEach((id, i) => assert.equal(b.records.get(id).data.amountMinor, amounts[i]));
});

test('what a newer app adds to a record survives an older script and a hand edit', () => {
  const { g, a, b, sync, same } = start();
  const id = a.save('entry', { ...entry(a.food, a.cash), receipt: { file: 'r.jpg' } }); sync(a, b);
  g.type('Transactions', 2, { Note: 'by hand' }); sync(a, b); same(a, b);
  assert.deepEqual([b.records.get(id).data.receipt, b.records.get(id).data.note], [{ file: 'r.jpg' }, 'by hand']);
});

test('a record that can\'t be right is refused alone, with the reason, and the rest goes through', () => {
  const { g, a, b, sync } = start(); sync(a);
  const bad = [[{ amountMinor: -1 }, 'bad-amountMinor'], [{ amountMinor: 1.5 }, 'bad-amountMinor'], [{ amountMinor: '5' }, 'bad-amountMinor'], [{ day: '2026-02-30' }, 'bad-day'], [{ time: '24:00' }, 'bad-time'], [{ kind: 'Gift' }, 'bad-kind'], [{ category: 'nope' }, 'unknown-category'],
    [{ category: a.pay }, 'bad-category'], [{ kind: 'Transfer', to: a.bank }, 'bad-transfer'], [{ kind: 'Transfer', category: null, to: a.cash }, 'bad-transfer'], [{ to: a.bank }, 'bad-to'], [{ note: 'x'.repeat(5001) }, 'bad-note'], [{ note: { a: 1 } }, 'bad-note'], [{ extra: 'x'.repeat(30000) }, 'too-big']];
  const ids = bad.map(([more]) => a.save('entry', entry(a.food, a.cash, more)));
  a.save('entry', entry(a.food, a.cash, { note: 'good' })); sync(a, b);
  ids.forEach((id, i) => assert.equal(a.refused.get(id), bad[i][1]));
  assert.equal(a.inStep, false); assert.equal(g.rows('Transactions').length, 1);
});

test('strange questions get an answer and change nothing', () => {
  const { g, a, sync } = start(); a.save('entry', entry(a.food, a.cash)); sync(a);
  const was = JSON.stringify(g.tab('Transactions').cells);
  for (const q of ['', 'x', '[]', 'null', '5']) assert.equal(g.post(q).ok, false, q);
  for (const changes of [5, 'x', {}]) assert.equal(g.ask({ changes }).error, 'bad-request');
  for (const c of [null, 5, {}, { tab: 'entry' }, { tab: 'constructor', id: 'x', changed: 1, data: {} }, { tab: 'entry', id: '__proto__', changed: 1, data: null }, { tab: 'entry', id: 'a b', changed: 1, data: {} }, { tab: 'entry', id: 'ok', changed: 'x', data: {} }, { tab: 'entry', id: 'ok', changed: 1, data: [] }, { tab: 'category', id: a.cash, changed: 1, data: {} }]) {
    const r = g.ask({ changes: [c] }); assert.equal(r.ok, true, JSON.stringify(c)); assert.equal(r.refused.length, 1, JSON.stringify(c));
  }
  assert.equal(g.ask({ changes: Array(501).fill({}) }).error, 'too-many');
  assert.equal(JSON.stringify(g.tab('Transactions').cells), was);
});

test('without the key nothing is read or written', () => {
  const { g, a, sync } = start(); a.save('entry', entry(a.food, a.cash, { note: 'private' })); sync(a);
  for (const key of [undefined, '', 'x', null, 5, {}, g.properties.get('KEY').slice(1), g.properties.get('KEY') + 'x']) assert.deepEqual(g.post({ v: 1, key }), { ok: false, error: 'wrong-key' });
  assert.deepEqual(JSON.parse(g.context.doGet({ parameter: { key: g.properties.get('KEY') } })), { ok: true, app: 'dhanika-sheet', v: 1 });
  const old = g.properties.get('KEY'); g.context.newKey(); assert.notEqual(g.properties.get('KEY'), old);
  assert.equal(g.post({ v: 1, key: old }).error, 'wrong-key');
  assert.match(old, /^[\w-]{22}$/);
});

test('a script or an app that is too old says so, and a busy sheet too', () => {
  const { g } = start();
  assert.equal(g.ask({ v: 2 }).error, 'old-script'); assert.equal(g.ask({ v: 0 }).error, 'old-app');
  g.locks.free = false; assert.equal(g.ask().error, 'busy');
});

test('the connection code has the address and the key, and takes no other address', () => {
  const { g } = start();
  for (const typed of ['https://script.google.com/macros/s/x/dev', 'https://evil.example/exec', 'https://script.google.com.evil.example/macros/s/x/exec', 'https://script.google.com/macros/s/x"><script>/exec', '']) { g.context.typed = typed; g.context.connect(); assert.match(g.said.at(-1), /not the Web app URL/); }
  const id = 'AKfycb' + 'x_-9'.repeat(17);
  g.context.typed = ` https://script.google.com/macros/s/${id}/exec `; g.context.connect();
  const code = `dhanika:macros/s/${id}:${g.properties.get('KEY')}`;
  assert.ok(g.said.at(-1).includes(`>${code}</textarea>`)); assert.ok(g.said.at(-1).includes(`#type=qr&mode=present&text=${encodeURIComponent(code)}"`), 'after the #, so it is never sent');
  g.context.typed = 'nothing'; g.context.connect(); assert.ok(g.said.at(-1).includes(code), 'asks for the address once');
  assert.equal(g.context.connectionCode_('https://script.google.com/a/macros/example.com/s/abc/exec', 'k'), 'dhanika:a/macros/example.com/s/abc:k');
});

test('a copy of the sheet, such as one of the template, makes its own key and finds its own address', () => {
  const { g } = start();
  const id = 'AKfycb' + 'c'.repeat(40), old = g.properties.get('KEY');
  g.context.typed = `https://script.google.com/macros/s/${'o'.repeat(40)}/exec`; g.context.connect();
  g.book.id = 'the-copy';
  assert.equal(g.post({ v: 1, key: old }).error, 'wrong-key', 'the template key opens nothing in a copy');
  g.context.ScriptApp = { getService: () => ({ getUrl: () => `https://script.google.com/macros/s/${id}/exec` }) };
  g.context.typed = 'not asked'; g.context.connect();
  const key = g.properties.get('KEY');
  assert.notEqual(key, old);
  assert.ok(g.said.at(-1).includes(`dhanika:macros/s/${id}:${key}`), 'its own address, without asking');
  assert.equal(g.ask().ok, true);
  g.properties.delete('KEY_SHEET'); g.book.id = 'older-sheet';
  assert.equal(g.ask().ok, true, 'a key from before keeps working where it is');
});

test('setting up twice changes nothing, and only headings and the hidden tab ask before an edit', () => {
  const { g, a, sync } = start(); a.save('entry', entry(a.food, a.cash)); sync(a);
  const was = JSON.stringify(g.book.sheets.map(s => [s.name, s.cells])), asks = JSON.stringify(g.book.protections), key = g.properties.get('KEY');
  g.context.setUp();
  assert.equal(JSON.stringify(g.book.sheets.map(s => [s.name, s.cells])), was);
  assert.equal(JSON.stringify(g.book.protections), asks); assert.equal(g.properties.get('KEY'), key);
  assert.deepEqual(g.book.protections.map(p => p[0]).sort(), ['Accounts', 'Categories', 'Transactions', '_dhanika']); assert.ok(g.book.protections.every(p => p[1] === true), 'a warning, never a lock');
  assert.deepEqual(g.book.sheets.map(s => s.name), ['Month', 'Year', 'Transactions', 'Categories', 'Accounts', 'Sync', '_dhanika']);
});

test('the Sync tab shows each device once', () => {
  const { g, a, b, sync } = start(); a.save('entry', entry(a.food, a.cash)); sync(a, b, a);
  assert.deepEqual(g.tab('Sync').cells.slice(1).map(r => [r[0], r[2], r[3]]), [['Phone', 1, 'In sync'], ['Laptop', 1, 'In sync']]);
});

test('5,000 transactions go up and come down, in few writes', () => {
  const { g, a, b, sync, same } = start();
  for (let i = 0; i < 5000; i++) a.save('entry', entry(a.food, a.cash, { amountMinor: i, day: `2026-${String(i % 12 + 1).padStart(2, '0')}-${String(i % 28 + 1).padStart(2, '0')}` }));
  sync(a, b); same(a, b);
  const t = g.tab('Transactions'); t.writes = 0;
  b.edit(a.food, { name: 'Meals' }); sync(b); assert.ok(t.writes <= 2, `${t.writes} writes to rename 5,000 rows`);
  sync(a); same(a, b);
});

test('a rename that is cut off, then another rename by hand: the transactions still find their category', () => {
  for (let at = 1; at <= 6; at++) {
    const { g, a, b, sync, same } = start(); const id = a.save('entry', entry(a.food, a.cash)); sync(a, b);
    a.edit(a.food, { name: 'Home' }); let n = 0; g.book.beforeWrite = () => { if (++n === at) throw new Error('time is up'); };
    try { sync(a); } catch { /* cut off */ } g.book.beforeWrite = null;
    g.clock.now += 1000; g.type('Categories', g.rows('Categories').find(r => r.ID === a.food).at, { Name: 'Garden' });
    sync(a, b, a); same(a, b);
    assert.equal(b.records.get(id).data.category, a.food); assert.deepEqual([g.rows('Transactions')[0].Category, g.rows('Transactions')[0].Check], ['Garden', '']);
  }
});

test('a time from a clock that runs ahead is taken as now', () => {
  const { g, a, sync } = start(); sync(a);
  g.ask({ changes: [{ tab: 'entry', id: 'future', changed: g.clock.now + 9e9, data: entry(a.food, a.cash) }] });
  assert.equal(g.ask().records.find(r => r.id === 'future').changed, g.clock.now);
});

test('deleting a category that is in use is answered at once with the category', () => {
  const { g, a, b, sync } = start(); sync(a, b); b.save('entry', entry(a.food, a.cash)); sync(b);
  const reply = g.ask({ since: a.since, epoch: a.epoch, changes: [{ tab: 'category', id: a.food, changed: g.clock.now, deleted: true }] });
  assert.equal(reply.records.find(r => r.id === a.food)?.data?.name, 'Food');
});

test('a deletion that is cut off never looks like an accident to another device', () => {
  for (let at = 1; at <= 4; at++) {
    const { g, a, b, sync } = start(); const id = a.save('entry', entry(a.food, a.cash)); sync(a, b);
    a.remove(id);
    const t = g.tab('Transactions'), original = t.deleteRows; let n = 0;
    g.book.beforeWrite = () => { if (++n === at) throw new Error('time is up'); };
    t.deleteRows = function (...x) { original.apply(t, x); throw new Error('time is up'); };
    try { sync(a); } catch { /* cut off */ } g.book.beforeWrite = null; delete t.deleteRows;
    sync(b); assert.deepEqual(b.missing, [], `at ${at}`);
  }
});

// ---- the quick look when the app opens ----

const looks = (g, d) => { let asked = 0; const quick = d.open(q => { asked++; return g.post(q); }, g.properties.get('KEY')); return { quick, asked }; };

test('opening the app again asks one small question and fetches nothing', () => {
  const { g, a, b, sync } = start(); a.save('entry', entry(a.food, a.cash)); sync(a, b, a);
  for (const d of [a, b, a]) assert.deepEqual(looks(g, d), { quick: true, asked: 1 });
});

test('whatever changed in the sheet or elsewhere, the quick look notices', () => {
  const changes = {
    'another device': ({ a, b, sync }) => { b.save('entry', entry(a.food, a.cash)); sync(b); },
    'an edit by hand': ({ g }) => g.type('Transactions', 2, { Note: 'x' }),
    'a row typed': ({ g }) => g.add('Transactions', { Date: '2026-12-01', Amount: 5, Category: 'Food', Account: 'Cash' }),
    'a row pasted by something onEdit does not hear': ({ g }) => g.type('Transactions', 5, { Date: '2026-12-01', Amount: 5, Category: 'Food', Account: 'Cash' }, { trigger: false }),
    'a row deleted': ({ g }) => g.tab('Transactions').deleteRows(2, 1),
    'one row deleted and one typed, so the size is the same': ({ g }) => { g.tab('Transactions').deleteRows(2, 1); g.add('Transactions', { Date: '2026-12-01', Amount: 5, Category: 'Food', Account: 'Cash' }); },
    'a limit': ({ g }) => g.type('Categories', 2, { 'Monthly limit': 5 }),
    'a change on this device': ({ a }) => a.save('entry', entry(a.food, a.cash)),
    'the tab deleted': ({ g }) => g.book.deleteSheet(g.tab('Accounts')),
  };
  for (const [name, change] of Object.entries(changes)) {
    const s = start(); s.a.save('entry', entry(s.a.food, s.a.cash)); s.a.save('entry', entry(s.a.food, s.a.cash)); s.sync(s.a, s.b, s.a);
    s.g.clock.now += 1000; change(s);
    if (name === 'the tab deleted') { assert.throws(() => looks(s.g, s.a), /no-tab/); continue; }
    assert.equal(looks(s.g, s.a).quick, false, name);
  }
});

test('an edit in the middle of a sync is found by the next quick look', () => {
  const { g, a, sync } = start(); const id = a.save('entry', entry(a.food, a.cash)); sync(a, a);
  a.save('entry', entry(a.food, a.cash, { day: '2026-12-01' })); let once = false;
  g.book.beforeWrite = () => { if (once) return; once = true; g.clock.now += 5; g.type('Transactions', 2, { Note: 'just now' }); };
  sync(a); g.book.beforeWrite = null;
  assert.equal(looks(g, a).quick, false);
  assert.equal(a.records.get(id).data.note, 'just now');
});

test('after a sync that was cut off, the quick look never says all is well', () => {
  for (let at = 1; at <= 8; at++) {
    const { g, a, b, sync, same } = start(); const x = a.save('entry', entry(a.food, a.cash)); sync(a, b, a, b);
    a.edit(x, { note: 'half' }); let n = 0; g.book.beforeWrite = () => { if (++n === at) throw new Error('time is up'); };
    let cut = false; try { sync(a); } catch { cut = true; } g.book.beforeWrite = null;
    if (cut) { assert.equal(looks(g, b).quick, false, `at ${at}`); looks(g, a); looks(g, b); same(a, b); assert.equal(b.records.get(x).data.note, 'half'); }
  }
});

test('once a day everything is compared, and a device that missed something mends itself', () => {
  const { g, a, b, sync, same } = start(); const id = a.save('entry', entry(a.food, a.cash)); sync(a, b, a);
  b.records.delete(id); assert.equal(looks(g, b).quick, true, 'it can not know yet');
  g.clock.now += 864e5; assert.equal(looks(g, b).quick, false); same(a, b);
});

// ---- everything at once ----

const random = seed => () => { seed = (seed + 0x6D2B79F5) | 0; let t = Math.imul(seed ^ (seed >>> 15), 1 | seed); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

test('hundreds of random weeks: four devices and a person in the sheet, with lost answers, cut-offs, wrong clocks and mistakes', () => {
  const runs = Number(process.env.RUNS ?? 20);
  for (let seed = 1; seed <= runs; seed++) {
    const r = random(seed), pick = list => list[Math.floor(r() * list.length)], chance = p => r() < p;
    const g = google({ keepsQuote: chance(0.3), zone: pick(['Asia/Kolkata', 'America/New_York', 'Pacific/Auckland']) });
    const key = g.properties.get('KEY');
    const devices = ['A', 'B', 'C', 'D'].map(n => new Device(n, g.clock, { ahead: pick([0, 0, 3e6, -3e6, 2e8]), page: pick([500, 5, 2]) }));
    const said = []; const say = t => said.push(t);
    const made = new Set(), removed = new Set();
    try {
      for (const d of devices) { const c = d.save('category', category('Food')), m = d.save('account', account('Cash')); made.add(d.save('entry', entry(c, m, { note: `${d.name}0` }))); }
      for (let step = 0; step < 60; step++) {
        g.clock.now += Math.floor(r() * 5e6);
        const d = pick(devices), entries = d.all('entry'), categories = d.all('category'), accounts = d.all('account');
        const what = r();
        if (what < 0.22 && categories.length && accounts.length) { const id = d.save('entry', entry(pick(categories).id, pick(accounts).id, { note: `${d.name}${step}`, amountMinor: Math.floor(r() * 1e6), day: `2026-12-${String(1 + Math.floor(r() * 28)).padStart(2, '0')}` })); made.add(id); say(`${d.name} adds ${id}`); }
        else if (what < 0.34 && entries.length) { const e = pick(entries); d.edit(e.id, { note: `${d.name}${step}e`, category: pick(categories.filter(c => c.data.kind === e.data.kind)).id }); say(`${d.name} edits ${e.id}`); }
        else if (what < 0.40 && entries.length) { const e = pick(entries); d.remove(e.id); removed.add(e.id); say(`${d.name} removes ${e.id}`); }
        else if (what < 0.44) { d.save('category', category(pick(['Pets', 'Books', 'Food', 'Gifts']) + pick(['', ' ']))); say(`${d.name} adds a category`); }
        else if (what < 0.47 && categories.length > 1) { const [x, y] = [pick(categories), pick(categories)]; if (x !== y) { d.remove(x.id, y.id); say(`${d.name} removes category ${x.data.name} for ${y.data.name}`); } }
        else if (what < 0.50 && categories.length) { const c = pick(categories); d.edit(c.id, { name: pick(['Meals', 'Pets', 'Home', 'Toys']) }); say(`${d.name} renames ${c.data.name} to ${d.records.get(c.id).data.name}`); }
        else if (what < 0.62) { // in the sheet
          const rows = g.rows('Transactions'); if (!rows.length) continue; const row = pick(rows);
          const act = r();
          if (act < 0.4) { g.type('Transactions', row.at, { Note: `sheet${step}` }, { trigger: chance(0.8) }); say(`sheet edits ${row.ID}`); }
          else if (act < 0.55) { g.type('Transactions', row.at, { Delete: true }); removed.add(row.ID); say(`sheet ticks ${row.ID}`); }
          else if (act < 0.65) { g.tab('Transactions').deleteRows(row.at, 1); say(`sheet loses ${row.ID}`); }
          else if (act < 0.8) { g.context.sortByDate(); say('sheet sorts'); }
          else if (act < 0.9) { const c = g.rows('Categories'); if (c.length) { const x = pick(c); g.type('Categories', x.at, { Name: pick(['Meals', 'Garden', 'Toys']) }); say(`sheet renames ${x.Name}`); } }
          else { g.type('Transactions', row.at, { Amount: pick(['oops', 12]) }); say(`sheet amount ${row.ID}`); }
        } else { // a sync, or one that goes wrong
          const luck = r(); let n = 0;
          const stop = Math.ceil(r() * 8);
          if (luck < 0.15) g.book.beforeWrite = () => { if (++n === stop) throw new Error('cut off'); };
          try { (chance(0.5) ? d.open : d.sync).call(d, q => { const a = g.post(q); if (luck > 0.85) throw new Error('lost'); return a; }, key); say(`${d.name} syncs`); } catch (e) { if (!/lost|failed/.test(e.message)) throw e; say(`${d.name} fails: ${e.reply?.detail ?? e.message}`); }
          g.book.beforeWrite = null;
          if (d.missing.length && chance(0.7)) { const deletes = chance(0.5); if (deletes) d.missing.forEach(m => removed.add(m.id)); d.settleMissing(deletes); say(`${d.name} ${deletes ? 'deletes' : 'puts back'} what is missing`); }
        }
      }
      // Then everybody mends the mistakes, answers the question and syncs. All must agree.
      for (const row of g.rows('Transactions')) if (row.Amount === 'oops') g.type('Transactions', row.at, { Amount: 7 });
      for (let i = 0; i < 4; i++) for (const d of devices) { g.clock.now += 1000; d.sync(q => g.post(q), key); if (d.missing.length) d.settleMissing(false); }
      for (const name of ['Categories', 'Transactions']) for (const row of g.rows(name)) if (row.Check) { // a name that is taken gets another one
        if (name === 'Categories') g.type(name, row.at, { Name: `Own ${row.at}` }); }
      for (let i = 0; i < 4; i++) for (const d of devices) { g.clock.now += 1000; d.sync(q => g.post(q), key); if (d.missing.length) d.settleMissing(false); }
      const [first, ...rest] = devices;
      for (const d of rest) assert.deepEqual(d.view(), first.view(), `${d.name} and ${first.name} differ`);
      for (const d of devices) { assert.equal(d.refused.size, 0, `${d.name} refused ${[...d.refused.values()]}`); assert.equal(d.inStep, true, `${d.name} in step`); }
      const inSheet = g.rows('Transactions');
      assert.deepEqual(inSheet.map(x => x.ID).sort(), first.all('entry').map(x => x.id).sort(), 'the sheet has the same rows');
      assert.deepEqual(inSheet.filter(x => x.Check), [], 'nothing left to check');
      for (const row of inSheet) { const e = first.records.get(row.ID).data; assert.deepEqual([Math.round(row.Amount * 100), row.Category.toLowerCase()], [e.amountMinor, first.records.get(e.category).data.name.toLowerCase()]); }
      for (const id of made) if (!removed.has(id)) assert.ok(first.records.get(id) && !first.records.get(id).deleted, `${id} was lost`);
      const revision = g.properties.get('REV'); for (const d of devices) assert.equal(d.open(q => g.post(q), key), true, 'quiet now'); assert.equal(g.properties.get('REV'), revision);
    } catch (e) { throw new Error(`seed ${seed}: ${String(e.message).slice(0, 600)}\n${said.slice(-45).join('\n')}`, { cause: e.stack }); }
  }
});
