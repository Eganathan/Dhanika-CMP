// The script and the stand-in for Google, one line of JSON in and one out, so that the app's own tests can talk to it.
import { createInterface } from 'node:readline';
import { google } from './google.mjs';
const g = google();
const orders = {
  key: () => g.properties.get('KEY'),
  rows: ({ tab }) => g.rows(tab),
  add: ({ tab, values }) => g.add(tab, values.Date ? { ...values, Date: new Date(`${values.Date}T00:00:00+05:30`) } : values),
  type: ({ tab, at, values }) => g.type(tab, at, values),
  remove: ({ tab, at }) => g.tab(tab).cells.splice(at - 1, 1),
};
for await (const line of createInterface({ input: process.stdin })) {
  const { order, ...rest } = JSON.parse(line);
  g.clock.now = Date.now();
  console.log(order ? JSON.stringify(orders[order](rest) ?? null) : g.context.doPost({ postData: { contents: line } }));
}
