package dev.eknath.dhanika.ui.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dev.eknath.dhanika.data.CategorySpend
import dev.eknath.dhanika.data.Ledger
import dev.eknath.dhanika.data.MonthSummary
import dev.eknath.dhanika.designsystem.Meter
import dev.eknath.dhanika.designsystem.MoneyText
import dev.eknath.dhanika.designsystem.Page
import dev.eknath.dhanika.designsystem.Panel
import dev.eknath.dhanika.designsystem.ScreenTitle
import dev.eknath.dhanika.designsystem.SectionTitle
import dev.eknath.dhanika.designsystem.Space
import dev.eknath.dhanika.designsystem.highlightPast
import dev.eknath.dhanika.state.asContent
import dev.eknath.dhanika.state.stateFor
import dev.eknath.dhanika.ui.ContentHost
import dev.eknath.dhanika.ui.LimitDialog
import dev.eknath.dhanika.ui.dotColor
import dev.eknath.dhanika.ui.money
import dev.eknath.dhanika.ui.rememberFail
import dev.eknath.dhanika.ui.write
import dev.eknath.dhanika.util.currentMonth
import dhanika.shared.generated.resources.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

data class BudgetData(val month: MonthSummary, val categories: List<CategorySpend>)

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetViewModel(private val ledger: Ledger) : ViewModel() {
    val state = currentMonth().flatMapLatest { combine(ledger.summary(it), ledger.spending(it), ::BudgetData) }
        .asContent().stateFor(viewModelScope)

    fun setTotal(limitMinor: Long?, onFail: () -> Unit) = write(onFail) { ledger.change { it.copy(monthlyLimitMinor = limitMinor) } }
    fun setCategory(id: Long, limitMinor: Long?, onFail: () -> Unit) = write(onFail) { ledger.setCategoryLimit(id, limitMinor) }
}

private const val TOTAL = 0L

@Composable
fun BudgetScreen() {
    val model = koinViewModel<BudgetViewModel>()
    val state by model.state.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf<Long?>(null) } // a category, or TOTAL
    val fail = rememberFail()
    Page(maxWidth = 640) {
        ScreenTitle(stringResource(Res.string.budget))
        ContentHost(state) { data ->
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    Panel {
                        SectionTitle(stringResource(Res.string.monthly_limit)) { TextButton({ editing = TOTAL }) { Text(stringResource(Res.string.change)) } }
                        LimitStatus(data.month.spentMinor, data.month.limitMinor)
                    }
                }
                item { SectionTitle(stringResource(Res.string.category_limits), Modifier.padding(top = Space.xl)) }
                items(data.categories, key = { it.id }) { item ->
                    Column(
                        Modifier.highlightPast().fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { editing = item.id }.padding(Space.s),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge)
                        LimitStatus(item.spentMinor, item.limitMinor, item.color)
                    }
                }
            }
            editing?.let { id ->
                val category = data.categories.find { it.id == id }
                LimitDialog(
                    title = category?.name ?: stringResource(Res.string.monthly_limit),
                    current = if (id == TOTAL) data.month.limitMinor else category?.limitMinor,
                    onSave = { if (id == TOTAL) model.setTotal(it, fail) else model.setCategory(id, it, fail) },
                    onClose = { editing = null },
                )
            }
        }
    }
}

@Composable
private fun LimitStatus(spent: Long, limit: Long?, color: Long? = null) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    if (limit != null) Meter(spent.toFloat() / limit, color = color?.let(::dotColor) ?: MaterialTheme.colorScheme.primary)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (limit == null) stringResource(Res.string.no_limit) else stringResource(Res.string.spent_of, money(spent), money(limit)),
            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = quiet,
        )
        when {
            limit == null -> MoneyText(money(spent), style = MaterialTheme.typography.titleSmall)
            spent > limit -> MoneyText(stringResource(Res.string.over_by, money(spent - limit)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
            else -> MoneyText(stringResource(Res.string.left, money(limit - spent)), style = MaterialTheme.typography.titleSmall)
        }
    }
}
