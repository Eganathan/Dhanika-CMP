// What the app has to do, as small as it can be. The Kotlin version follows this one, and the same tests show both do the same.
import { randomUUID } from 'node:crypto';

const ORDER = ['category', 'account', 'entry'];
const copy = v => JSON.parse(JSON.stringify(v));

export class Device {
  constructor(name, clock, { ahead = 0, page = 500 } = {}) {
    Object.assign(this, { name, clock, ahead, page, records: new Map(), since: 0, epoch: null, offset: 0, missing: [], refused: new Map(), inStep: false, stamp: null, checkedAt: 0 });
  }
  now() { return this.clock.now + this.ahead + this.offset; } // [ahead]: a clock that is wrong. [offset]: what the sheet said about it.

  // ---- what a person does ----
  save(tab, data, id = randomUUID()) {
    const before = this.records.get(id);
    // Later than the version it replaces, whatever the clock says: who has seen a change and changes it again is the newest.
    this.records.set(id, { tab, id, data: copy(data), deleted: false, dirty: true, changed: Math.max(this.now(), (before?.changed ?? -1) + 1) });
    this.refused.delete(id); this.inStep = false;
    return id;
  }
  edit(id, fields) { const r = this.records.get(id); return this.save(r.tab, { ...r.data, ...fields }, id); }
  remove(id, moveTo) {
    const r = this.records.get(id);
    if (r.tab === 'category') for (const e of this.users(id)) this.edit(e.id, { category: moveTo });
    Object.assign(r, { deleted: true, dirty: true, changed: Math.max(this.now(), r.changed + 1) });
    this.inStep = false;
  }
  users(id) { return this.all('entry').filter(e => [e.data.category, e.data.account, e.data.to].includes(id)); }
  all(tab) { return [...this.records.values()].filter(r => r.tab === tab && !r.deleted); }
  find(tab, name) { return this.all(tab).find(r => r.data.name === name); }

