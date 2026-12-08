package com.cashmemer.core.data

import androidx.room.withTransaction

import android.content.Context
import com.cashmemer.core.model.CurrencyRate
import com.cashmemer.core.model.Member
import com.cashmemer.core.model.Product
import com.cashmemer.core.model.Receipt
import com.cashmemer.core.model.ReceiptAnnotation
import com.cashmemer.core.network.ExchangeRateApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single entry point for app data. Both the phone and the watch talk to this
 * rather than to Room directly, so the sync payload stays in one place.
 */
class CashMemerRepository private constructor(context: Context) {

    private val db = CashMemerDatabase.get(context)
    private val receipts = db.receiptDao()
    private val products = db.productDao()
    private val members = db.memberDao()
    private val rates = db.currencyRateDao()

    // ---- Receipts -----------------------------------------------------------

    fun observeReceipts(): Flow<List<Receipt>> = receipts.observeAll()

    fun searchReceipts(query: String, from: Long, to: Long): Flow<List<Receipt>> =
        receipts.search(query, from, to)

    suspend fun recentReceipts(limit: Int = 10): List<Receipt> = receipts.recent(limit)

    /** Snapshot reads used by the cloud sync layer. */
    suspend fun allReceiptsOnce(): List<Receipt> = receipts.allOnce()

    suspend fun allProductsOnce(): List<Product> = products.allOnce()

    suspend fun allMembersOnce(): List<Member> = members.allOnce()

    /** Clears every account-owned local record without touching Firestore or exported backups. */
    suspend fun clearLocalData() {
        db.withTransaction {
            receipts.clear()
            products.clear()
            members.clear()
            rates.clear()
        }
    }

    /** Replaces local data wholesale — used when restoring from the cloud. */
    suspend fun replaceAll(
        newReceipts: List<Receipt>,
        newProducts: List<Product>,
        newMembers: List<Member>,
    ) {
        db.withTransaction {
            receipts.clear()
            products.clear()
            members.clear()
            newReceipts.forEach { receipts.insert(it) }
            newProducts.forEach { products.upsert(it) }
            newMembers.forEach { members.upsert(it) }
        }
    }

    suspend fun replaceReceipts(newReceipts: List<Receipt>) {
        receipts.clear()
        newReceipts.forEach { receipts.insert(it) }
    }

    suspend fun receipt(id: Long): Receipt? = receipts.byId(id)

    suspend fun saveReceipt(receipt: Receipt): Long {
        // Every save stamps the receipt, so sync can tell which device's copy is the newer one.
        val stamped = receipt.copy(updatedAt = System.currentTimeMillis())
        return if (stamped.id == 0L) receipts.insert(stamped)
        else stamped.id.also { receipts.update(stamped) }
    }

    /**
     * Applies receipts from the cloud without deleting anything: a receipt is taken only if this device
     * has no copy or the cloud copy is newer. Returns how many were applied.
     */
    suspend fun mergeReceipts(remote: List<Receipt>): Int = remote.count { incoming ->
        val local = receipts.byId(incoming.id)
        val take = local == null || incoming.updatedAt > local.updatedAt
        if (take) receipts.insert(incoming)
        take
    }

    suspend fun deleteReceipts(ids: List<Long>) = receipts.deleteByIds(ids)

    suspend fun setPinned(id: Long, pinned: Boolean) =
        receipts.setPinned(id, pinned, System.currentTimeMillis())

    /** Persists the marks made on a memo in the viewer. */
    suspend fun setAnnotations(id: Long, annotations: List<ReceiptAnnotation>) =
        receipts.setAnnotations(id, ReceiptAnnotationCodec.encode(annotations), System.currentTimeMillis())

    // ---- Products -----------------------------------------------------------

    fun observeProducts(): Flow<List<Product>> = products.observeAll()

    fun observePriceList(): Flow<List<Product>> = products.observePriceList()

    suspend fun productByBarcode(barcode: String): Product? = products.byBarcode(barcode)

