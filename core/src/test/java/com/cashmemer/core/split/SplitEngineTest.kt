package com.cashmemer.core.split

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SplitEngineTest {
    private fun input(total: Double, vararg lines: Double) =
        SplitInput(lines.mapIndexed { i, a -> SplitLine("Item $i", a) }, total)

    private fun owes(r: SplitResult) = r.rows.map { it.owes }

    @Test fun equalSplitAddsUpToTheCent() {
        val r = SplitEngine.compute(SplitPlan(people = List(3) { SplitPerson("p$it", "P$it") }), input(100.0))
        assertEquals(100.0, owes(r).sum(), 1e-9)
        assertEquals(listOf(33.34, 33.33, 33.33), owes(r))
    }

    @Test fun sharesWeightThePeople() {
        val plan = SplitPlan(SplitMode.SHARES, listOf(SplitPerson("a", "A", shares = 2.0), SplitPerson("b", "B", shares = 1.0)))
        assertEquals(listOf(66.67, 33.33), owes(SplitEngine.compute(plan, input(100.0))))
    }

    @Test fun percentMustReachOneHundred() {
        val plan = SplitPlan(SplitMode.PERCENT, listOf(SplitPerson("a", "A", percent = 50.0), SplitPerson("b", "B", percent = 40.0)))
        val r = SplitEngine.compute(plan, input(200.0))
        assertTrue(r.problems.single().contains("90%"))
    }

    @Test fun evenPercentsAddUpToExactlyOneHundred() {
        val p = SplitPlan(people = List(3) { SplitPerson("p$it", "P$it") }).evenPercents()
        assertEquals(100.0, p.people.sumOf { it.percent }, 1e-9)
    }

    @Test fun exactWithARestPerson() {
        val plan = SplitPlan(SplitMode.EXACT, listOf(SplitPerson("a", "A", exact = 30.0), SplitPerson("b", "B", exact = null)))
        val r = SplitEngine.compute(plan, input(100.0))
        assertEquals(listOf(30.0, 70.0), owes(r)); assertTrue(r.isValid)
    }

    @Test fun exactOverTheBillIsReported() {
        val plan = SplitPlan(SplitMode.EXACT, listOf(SplitPerson("a", "A", exact = 80.0), SplitPerson("b", "B", exact = 40.0)))
        assertTrue(SplitEngine.compute(plan, input(100.0)).problems.isNotEmpty())
    }

    @Test fun byItemSharesTaxInProportion() {
        // A: 60 alone + half of a shared 20 = 70. B: 20 alone + half of the shared 20 = 30. Tax 10 follows 70:30.
        val plan = SplitPlan(SplitMode.BY_ITEM, listOf(SplitPerson("a", "A"), SplitPerson("b", "B")),
            itemShares = listOf(ItemShare(0, listOf("a")), ItemShare(1, listOf("b"))))
        val r = SplitEngine.compute(plan, input(110.0, 60.0, 20.0, 20.0))
        assertEquals(listOf(77.0, 33.0), owes(r))
    }

    @Test fun discountIsSharedToo() {
        val plan = SplitPlan(SplitMode.BY_ITEM, listOf(SplitPerson("a", "A"), SplitPerson("b", "B")), itemShares = listOf(ItemShare(0, listOf("a")), ItemShare(1, listOf("b"))))
        val r = SplitEngine.compute(plan, input(90.0, 50.0, 50.0))
        assertEquals(listOf(45.0, 45.0), owes(r))
    }

    @Test fun whoPaysWhomWhenOnePersonFrontedTheBill() {
        val plan = SplitPlan(people = List(3) { SplitPerson("p$it", "P$it") }).paidBy("p0", 90.0)
        val r = SplitEngine.compute(plan, input(90.0))
        assertEquals(2, r.transfers.size)
        assertTrue(r.transfers.all { it.toId == "p0" && it.amount == 30.0 })
    }

    @Test fun toggleItemPersonTreatsUnsetAsEveryone() {
        val plan = SplitPlan(people = List(3) { SplitPerson("p$it", "P$it") })
        val one = plan.toggleItemPerson(0, "p1")
        assertEquals(listOf("p0", "p2"), one.itemShares.single().personIds)
        assertTrue(one.toggleItemPerson(0, "p1").itemShares.isEmpty())
    }

    @Test fun removingAnItemShiftsLaterOnes() {
        val plan = SplitPlan(itemShares = listOf(ItemShare(1, listOf("p1")), ItemShare(2, listOf("p2"))))
        assertEquals(listOf(0, 1), plan.afterItemRemoved(0).itemShares.map { it.itemIndex })
    }
}
