package com.cashmemer.core.split

/** How the bill is divided between the people. */
enum class SplitMode {
    /** Everyone pays the same. */
    EQUAL,

    /** Each person has a number of shares (a couple counts 2, a child 1). */
    SHARES,

    /** Each person pays a percentage; the percentages should add up to 100. */
    PERCENT,

    /** Each person pays an amount you type. One person may be left empty to pay the rest. */
    EXACT,

    /** Each item is given to the people who shared it, and tax, fees and discount follow. */
    BY_ITEM,
}

/** In [SplitMode.BY_ITEM]: how tax, fees and discount (everything that is not an item) are shared. */
enum class ExtrasMode {
    /** In proportion to what each person's items came to. */
    PROPORTIONAL,

    /** The same amount each. */
    EQUAL,
}

data class SplitPerson(
    val id: String,
    val name: String,
    /** [SplitMode.SHARES]. */
    val shares: Double = 1.0,
    /** [SplitMode.PERCENT]. */
    val percent: Double = 0.0,
    /** [SplitMode.EXACT]. null means "the rest of the bill". */
    val exact: Double? = null,
    /** What this person has already put in: paid the shop, or fronted the whole bill. */
    val paid: Double = 0.0,
)

/** Who shared one item. An empty list means everybody did. */
data class ItemShare(val itemIndex: Int, val personIds: List<String>)

data class SplitPlan(
    val mode: SplitMode = SplitMode.EQUAL,
    val people: List<SplitPerson> = listOf(SplitPerson("p1", "Customer 1"), SplitPerson("p2", "Customer 2")),
    val itemShares: List<ItemShare> = emptyList(),
    val extras: ExtrasMode = ExtrasMode.PROPORTIONAL,
)

/** The money side of one line item, kept free of the app's model so this package stays easy to test. */
data class SplitLine(val name: String, val amount: Double)

data class SplitInput(
    val lines: List<SplitLine>,
    /** The grand total of the bill: items, tax, fees, minus discount. */
    val total: Double,
    val decimals: Int = 2,
)

data class SplitRow(
    val person: SplitPerson,
    /** What this person's own items came to ([SplitMode.BY_ITEM] only, else 0). */
    val itemsPart: Double,
    val owes: Double,
    val paid: Double,
    /** paid - owes. Positive: should get money back. Negative: still has to pay. */
    val balance: Double,
)

data class SplitTransfer(val fromId: String, val toId: String, val amount: Double)

data class SplitResult(
    val rows: List<SplitRow>,
    /** Things to fix before the split can be trusted, in plain words. */
    val problems: List<String>,
    /** Who pays whom to even things out, when somebody paid more than their share. */
    val transfers: List<SplitTransfer>,
    /** Bill total minus everything the people have paid so far. */
    val outstanding: Double,
    /** Bill total minus what is assigned to people; 0 when the split is complete. */
    val unassigned: Double,
) {
    val isValid: Boolean get() = problems.isEmpty()
}