    /** Applies newer cloud products by the existing Android numeric primary key. */
    suspend fun mergeProducts(remote: List<Product>): Int {
        val bySyncId = products.allOnce().associateBy { it.syncId }.toMutableMap()
        val byLegacyId = products.allOnce().associateBy { it.id }.toMutableMap()
        var changed = 0
        for (incoming in remote) {
            if (incoming.syncId.isBlank()) continue
            val existing = bySyncId[incoming.syncId]
                ?: incoming.id.takeIf { it > 0L }?.let { byLegacyId[it] }
            if (existing != null) {
                if (incoming.updatedAt > existing.updatedAt) {
                    val merged = incoming.copy(id = existing.id, syncId = existing.syncId)
                    products.upsert(merged)
                    bySyncId[merged.syncId] = merged
                    byLegacyId[merged.id] = merged
                    changed++
                }
            } else {
                val insertedId = products.upsert(incoming.copy(id = 0L))
                val inserted = incoming.copy(id = insertedId)
                bySyncId[inserted.syncId] = inserted
                byLegacyId[inserted.id] = inserted
                changed++
            }
        }
        return changed
    }

    /** Shared UUIDs map iOS-created members onto stable local Room rows. */
    suspend fun mergeMembers(remote: List<Member>): Int {
        val bySyncId = members.allOnce().associateBy { it.syncId }.toMutableMap()
        val byLegacyId = members.allOnce().associateBy { it.id }.toMutableMap()
        // Last resort: the same person (name, phone, email) under a different id is the same member, not a new one.
        val byIdentity = members.allOnce().mapNotNull { m -> memberKey(m)?.let { it to m } }.toMap().toMutableMap()
        var changed = 0
        for (incoming in remote) {
            if (incoming.syncId.isBlank()) continue
            val existing = bySyncId[incoming.syncId]
                ?: incoming.id.takeIf { it > 0L }?.let { byLegacyId[it] }
                ?: memberKey(incoming)?.let { byIdentity[it] }
            if (existing != null) {
                if (incoming.updatedAt > existing.updatedAt) {
                    val merged = incoming.copy(id = existing.id, syncId = existing.syncId)
                    members.upsert(merged)
                    bySyncId[merged.syncId] = merged
                    byLegacyId[merged.id] = merged
                    changed++
                }
            } else {
                val insertedId = members.upsert(incoming.copy(id = 0L))
                val inserted = incoming.copy(id = insertedId)
                bySyncId[inserted.syncId] = inserted
                byLegacyId[inserted.id] = inserted
                memberKey(inserted)?.let { byIdentity[it] = inserted }
                changed++
            }
        }
        return changed
    }

