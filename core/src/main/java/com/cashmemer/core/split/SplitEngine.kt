package com.cashmemer.core.split

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Works out who owes what. All the arithmetic is done in whole minor units (paisa, cents) so
 * the shares always add up to the bill exactly, with no stray fraction of a coin.
 */
object SplitEngine {

    fun compute(plan: SplitPlan, input: SplitInput): SplitResult {
        val unit = 10.0.pow(input.decimals)
        fun minor(v: Double) = (v * unit).roundToLong()
        fun major(m: Long) = m / unit

        val people = plan.people
        val n = people.size
        val total = minor(input.total.coerceAtLeast(0.0))
        val problems = mutableListOf<String>()
        if (n < 2) problems += "Add at least two people to split the bill."

        val itemsPart = LongArray(n)
        var owes = LongArray(n)

        when (plan.mode) {
            SplitMode.EQUAL -> owes = allocate(total, List(n) { 1.0 })

            SplitMode.SHARES -> {
                val w = people.map { it.shares }
                if (n > 0 && w.sum() <= 0.0) problems += "Give at least one person a share."
                owes = allocate(total, w)
            }

            SplitMode.PERCENT -> {
                val sum = people.sumOf { it.percent }
                if (n > 0 && abs(sum - 100.0) > 0.01) {
                    problems += "Percentages add up to ${trim(sum)}%, not 100%."
                }
                owes = allocate(total, people.map { it.percent })
            }

            SplitMode.EXACT -> {
                val fixed = people.map { p -> p.exact?.let { minor(it.coerceAtLeast(0.0)) } }
                val sumFixed = fixed.filterNotNull().sum()
                val restIndex = fixed.indexOfFirst { it == null }
                if (restIndex >= 0) {
                    val rest = total - sumFixed
                    if (rest < 0) problems += "The amounts add up to ${fmt(major(-rest))} more than the bill."
                    owes = LongArray(n) { i -> fixed[i] ?: max(rest, 0L) }
                } else {
                    owes = LongArray(n) { i -> fixed[i] ?: 0L }
                    val diff = total - sumFixed
                    if (diff > 0) problems += "${fmt(major(diff))} of the bill is not given to anyone yet."
                    if (diff < 0) problems += "The amounts add up to ${fmt(major(-diff))} more than the bill."
                }
            }

            SplitMode.BY_ITEM -> {
                val index = people.mapIndexed { i, p -> p.id to i }.toMap()
                var itemsTotal = 0L
                input.lines.forEachIndexed { idx, line ->
                    val amount = minor(line.amount)
                    itemsTotal += amount
                    val named = plan.itemShares.firstOrNull { it.itemIndex == idx }
                        ?.personIds?.mapNotNull { index[it] }?.distinct().orEmpty()
                    val sharers = named.ifEmpty { people.indices.toList() }
                    if (sharers.isNotEmpty()) {
                        val parts = allocate(amount, List(sharers.size) { 1.0 })
                        sharers.forEachIndexed { k, pi -> itemsPart[pi] += parts[k] }
                    }
                }
                // Tax, fees and discount: everything that is not an item. It can be negative (a discount).
                val rest = total - itemsTotal
                val extra = when (plan.extras) {
                    ExtrasMode.EQUAL -> allocateSigned(rest, List(n) { 1.0 })
                    ExtrasMode.PROPORTIONAL -> allocateSigned(rest, itemsPart.map { it.toDouble() })
                }
                owes = LongArray(n) { i -> itemsPart[i] + extra[i] }
            }
        }

        val paid = LongArray(n) { minor(people[it].paid.coerceAtLeast(0.0)) }
        val rows = people.mapIndexed { i, p ->
            SplitRow(p, major(itemsPart[i]), major(owes[i]), major(paid[i]), major(paid[i] - owes[i]))
        }
        val assigned = owes.sum()
        val transfers = if (paid.sum() > 0L) settle(people, LongArray(n) { paid[it] - owes[it] }, ::major) else emptyList()

        return SplitResult(
            rows = rows,
            problems = problems,
            transfers = transfers,
            outstanding = major(total - paid.sum()),
            unassigned = major(total - assigned),
        )
    }

    /** Shares [total] by [weights]. The pieces always add up to [total]; the odd coins go to the biggest remainders. */
    internal fun allocate(total: Long, weights: List<Double>): LongArray {
        val n = weights.size
        if (n == 0) return LongArray(0)
        val w = weights.map { it.coerceAtLeast(0.0) }
        val usable = if (w.sum() <= 0.0) List(n) { 1.0 } else w
        val s = usable.sum()
        val exact = usable.map { total.toDouble() * it / s }
        val floors = LongArray(n) { floor(exact[it]).toLong() }
        var left = total - floors.sum()
        val order = exact.indices.sortedWith(compareByDescending<Int> { exact[it] - floors[it] }.thenBy { it })
        var k = 0
        while (left > 0) { floors[order[k % n]]++; left--; k++ }
        return floors
    }