  // ---- syncing ----
  /** When the app opens or comes back. True when nothing had to be fetched. Once a day it compares everything anyway. */
  open(send, key) {
    const quiet = this.stamp && this.inStep && ![...this.records.values()].some(r => r.dirty) && this.clock.now - this.checkedAt < 864e5;
    if (quiet) {
      const reply = send({ key, v: 1, look: true, stamp: this.stamp });
      if (!reply.ok) throw Object.assign(new Error(reply.error), { reply });
      if (reply.same) return true;
    }
    this.sync(send, key);
    return false;
  }
  /** [send] takes a question and gives the answer, or throws when there is none. Nothing here is lost when it throws. */
  sync(send, key) {
    this.inStep = false; let compared = false;
    for (let round = 0; round < 200; round++) {
      const changes = [...this.records.values()].filter(r => r.dirty && !this.refused.has(r.id))
        .sort((a, b) => ORDER.indexOf(a.tab) - ORDER.indexOf(b.tab) || (a.tab !== 'entry' && a.deleted - b.deleted)).slice(0, this.page)
        .map(({ tab, id, changed, deleted, data }) => (deleted ? { tab, id, changed, deleted } : { tab, id, changed, data: copy(data) }));
      // Deleting a category waits until everything else is sent, as its transactions may be in a later part.
      const held = changes.filter(c => c.deleted && c.tab !== 'entry');
      const some = [...this.records.values()].filter(r => r.dirty && !this.refused.has(r.id)).length > changes.length;
      const now = some ? changes.filter(c => !held.includes(c)) : changes;
      const reply = send({ key, v: 1, device: this.name, since: this.since, epoch: this.epoch, changes: now.length || !held.length ? now : held });
      if (!reply.ok) throw Object.assign(new Error(reply.error), { reply });
      this.take(reply, now.length || !held.length ? now : held);
      const left = [...this.records.values()].some(r => r.dirty && !this.refused.has(r.id));
      if (!reply.more && !left) {
        const same = this.same(reply.totals);
        // Nothing is on its way and the numbers differ: something was missed. Fetch everything once, and only then say it isn't in step.
        if (!same && !this.refused.size && !compared) { compared = true; this.since = 0; continue; }
        this.inStep = same && !this.refused.size && !reply.missing.length;
        Object.assign(this, { stamp: reply.stamp, checkedAt: this.clock.now });
        return reply;
      }
    }
    throw new Error('never finished');
  }
  take(reply, sent) {
    this.offset = reply.now - (this.clock.now + this.ahead);
    if (reply.again) for (const r of this.records.values()) r.dirty = true; // the sheet went back in time: compare everything
    const unsure = new Set(reply.again ? [] : sent.filter(c => this.records.get(c.id)?.changed === c.changed).map(c => c.id));
    for (const id of unsure) this.records.get(id).dirty = false;
    for (const { id, why } of reply.refused) if (this.records.has(id)) { this.records.get(id).dirty = true; this.refused.set(id, why); }

    const records = [...reply.records].sort((a, b) => ORDER.indexOf(a.tab) - ORDER.indexOf(b.tab));
    for (const r of records.filter(r => !r.deleted)) {
      const mine = this.records.get(r.id);
      if (mine?.dirty && mine.changed > r.changed) continue; // changed again since, so that goes out next
      this.records.set(r.id, { tab: r.tab, id: r.id, data: copy(r.data), deleted: false, dirty: false, changed: r.changed });
      this.refused.delete(r.id);
    }
    for (const r of records.filter(r => r.deleted).reverse()) { // transactions before what they use
      const mine = this.records.get(r.id);
      if (!mine) continue;
      if (!r.into && mine.dirty && !mine.deleted && mine.changed > r.changed) continue;
      if (r.into) for (const e of this.users(r.id)) for (const k of ['category', 'account', 'to']) if (e.data[k] === r.id) e.data[k] = r.into;
      if (r.tab !== 'entry' && !r.into && this.users(r.id).length) { mine.dirty = true; mine.changed = Math.max(this.now(), r.changed + 1); continue; } // used here since
      Object.assign(mine, { deleted: true, dirty: false, changed: r.changed });
    }
    this.missing = reply.missing;
    this.since = reply.again ? 0 : reply.rev;
    this.epoch = reply.epoch;
  }
  totals() {
    const t = { categories: this.all('category').length, accounts: this.all('account').length, entries: 0, expense: 0, income: 0, transfer: 0 };
    for (const e of this.all('entry')) { t.entries++; t[e.data.kind.toLowerCase()] += e.data.amountMinor; }
    return t;
  }
  same(totals) { const mine = this.totals(); return Object.keys(mine).every(k => mine[k] === totals[k]); }

  /** The answer to "these rows are gone from the sheet": delete them here too, or put them back. */
  settleMissing(deletes) {
    for (const { id } of this.missing) { const r = this.records.get(id); if (!r || r.deleted) continue; if (deletes) this.remove(id); else this.save(r.tab, r.data, id); }
    this.missing = [];
  }
  view() { // everything a person can see, to compare devices
    const name = id => this.records.get(id)?.data.name ?? null;
    return {
      categories: this.all('category').map(r => [r.id, r.data.name, r.data.kind, r.data.limitMinor, r.data.archived]).sort(),
      accounts: this.all('account').map(r => [r.id, r.data.name, r.data.type, r.data.openingMinor]).sort(),
      entries: this.all('entry').map(({ id, data: d }) => [id, d.day, d.time, d.kind, d.amountMinor, name(d.category), name(d.account), name(d.to), d.note, d.tags.join('|')]).sort(),
    };
  }
}

export const category = (name, more) => ({ name, kind: 'Expense', color: 0xFFD9772B, limitMinor: null, archived: false, icon: 'Food', place: 0, ...more });
export const account = (name, more) => ({ name, type: 'Cash', purpose: '', openingMinor: 0, adjustMinor: 0, inSafetyNet: false, rateBasis: null, payout: null, startDay: null, endDay: null, monthlyMinor: null, archived: false, inNetWorth: true, ...more });
export const entry = (categoryId, accountId, more) => ({ kind: 'Expense', amountMinor: 25050, category: categoryId, account: accountId, to: null, day: '2026-12-17', time: '13:30', note: '', tags: [], ...more });