    suspend fun saveProduct(product: Product): Long =
        products.upsert(product.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteProduct(product: Product) = products.delete(product)

    suspend fun setProductArchived(id: Long, archived: Boolean) =
        products.setArchived(id, archived, System.currentTimeMillis())

    // ---- Members ------------------------------------------------------------

    /** Members that are not archived: the directory and the pickers on receipts. */
    fun observeMembers(): Flow<List<Member>> = members.observeActive()

    fun observeArchivedMembers(): Flow<List<Member>> = members.observeArchived()

    suspend fun setMemberArchived(id: Long, archived: Boolean) = members.setArchived(id, archived, System.currentTimeMillis())

    private fun memberKey(m: Member): String? {
        val name = m.name.trim().lowercase().replace(Regex("\\s+"), " ")
        if (name.isEmpty()) return null
        return name + "|" + m.phone.filter { it.isDigit() } + "|" + m.email.trim().lowercase()
    }

    /**
     * Merges members that are the same person under different ids (same name, phone and email): receipts are
     * moved to the one that is kept and the copies are removed. This repairs lists that grew on every sync.
     */
    suspend fun dedupeMembers(): Int {
        var removed = 0
        members.allOnce().groupBy { memberKey(it) ?: "#" + it.id }.values.filter { it.size > 1 }.forEach { group ->
            val keep = group.minByOrNull { it.id } ?: return@forEach
            val newest = group.maxByOrNull { it.updatedAt } ?: keep
            val merged = newest.copy(id = keep.id, syncId = keep.syncId, createdAt = keep.createdAt, archived = group.all { it.archived })
            if (merged != keep) members.upsert(merged)
            group.filter { it.id != keep.id }.forEach { dup ->
                receipts.reassignMember(dup.id, keep.id)
                members.deleteById(dup.id)
                removed++
            }
        }
        return removed
    }

    suspend fun saveMember(member: Member): Long = members.upsert(member.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteMember(member: Member) = members.delete(member)

    // ---- Exchange rates -----------------------------------------------------

    fun observeRates(): Flow<List<CurrencyRate>> = rates.observeAll()

    suspend fun ratesLastUpdated(): Long = rates.lastUpdated() ?: 0L

    suspend fun addCustomRate(code: String, name: String, rate: Double) =
        rates.upsert(CurrencyRate(code.uppercase(), name, rate, custom = true))

    suspend fun deleteRate(rate: CurrencyRate) = rates.delete(rate)

    /** Pulls USD-base rates and writes them through, keeping custom rows intact. */
    suspend fun refreshRates(): Result<Int> = withContext(Dispatchers.IO) {
        ExchangeRateApi.latestUsdRates().map { fetched ->
            // Hand-registered currencies win over the feed — never overwrite them.
            val customCodes = rates.customCodes().toSet()
            val rows = fetched
                .filterNot { it.key in customCodes }
                .map { (code, value) ->
                    CurrencyRate(
                        code = code,
                        displayName = CurrencyNames.of(code),
                        rate = value,
                        flagEmoji = CurrencyNames.flagOf(code),
                    )
                }
            // Toman is not in the feed — it is Rial divided by ten, and it is
            // what Iranian prices are actually quoted in.
            val toman = fetched[CurrencyNames.RIAL]
                ?.takeIf { CurrencyNames.TOMAN !in customCodes }
                ?.let { rial ->
                    CurrencyRate(
                        code = CurrencyNames.TOMAN,
                        displayName = CurrencyNames.of(CurrencyNames.TOMAN),
                        rate = rial / CurrencyNames.RIAL_PER_TOMAN,
                        flagEmoji = CurrencyNames.flagOf(CurrencyNames.TOMAN),
                    )
                }

            val all = rows + listOfNotNull(toman)
            rates.upsertAll(all)
            all.size
        }
    }

    // ---- Backup / restore ---------------------------------------------------

    /** Full offline backup payload — matches the JSON the web app exports. */
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val receiptArray = JSONArray()
        receipts.allOnce().forEach { r ->
            receiptArray.put(
                JSONObject()
                    .put("id", r.id)
                    .put("placeName", r.placeName)
                    .put("locationAddress", r.locationAddress)
                    .put("customerName", r.customerName)
                    .put("customerPhone", r.customerPhone)
                    .put("customerEmail", r.customerEmail)
                    .put("currencyCode", r.currencyCode)
                    .put("category", r.category)
                    .put("paymentType", r.paymentType)
                    .put("subtotal", r.subtotal)
                    .put("discount", r.discount)
                    .put("taxPercent", r.taxPercent)
                    .put("total", r.total)
                    .put("cashGiven", r.cashGiven)
                    .put("latitude", r.latitude ?: JSONObject.NULL)
                    .put("longitude", r.longitude ?: JSONObject.NULL)
                    .put("issuerName", r.issuerName)
                    .put("issuerEmail", r.issuerEmail)
                    .put("notesPage1", r.notesPage1)
                    .put("notesPage2", r.notesPage2)
                    .put("items", JSONArray(r.itemsJson))
                    .put("annotations", JSONArray(r.annotationsJson))
                    .put("pinned", r.pinned)
                    .put("createdAt", r.createdAt)
                    // Added so a file backup keeps everything a receipt holds, including the digital signature.
                    .put("memberId", r.memberId ?: JSONObject.NULL)
                    .put("extraFees", r.extraFees)
                    .put("taxBreakdownJson", r.taxBreakdownJson)
                    .put("signatureBase64", r.signatureBase64 ?: JSONObject.NULL)
                    .put("splitJson", r.splitJson)
                    .put("updatedAt", r.updatedAt)
            )
        }
        root.put("receipts", receiptArray)

        val productArray = JSONArray()
        products.allOnce().forEach { p ->
            productArray.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("barcode", p.barcode)
                    .put("brand", p.brand)
                    .put("category", p.category)
                    .put("purchasePrice", p.purchasePrice)
                    .put("price", p.price)
                    .put("taxPercent", p.taxPercent)
                    .put("stock", p.stock)
                    .put("unit", p.unit)
                    .put("archived", p.archived)
                    .put("inPriceList", p.inPriceList)
                    .put("syncId", p.syncId)
                    .put("updatedAt", p.updatedAt)
            )
        }
        root.put("products", productArray)

        val memberArray = JSONArray()
        members.allOnce().forEach { m ->
            memberArray.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("phone", m.phone)
                    .put("email", m.email)
                    .put("address", m.address)
                    .put("syncId", m.syncId)
                    .put("archived", m.archived)
                    .put("photoUri", m.photoUri ?: JSONObject.NULL)
                    .put("createdAt", m.createdAt)
                    .put("updatedAt", m.updatedAt)
            )
        }
        root.put("members", memberArray)