    internal fun allocateSigned(total: Long, weights: List<Double>): LongArray =
        if (total < 0) allocate(-total, weights).let { a -> LongArray(a.size) { -a[it] } } else allocate(total, weights)

    /** Fewest payments that settle the balances: biggest debtor pays biggest creditor first. */
    private fun settle(people: List<SplitPerson>, balance: LongArray, major: (Long) -> Double): List<SplitTransfer> {
        val debtors = balance.indices.filter { balance[it] < 0 }.map { it to -balance[it] }.sortedByDescending { it.second }.toMutableList()
        val creditors = balance.indices.filter { balance[it] > 0 }.map { it to balance[it] }.sortedByDescending { it.second }.toMutableList()
        val out = mutableListOf<SplitTransfer>()
        var d = 0; var c = 0
        while (d < debtors.size && c < creditors.size) {
            val pay = min(debtors[d].second, creditors[c].second)
            if (pay > 0) out += SplitTransfer(people[debtors[d].first].id, people[creditors[c].first].id, major(pay))
            debtors[d] = debtors[d].first to debtors[d].second - pay
            creditors[c] = creditors[c].first to creditors[c].second - pay
            if (debtors[d].second == 0L) d++
            if (creditors[c].second == 0L) c++
        }
        return out
    }

    private fun trim(v: Double) = if (v == floor(v)) v.toLong().toString() else String.format(java.util.Locale.US, "%.2f", v)
    private fun fmt(v: Double) = String.format(java.util.Locale.US, "%.2f", v)
}

// ---------------------------------------------------------------------------------------------
// Editing helpers: the UI calls these so the rules live in one tested place.
// ---------------------------------------------------------------------------------------------

private fun nextId(plan: SplitPlan): String {
    var i = plan.people.size + 1
    while (plan.people.any { it.id == "p$i" }) i++
    return "p$i"
}

fun SplitPlan.addPerson(): SplitPlan {
    if (people.size >= 20) return this
    val id = nextId(this)
    val n = people.size + 1
    return copy(people = people + SplitPerson(id, "Customer $n"))
}

fun SplitPlan.removePerson(id: String): SplitPlan {
    if (people.size <= 2) return this
    return copy(
        people = people.filterNot { it.id == id },
        itemShares = itemShares.map { s -> s.copy(personIds = s.personIds - id) },
    )
}

fun SplitPlan.updatePerson(id: String, change: (SplitPerson) -> SplitPerson): SplitPlan =
    copy(people = people.map { if (it.id == id) change(it) else it })

/** Splits 100% evenly (the last person takes the odd bit so it adds up exactly). */
fun SplitPlan.evenPercents(): SplitPlan {
    val n = people.size
    if (n == 0) return this
    val each = (10000 / n) / 100.0
    val last = ((10000 - (10000 / n) * (n - 1)) / 100.0)
    return copy(people = people.mapIndexed { i, p -> p.copy(percent = if (i == n - 1) last else each) })
}

/** Switches [personId] on or off for one item. When nobody is picked, everybody shares it. */
fun SplitPlan.toggleItemPerson(itemIndex: Int, personId: String): SplitPlan {
    val current = itemShares.firstOrNull { it.itemIndex == itemIndex }?.personIds
        ?: people.map { it.id } // not set yet = everybody, so a tap removes just that person
    val next = if (personId in current) current - personId else current + personId
    val rest = itemShares.filterNot { it.itemIndex == itemIndex }
    // Everyone selected is the same as "not set".
    return if (next.size == people.size || next.isEmpty()) copy(itemShares = rest)
    else copy(itemShares = rest + ItemShare(itemIndex, next))
}

/** An item was deleted from the bill: drop its sharing and shift the ones after it. */
fun SplitPlan.afterItemRemoved(index: Int): SplitPlan = copy(
    itemShares = itemShares.filter { it.itemIndex != index }.map { if (it.itemIndex > index) it.copy(itemIndex = it.itemIndex - 1) else it },
)

/** Everyone has paid their own share (the usual case at the counter). */
fun SplitPlan.markAllPaid(result: SplitResult): SplitPlan =
    copy(people = people.map { p -> p.copy(paid = result.rows.firstOrNull { it.person.id == p.id }?.owes ?: p.paid) })

/** One person paid the whole bill, so everybody else owes them. */
fun SplitPlan.paidBy(payerId: String, total: Double): SplitPlan =
    copy(people = people.map { it.copy(paid = if (it.id == payerId) total else 0.0) })
