package dev.eknath.sqliteweb

import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import org.w3c.dom.Worker
import kotlin.js.ExperimentalWasmJsInterop

/** A driver that keeps the database in this browser. Give it to `Room.databaseBuilder(...).setDriver(...)`. */
public fun browserSQLiteDriver(): WebWorkerSQLiteDriver = WebWorkerSQLiteDriver(sqliteWorker())

// Webpack finds the worker only when the whole expression stands here as it is.
@OptIn(ExperimentalWasmJsInterop::class)
private fun sqliteWorker(): Worker = js("""new Worker(new URL("sqlite-opfs-worker/worker.js", import.meta.url), { type: "module" })""")
