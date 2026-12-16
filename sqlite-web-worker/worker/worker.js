// Runs SQLite for androidx.sqlite's WebWorkerSQLiteDriver, whose documentation describes these messages.
// The database lives in the browser's private file system (OPFS). The "SAH pool" way of storing it needs no special
// server headers, so any static host works, but only one tab can have the database open at a time.
import sqlite3InitModule from "@sqlite.org/sqlite-wasm";

const databases = new Map();
const statements = new Map();
let nextId = 1;

const ready = sqlite3InitModule().then((sqlite3) => sqlite3.installOpfsSAHPoolVfs({}));

const commands = {
  async open({ fileName }) {
    const pool = await ready;
    const databaseId = nextId++;
    databases.set(databaseId, new pool.OpfsSAHPoolDb(fileName.startsWith("/") ? fileName : `/${fileName}`));
    return { databaseId };
  },

  prepare({ databaseId, sql }) {
    const statement = databases.get(databaseId).prepare(sql);
    const statementId = nextId++;
    statements.set(statementId, statement);
    return { statementId, parameterCount: statement.parameterCount, columnNames: statement.columnCount ? statement.getColumnNames([]) : [] };
  },

  step({ statementId, bindings }) {
    const statement = statements.get(statementId);
    const rows = [];
    const columnTypes = [];
    try {
      for (let i = 0; i < bindings.length; i++) statement.bind(i + 1, bindings[i] ?? null);
      while (statement.step()) {
        if (rows.length === 0) for (let i = 0; i < statement.columnCount; i++) columnTypes.push(statement.getColumnType?.(i) ?? typeOf(statement.get(i)));
        rows.push(statement.get([]));
      }
    } finally {
      statement.reset(true); // ready to run again with other values
    }
    return { rows, columnTypes };
  },

  close({ statementId, databaseId }) {
    if (statementId != null) {
      statements.get(statementId)?.finalize();
      statements.delete(statementId);
    }
    if (databaseId != null) {
      databases.get(databaseId)?.close();
      databases.delete(databaseId);
    }
  },
};

// SQLite's own numbers: integer, float, text, blob, null.
function typeOf(value) {
  if (value === null) return 5;
  if (typeof value === "string") return 3;
  if (typeof value === "number" || typeof value === "bigint") return Number.isInteger(Number(value)) ? 1 : 2;
  return 4;
}

// One at a time and in order: opening takes a while, and a later message must not overtake it.
let last = Promise.resolve();
onmessage = ({ data: { id, data } }) => {
  last = last.then(async () => {
    try {
      const result = await commands[data.cmd](data);
      if (data.cmd !== "close") postMessage({ id, data: result });
    } catch (error) {
      if (data.cmd !== "close") postMessage({ id, error: error?.message ?? String(error) });
    }
  });
};
