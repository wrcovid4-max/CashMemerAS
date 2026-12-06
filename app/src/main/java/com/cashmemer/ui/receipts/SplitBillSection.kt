package com.cashmemer.ui.receipts

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cashmemer.R
import com.cashmemer.core.split.ExtrasMode
import com.cashmemer.core.split.SplitEngine
import com.cashmemer.core.split.SplitInput
import com.cashmemer.core.split.SplitLine
import com.cashmemer.core.split.SplitMode
import com.cashmemer.core.split.SplitPlan
import com.cashmemer.core.split.SplitResult
import com.cashmemer.core.split.addPerson
import com.cashmemer.core.split.evenPercents
import com.cashmemer.core.split.markAllPaid
import com.cashmemer.core.split.paidBy
import com.cashmemer.core.split.removePerson
import com.cashmemer.core.split.toggleItemPerson
import com.cashmemer.core.split.updatePerson
import com.cashmemer.core.util.Format
import com.cashmemer.ui.components.InfoIcon

/**
 * Split the bill between any number of people, in any of five ways, with payments and "who pays
 * whom" tracking. The sums are done by [SplitEngine]; this file is only the screen for it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitBillSection(
    state: ReceiptFormState,
    onToggle: (Boolean) -> Unit,
    onChange: ((SplitPlan) -> SplitPlan) -> Unit,
) {
    val plan = state.split
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.split_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        InfoIcon(title = stringResource(R.string.split_title), body = stringResource(R.string.split_info))
        Switch(checked = plan != null, onCheckedChange = onToggle)
    }
    if (plan == null) return

    val lines = state.items.map { SplitLine(it.productName, it.lineTotal) }
    val result = SplitEngine.compute(plan, SplitInput(lines, state.total))
    val money = { v: Double -> Format.amountWithCurrency(v, state.currencyCode) }

    // How to divide it
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            SplitMode.EQUAL to R.string.split_mode_equal, SplitMode.SHARES to R.string.split_mode_shares,
            SplitMode.PERCENT to R.string.split_mode_percent, SplitMode.EXACT to R.string.split_mode_exact,
            SplitMode.BY_ITEM to R.string.split_mode_item,
        ).forEach { (m, label) -> FilterChip(plan.mode == m, { onChange { it.copy(mode = m) } }, { Text(stringResource(label)) }) }
    }

    // Who
    plan.people.forEach { p ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = p.name, onValueChange = { v -> onChange { it.updatePerson(p.id) { q -> q.copy(name = v.take(24)) } } },
                label = { Text(stringResource(R.string.split_person_name)) }, singleLine = true, modifier = Modifier.weight(1f),
            )
            when (plan.mode) {
                SplitMode.SHARES -> NumberField(p.shares, stringResource(R.string.split_shares), Modifier.width(92.dp)) { v -> onChange { it.updatePerson(p.id) { q -> q.copy(shares = v ?: 0.0) } } }
                SplitMode.PERCENT -> NumberField(p.percent, stringResource(R.string.split_percent), Modifier.width(92.dp)) { v -> onChange { it.updatePerson(p.id) { q -> q.copy(percent = v ?: 0.0) } } }
                SplitMode.EXACT -> NumberField(p.exact, stringResource(R.string.split_amount), Modifier.width(110.dp), placeholder = stringResource(R.string.split_rest)) { v -> onChange { it.updatePerson(p.id) { q -> q.copy(exact = v) } } }
                else -> Unit
            }
            if (plan.people.size > 2) {
                IconButton({ onChange { it.removePerson(p.id) } }) { Icon(Icons.Default.Delete, stringResource(R.string.split_remove_person)) }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ onChange { it.addPerson() } }, enabled = plan.people.size < 20) { Text(stringResource(R.string.split_add_person)) }
        if (plan.mode == SplitMode.PERCENT) OutlinedButton({ onChange { it.evenPercents() } }) { Text(stringResource(R.string.split_make_100)) }
    }

    // By item: who shared each line, and how tax and fees follow
    if (plan.mode == SplitMode.BY_ITEM) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.split_items_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            InfoIcon(title = stringResource(R.string.split_items_title), body = stringResource(R.string.split_items_info))
        }
        state.items.forEachIndexed { index, item ->
            val picked = plan.itemShares.firstOrNull { it.itemIndex == index }?.personIds
            Text("${item.productName} · ${money(item.lineTotal)}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                plan.people.forEach { p ->
                    FilterChip(picked?.contains(p.id) ?: true, { onChange { it.toggleItemPerson(index, p.id) } }, { Text(p.name.ifBlank { "?" }) })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.split_extras_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            InfoIcon(title = stringResource(R.string.split_extras_title), body = stringResource(R.string.split_extras_info))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(plan.extras == ExtrasMode.PROPORTIONAL, { onChange { it.copy(extras = ExtrasMode.PROPORTIONAL) } }, { Text(stringResource(R.string.split_extras_prop)) })
            FilterChip(plan.extras == ExtrasMode.EQUAL, { onChange { it.copy(extras = ExtrasMode.EQUAL) } }, { Text(stringResource(R.string.split_extras_equal)) })
        }
    }

    // Problems, in plain words
    result.problems.forEach { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }

    // The result
    Text(stringResource(R.string.split_summary_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
    result.rows.forEach { row ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(row.person.name.ifBlank { "?" } + " · " + money(row.owes), style = MaterialTheme.typography.bodyLarge)
                val status = when {
                    row.paid <= 0.0 -> null
                    row.balance < -0.004 -> stringResource(R.string.split_still_owes, money(-row.balance))
                    row.balance > 0.004 -> stringResource(R.string.split_gets_back, money(row.balance))
                    else -> stringResource(R.string.split_settled)
                }
                status?.let { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary) }
            }
            NumberField(row.person.paid, stringResource(R.string.split_paid), Modifier.width(104.dp)) { v -> onChange { it.updatePerson(row.person.id) { q -> q.copy(paid = v ?: 0.0) } } }
        }
    }
    var payerMenu by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton({ onChange { it.markAllPaid(result) } }) { Text(stringResource(R.string.split_all_paid)) }
        OutlinedButton({ payerMenu = true }) { Text(stringResource(R.string.split_one_paid)) }
        DropdownMenu(payerMenu, { payerMenu = false }) {
            DropdownMenuItem({ Text(stringResource(R.string.split_who_paid), fontSize = 12.sp) }, {}, enabled = false)
            plan.people.forEach { p -> DropdownMenuItem({ Text(p.name.ifBlank { "?" }) }, { payerMenu = false; onChange { it.paidBy(p.id, state.total) } }) }
        }
        OutlinedButton({ onChange { pl -> pl.copy(people = pl.people.map { it.copy(paid = 0.0) }) } }) { Text(stringResource(R.string.split_clear_paid)) }
    }
    if (result.transfers.isNotEmpty()) {
        Text(stringResource(R.string.split_settle_title), style = MaterialTheme.typography.titleSmall)
        result.transfers.forEach { t ->
            val from = plan.people.firstOrNull { it.id == t.fromId }?.name.orEmpty()
            val to = plan.people.firstOrNull { it.id == t.toId }?.name.orEmpty()
            Text(stringResource(R.string.split_transfer, from, to, money(t.amount)), fontSize = 14.sp)
        }
    }
    if (result.rows.any { it.paid > 0.0 } && result.outstanding > 0.004) {
        Text(stringResource(R.string.split_outstanding, money(result.outstanding)), fontSize = 13.sp)
    }

    val context = LocalContext.current
    val subject = stringResource(R.string.split_share_subject)
    TextButton({
        context.startActivity(Intent.createChooser(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, summaryText(state, plan, result, money)),
            subject,
        ))
    }) { Text(stringResource(R.string.split_share_summary)) }
}

private fun summaryText(state: ReceiptFormState, plan: SplitPlan, result: SplitResult, money: (Double) -> String): String = buildString {
    appendLine("${state.placeName.ifBlank { "Bill" }} · ${money(state.total)}")
    result.rows.forEach { r -> appendLine("${r.person.name.ifBlank { "?" }}: ${money(r.owes)}" + if (r.paid > 0.0 && r.balance >= -0.004) " (paid)" else "") }
    result.transfers.forEach { t ->
        val from = plan.people.firstOrNull { it.id == t.fromId }?.name.orEmpty()
        val to = plan.people.firstOrNull { it.id == t.toId }?.name.orEmpty()
        appendLine("$from pays $to ${money(t.amount)}")
    }
}.trim()

/** A number box that keeps what you type (like "12.") instead of rewriting it on every key press. */
@Composable
private fun NumberField(value: Double?, label: String, modifier: Modifier, placeholder: String? = null, onValue: (Double?) -> Unit) {
    fun show(v: Double?) = when {
        v == null || v == 0.0 -> ""
        v == v.toLong().toDouble() -> v.toLong().toString()
        else -> v.toString()
    }
    var text by remember { mutableStateOf(show(value)) }
    // Follow outside changes (for example "Make it 100%") without fighting what is being typed.
    LaunchedEffect(value) {
        val typed = text.replace(",", "").trim().toDoubleOrNull()
        if (typed != value && !(typed == null && (value == null || value == 0.0))) text = show(value)
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            text = raw
            onValue(raw.replace(",", "").trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull())
        },
        label = { Text(label) },
        placeholder = if (placeholder != null) ({ Text(placeholder) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
