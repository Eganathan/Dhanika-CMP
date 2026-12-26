package dev.eknath.dhanika

import dev.eknath.dhanika.data.sheet.SheetHttp
import dev.eknath.dhanika.data.sheet.SheetSync
import dev.eknath.dhanika.ui.sheet.SheetViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.random.Random
import dev.eknath.dhanika.ui.budget.BudgetsViewModel
import dev.eknath.dhanika.ui.analysis.AnalysisViewModel
import dev.eknath.dhanika.ui.entry.EntryDetailViewModel
import androidx.room3.RoomDatabase
import dev.eknath.dhanika.data.AppDatabase
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.WidgetStore
import dev.eknath.dhanika.data.open
import dev.eknath.dhanika.ui.AccountFilter
import dev.eknath.dhanika.ui.AppViewModel
import dev.eknath.dhanika.ui.EntryRoute
import dev.eknath.dhanika.ui.accounts.AccountFormViewModel
import dev.eknath.dhanika.ui.accounts.AccountViewModel
import dev.eknath.dhanika.ui.accounts.AccountsViewModel
import dev.eknath.dhanika.ui.budget.BudgetViewModel
import dev.eknath.dhanika.ui.categories.CategoriesViewModel
import dev.eknath.dhanika.ui.categories.TagsViewModel
import dev.eknath.dhanika.ui.entry.EntryViewModel
import dev.eknath.dhanika.ui.data.DataViewModel
import dev.eknath.dhanika.ui.home.HomeViewModel
import dev.eknath.dhanika.ui.repeats.RepeatsViewModel
import dev.eknath.dhanika.ui.transactions.TransactionsViewModel
import dev.eknath.dhanika.ui.widgets.WidgetEditorViewModel
import dev.eknath.dhanika.ui.widgets.WidgetsViewModel
import dev.eknath.dhanika.widget.dhanikaWidgets
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

/** Gives the database builder, which needs a file path from each platform. */
internal expect val platformModule: Module

/** What this kind of device is called in somebody's sheet. */
internal expect val deviceName: String

/** In a browser: "iphone", "android", "mac", "windows", "linux" or "other", and whether Dhanika is installed there as a web app. Null in an app. */
internal expect val browserOn: Pair<String, Boolean>?

/** Whether what is saved here may be deleted without anyone asking: in a browser that didn't agree to keep it. Never in an app. */
internal expect suspend fun browserMayClearData(): Boolean

/** What the website's version.txt says now (webApp/build.gradle.kts), past the browser's HTTP cache. Null where it can't be told, and in an app. */
internal expect suspend fun publishedVersion(): String?

/** Loads the page again, which opens the published version. Only in a browser. */
internal expect fun reload()

private val appModule = module {
    single<AppDatabase> { get<RoomDatabase.Builder<AppDatabase>>().open() }
    single { Ledger(get<AppDatabase>().ledger()).also { it.warm() } }
    single { AccountFilter(get()) }
    single { SheetHttp() }
    single {
        val name = "$deviceName ${Random.nextInt(0x1000, 0x10000).toString(16)}" // kept once it is connected
        SheetSync(get<AppDatabase>().sync(), CoroutineScope(SupervisorJob() + Dispatchers.Default), name, post = get<SheetHttp>()::post).also { it.follow() }
    }
    single { WidgetStore(get<AppDatabase>().widgets()) }
    single { dhanikaWidgets(get()) }
    viewModelOf(::AppViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::TransactionsViewModel)
    viewModelOf(::AccountsViewModel)
    viewModelOf(::CategoriesViewModel)
    viewModelOf(::TagsViewModel)
    viewModelOf(::BudgetsViewModel)
    viewModelOf(::RepeatsViewModel)
    viewModelOf(::DataViewModel)
    viewModelOf(::SheetViewModel)
    viewModelOf(::WidgetsViewModel)
    viewModel { values -> BudgetViewModel(values.getOrNull(), get()) }
    viewModel { (id: Long) -> WidgetEditorViewModel(id, get(), get()) }
    viewModel { (form: EntryRoute) -> EntryViewModel(form, get(), get(), get()) }
    viewModel { (start: String) -> AnalysisViewModel(start, get(), get(), get()) }
    viewModel { (id: Long) -> EntryDetailViewModel(id, get()) }
    viewModel { (id: Long) -> AccountViewModel(id, get()) }
    viewModel { (id: Long) -> AccountFormViewModel(id, get(), get()) }
}

fun initKoin(config: KoinAppDeclaration = {}) {
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return // already started
    startKoin {
        config()
        modules(platformModule, appModule)
    }
}