        root.toString(2)
    }

    /** Replaces local data with a previously exported payload. */
    suspend fun importJson(json: String, replace: Boolean = true): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = JSONObject(json)
                if (replace) {
                    receipts.clear()
                    products.clear()
                    members.clear()
                }

                var count = 0
                root.optJSONArray("receipts")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        receipts.insert(
                            Receipt(
                                id = if (replace) o.optLong("id", 0L) else 0L,
                                memberId = if (replace && !o.isNull("memberId") && o.has("memberId")) o.optLong("memberId") else null,
                                extraFees = o.optDouble("extraFees", 0.0),
                                taxBreakdownJson = o.optString("taxBreakdownJson").ifBlank { "[]" },
                                signatureBase64 = if (o.isNull("signatureBase64")) null else o.optString("signatureBase64").takeIf { it.isNotBlank() },
                                splitJson = o.optString("splitJson"),
                                updatedAt = o.optLong("updatedAt", 0L),
                                placeName = o.optString("placeName"),
                                locationAddress = o.optString("locationAddress"),
                                customerName = o.optString("customerName"),
                                customerPhone = o.optString("customerPhone"),
                                customerEmail = o.optString("customerEmail"),
                                currencyCode = o.optString("currencyCode", "PKR"),
                                category = o.optString("category", "SHOPPING"),
                                paymentType = o.optString("paymentType", "CASH"),
                                subtotal = o.optDouble("subtotal", 0.0),
                                discount = o.optDouble("discount", 0.0),
                                taxPercent = o.optDouble("taxPercent", 0.0),
                                total = o.optDouble("total", 0.0),
                                cashGiven = o.optDouble("cashGiven", 0.0),
                                latitude = if (o.isNull("latitude")) null
                                else o.optDouble("latitude"),
                                longitude = if (o.isNull("longitude")) null
                                else o.optDouble("longitude"),
                                issuerName = o.optString("issuerName"),
                                issuerEmail = o.optString("issuerEmail"),
                                notesPage1 = o.optString("notesPage1"),
                                notesPage2 = o.optString("notesPage2"),
                                itemsJson = o.optJSONArray("items")?.toString() ?: "[]",
                                annotationsJson =
                                    o.optJSONArray("annotations")?.toString() ?: "[]",
                                pinned = o.optBoolean("pinned", false),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            )
                        )
                        count++
                    }
                }
                root.optJSONArray("products")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        products.upsert(
                            Product(
                                id = if (replace) o.optLong("id", 0L) else 0L,
                                syncId = o.optString("syncId").ifBlank { java.util.UUID.randomUUID().toString() },
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                                name = o.optString("name"),
                                barcode = o.optString("barcode"),
                                brand = o.optString("brand"),
                                category = o.optString("category"),
                                purchasePrice = o.optDouble("purchasePrice", 0.0),
                                price = o.optDouble("price", 0.0),
                                taxPercent = o.optDouble("taxPercent", 0.0),
                                stock = o.optDouble("stock", 0.0),
                                unit = o.optString("unit", "piece"),
                                archived = o.optBoolean("archived", false),
                                inPriceList = o.optBoolean("inPriceList", false),
                            )
                        )
                        count++
                    }
                }
                root.optJSONArray("members")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        members.upsert(
                            Member(
                                id = if (replace) o.optLong("id", 0L) else 0L,
                                syncId = o.optString("syncId").ifBlank { java.util.UUID.randomUUID().toString() },
                                archived = o.optBoolean("archived", false),
                                photoUri = if (o.isNull("photoUri")) null else o.optString("photoUri").takeIf { it.isNotBlank() },
                                createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                                name = o.optString("name"),
                                phone = o.optString("phone"),
                                email = o.optString("email"),
                                address = o.optString("address"),
                            )
                        )
                        count++
                    }
                }
                count
            }
        }

    companion object {
        @Volatile
        private var instance: CashMemerRepository? = null

        fun get(context: Context): CashMemerRepository =
            instance ?: synchronized(this) {
                instance ?: CashMemerRepository(context).also { instance = it }
            }
    }
}
