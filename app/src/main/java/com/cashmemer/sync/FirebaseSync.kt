package com.cashmemer.sync

import android.content.Context
import com.cashmemer.core.data.CashMemerRepository
import com.cashmemer.core.model.Member
import com.cashmemer.core.model.Product
import com.cashmemer.core.model.Receipt
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.first
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** How many records a Firestore batch may carry — the hard limit is 500. */
private const val BATCH_LIMIT = 400

/**
 * Cloud backup and cross-device restore on Firestore.
 *
 * Layout is one document per record under the signed-in user:
 * `users/{uid}/receipts/{id}`, `.../products/{id}`, `.../members/{id}`.
 * Per-record documents rather than one blob keep each write small and stay
 * clear of the 1 MiB document ceiling once a shop builds up history.
 */
object FirebaseSync {

    /** Serialises manual and automatic reconciliation so concurrent syncs cannot race. */
    private val syncMutex = Mutex()

    class NotConfiguredException : Exception(
        "Firebase is not set up — add google-services.json to the app module"
    )

    class NotSignedInException : Exception("Sign in with Google first")

    /** False until a google-services.json is present and Firebase inits. */
    fun isConfigured(context: Context): Boolean =
        FirebaseApp.getApps(context).isNotEmpty()

    fun signedInUid(context: Context): String? =
        if (!isConfigured(context)) null else FirebaseAuth.getInstance().currentUser?.uid

    /**
     * Exchanges the Google ID token from Credential Manager for a Firebase
     * session, so Firestore security rules can key off the user.
     */
    suspend fun authenticate(context: Context, googleIdToken: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!isConfigured(context)) throw NotConfiguredException()

                val credential = GoogleAuthProvider.getCredential(googleIdToken, null)
                val result = FirebaseAuth.getInstance()
                    .signInWithCredential(credential)
                    .await()

                result.user?.uid ?: error("Firebase returned no user")
            }
        }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        // Wait for an in-flight sync to finish before the caller clears Room.
        syncMutex.lock()
        try {
            if (isConfigured(context)) runCatching { FirebaseAuth.getInstance().signOut() }
            Unit
        } finally {
            syncMutex.unlock()
        }
    }

    /** Uploads everything held locally. Returns how many records were written. */
    suspend fun push(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        syncMutex.lock()
        try {
            runCatching {
            val uid = requireUid(context)
            val repository = CashMemerRepository.get(context)
            val db = FirebaseFirestore.getInstance()
            val root = db.collection("users").document(uid)

            val remoteProducts = root.collection("products").get(Source.SERVER).await().toProducts()
            val remoteMembers = root.collection("members").get(Source.SERVER).await().toMembers()
            repository.mergeProducts(remoteProducts)
            repository.mergeMembers(remoteMembers)
            repository.dedupeMembers()
            val membersNow = repository.allMembersOnce()
            val memberIdBySyncId = membersNow.associate { it.syncId to it.id }
            val memberSyncIdByLocalId = membersNow.associate { it.id to it.syncId }
            val remoteReceipts = fetchCloudReceipts(root, memberIdBySyncId)
            repository.mergeReceipts(remoteReceipts)

            val receipts = repository.allReceiptsOnce().filter { local ->
                remoteReceipts.associate { it.id to it.updatedAt }[local.id]?.let { local.updatedAt > it } ?: true
            }
            val productStamps = remoteProducts.associate { it.syncId to it.updatedAt }
            val memberStamps = remoteMembers.associate { it.syncId to it.updatedAt }
            val products = repository.allProductsOnce().filter { local ->
                productStamps[local.syncId]?.let { local.updatedAt > it } ?: true
            }
            val members = repository.allMembersOnce().filter { local ->
                memberStamps[local.syncId]?.let { local.updatedAt > it } ?: true
            }

            writeAll(db, root.collection("receipts"), receipts) {
                it.id.toString() to it.toMap(it.memberId?.let(memberSyncIdByLocalId::get))
            }
            writeAll(db, root.collection("products"), products) { it.syncId to it.toMap() }
            writeAll(db, root.collection("members"), members) { it.syncId to it.toMap() }
            // merge: the user document also holds iOS preferences, the account name and photo; replacing it would erase them
            root.set(mapOf("lastSyncAt" to System.currentTimeMillis()), SetOptions.merge()).await()
            receipts.size + products.size + members.size
            }
        } finally {
            syncMutex.unlock()
        }
    }

    /**
     * Two-way sync: takes receipts that are new or newer in the cloud (for example ones made or edited in
     * the iOS app), then uploads the receipts that are new or newer here, plus products and members.
     * Nothing is deleted on either side. Returns how many records moved in either direction.
     */
    suspend fun sync(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        syncMutex.lock()
        try {
            runCatching {
            val uid = requireUid(context)
            val repository = CashMemerRepository.get(context)
            val db = FirebaseFirestore.getInstance()
            val root = db.collection("users").document(uid)

            val remoteProducts = root.collection("products").get(Source.SERVER).await().toProducts()
            val remoteMembers = root.collection("members").get(Source.SERVER).await().toMembers()
            val productsApplied = repository.mergeProducts(remoteProducts)
            val membersApplied = repository.mergeMembers(remoteMembers)
            repository.dedupeMembers()
            val membersNow = repository.allMembersOnce()
            val memberIdBySyncId = membersNow.associate { it.syncId to it.id }
            val memberSyncIdByLocalId = membersNow.associate { it.id to it.syncId }

            val remote = fetchCloudReceipts(root, memberIdBySyncId)
            val applied = repository.mergeReceipts(remote)

            val remoteStamp = remote.associate { it.id to it.updatedAt }
            val receipts = repository.allReceiptsOnce().filter { local ->
                remoteStamp[local.id]?.let { local.updatedAt > it } ?: true
            }
            val productStamp = remoteProducts.associate { it.syncId to it.updatedAt }
            val products = repository.allProductsOnce().filter { local ->
                productStamp[local.syncId]?.let { local.updatedAt > it } ?: true
            }
            val memberStamp = remoteMembers.associate { it.syncId to it.updatedAt }
            val members = repository.allMembersOnce().filter { local ->
                memberStamp[local.syncId]?.let { local.updatedAt > it } ?: true
            }

            writeAll(db, root.collection("receipts"), receipts) {
                it.id.toString() to it.toMap(it.memberId?.let(memberSyncIdByLocalId::get))
            }
            writeAll(db, root.collection("products"), products) { it.syncId to it.toMap() }
            writeAll(db, root.collection("members"), members) { it.syncId to it.toMap() }
            // merge: the user document also holds iOS preferences, the account name and photo; replacing it would erase them
            root.set(mapOf("lastSyncAt" to System.currentTimeMillis()), SetOptions.merge()).await()
            val signatureMoved = syncSignature(context, root)
            applied + productsApplied + membersApplied + receipts.size + products.size + members.size + signatureMoved
            }
        } finally {
            syncMutex.unlock()
        }
    }

    /**
     * Replaces local data with what is in the cloud. Destructive by design —
     * this is the "new phone, get my shop back" path.
     */
    suspend fun pull(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        syncMutex.lock()
        try {
            runCatching {
            val uid = requireUid(context)
            val repository = CashMemerRepository.get(context)
            val root = FirebaseFirestore.getInstance().collection("users").document(uid)

            val products = root.collection("products").get(Source.SERVER).await().toProducts()
            val members = root.collection("members").get(Source.SERVER).await().toMembers()
            // Read both the legacy/iOS cashMemos collection and current Android receipts.
            val memberIdsBySyncId = repository.allMembersOnce().associate { it.syncId to it.id }
            val receipts = fetchCloudReceipts(root, memberIdsBySyncId)
            // The default digital signature lives in settings, not in a receipt, so restore it too.
            val signatureRestored = runCatching { syncSignature(context, root) }.getOrDefault(0)
            check(products.isNotEmpty() || members.isNotEmpty() || receipts.isNotEmpty() || signatureRestored > 0) {
                "No receipts, products, or members were found in this account's cloud backup"
            }
            // Do not clear local data until every cloud read has succeeded.
            repository.replaceAll(receipts, products, members)
            repository.dedupeMembers()
            receipts.size + products.size + members.size
            }
        } finally {
            syncMutex.unlock()
        }
    }

    /** Fire-and-forget upload of a single receipt, used right after Generate. */
    suspend fun pushReceipt(context: Context, receipt: Receipt): Result<Unit> =
        withContext(Dispatchers.IO) {
            syncMutex.lock()
            try {
                runCatching {
                val uid = signedInUid(context) ?: return@runCatching
                val members = CashMemerRepository.get(context).allMembersOnce()
                val memberSyncId = receipt.memberId?.let { id -> members.firstOrNull { it.id == id }?.syncId }
                FirebaseFirestore.getInstance()
                    .collection("users").document(uid)
                    .collection("receipts").document(receipt.id.toString())
                    // Merge, so fields another app added to this document (the iOS app's) survive.
                    .set(receipt.toMap(memberSyncId), SetOptions.merge())
                    .await()
                Unit
                }
            } finally {
                syncMutex.unlock()
            }
        }

    /**
     * Keeps the default digital signature (and its lock) the same on every device and through sign-out and sign-in.
     * It lives on the user document itself (`users/{uid}`), under the same `defaultSignatureBase64` key and with the
     * same `settingsUpdatedAt` timestamp the iOS app uses, so a signature drawn on either platform shows up on the
     * other. The newer copy wins; if only one side has it, it is copied across. Returns 1 when something was copied.
     */
    private suspend fun syncSignature(context: Context, root: com.google.firebase.firestore.DocumentReference): Int {
        val store = com.cashmemer.core.data.SettingsStore(context)
        val local = store.settings.first()
        val snap = root.get(Source.SERVER).await()
        var remoteSig = snap.optString("defaultSignatureBase64")?.takeIf { it.isNotBlank() }
        var remoteAt = snap.optLong("settingsUpdatedAt") ?: 0L
        var remoteLocked = snap.optBool("signatureLocked")
        if (remoteSig == null) {
            // An older Android build kept it in a sub-document; read that once so nothing is lost.
            val old = runCatching { root.collection("profile").document("settings").get(Source.SERVER).await() }.getOrNull()
            remoteSig = old?.optString("defaultSignatureBase64")?.takeIf { it.isNotBlank() }
            if (remoteSig != null && old != null) { remoteAt = old.optLong("signatureUpdatedAt") ?: 0L; remoteLocked = old.optBool("signatureLocked") }
        }
        val localSig = local.defaultSignatureBase64
        return when {
            remoteSig != null && (localSig == null || (remoteSig != localSig && remoteAt > local.signatureUpdatedAt)) -> {
                store.applyRemoteSignature(remoteSig, remoteLocked ?: local.signatureLocked, remoteAt)
                1
            }
            localSig != null && (remoteSig == null || (remoteSig != localSig && local.signatureUpdatedAt > remoteAt)) -> {
                val stamp = local.signatureUpdatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                root.set(
                    mapOf("defaultSignatureBase64" to localSig, "signatureLocked" to local.signatureLocked, "settingsUpdatedAt" to stamp),
                    SetOptions.merge(),
                ).await()
                1
            }
            else -> 0
        }
    }

    /** Read legacy cashMemos and current receipts; prefer the newest copy per numeric receipt id. */
    private suspend fun fetchCloudReceipts(
        root: com.google.firebase.firestore.DocumentReference,
        memberIdsBySyncId: Map<String, Long>,
    ): List<Receipt> {
        val current = root.collection("receipts").get(Source.SERVER).await().toReceipts(memberIdsBySyncId)
        // The iOS app writes every memo twice: to `receipts` (read here) and, named by its UUID, to `cashMemos`.
        // Those UUID-named copies are skipped inside toLegacyReceipts, so one memo never shows up twice.
        val legacy = root.collection("cashMemos").get(Source.SERVER).await().toLegacyReceipts(memberIdsBySyncId)
        return (legacy + current).groupBy { it.id }.values
            .mapNotNull { copies -> copies.maxByOrNull { it.updatedAt } }
            .sortedByDescending { it.createdAt }
    }
    private fun requireUid(context: Context): String {
        if (!isConfigured(context)) throw NotConfiguredException()
        return FirebaseAuth.getInstance().currentUser?.uid ?: throw NotSignedInException()
    }

    private suspend fun <T> writeAll(
        db: FirebaseFirestore,
        collection: com.google.firebase.firestore.CollectionReference,
        items: List<T>,
        entry: (T) -> Pair<String, Map<String, Any?>>,
    ) {
        items.chunked(BATCH_LIMIT).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { item ->
                val (id, data) = entry(item)
                batch.set(collection.document(id), data, SetOptions.merge())
            }
            batch.commit().await()
        }
    }

    // ---- Mapping ------------------------------------------------------------
    // Written by hand rather than via Firestore's reflection-based toObject so
    // R8 cannot strip the field names in a release build.

    private fun Receipt.toMap(memberSyncId: String? = null): Map<String, Any?> = mapOf(
        "id" to id,
        "placeName" to placeName,
        "locationAddress" to locationAddress,
        "memberId" to memberId,
        "memberID" to memberSyncId,
        "customerName" to customerName,
        "customerPhone" to customerPhone,
        "customerEmail" to customerEmail,
        "currencyCode" to currencyCode,
        "category" to category,
        "paymentType" to paymentType,
        "subtotal" to subtotal,
        "discount" to discount,
        "taxPercent" to taxPercent,
        "total" to total,
        "cashGiven" to cashGiven,
        "extraFees" to extraFees,
        "taxBreakdownJson" to taxBreakdownJson,
        "latitude" to latitude,
        "longitude" to longitude,
        "notesPage1" to notesPage1,
        "notesPage2" to notesPage2,
        "issuerName" to issuerName,
        "issuerEmail" to issuerEmail,
        "signatureBase64" to signatureBase64,
        "itemsJson" to itemsJson,
        "annotationsJson" to annotationsJson,
        "sourceImageUri" to sourceImageUri,
        "pinned" to pinned,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "splitJson" to splitJson,
    )

    private fun Product.toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "productUuid" to syncId,
        "syncId" to syncId,
        "sellingPrice" to price,
        "isArchived" to archived,
        "lastUpdated" to updatedAt,
        "name" to name,
        "barcode" to barcode,
        "brand" to brand,
        "category" to category,
        "purchasePrice" to purchasePrice,
        "price" to price,
        "taxPercent" to taxPercent,
        "stock" to stock,
        "unit" to unit,
        "archived" to archived,
        "inPriceList" to inPriceList,
        "updatedAt" to updatedAt,
    )

    private fun Member.toMap(): Map<String, Any?> = mapOf(
        "id" to id,
        "memberUuid" to syncId,
        "syncId" to syncId,
        "name" to name,
        "phone" to phone,
        "email" to email,
        "address" to address,
        "photoUri" to photoUri,
        "createdAt" to createdAt,
        "updatedAt" to updatedAt,
        "archived" to archived,
    )

    private fun QuerySnapshot.toReceipts(memberIdsBySyncId: Map<String, Long> = emptyMap()): List<Receipt> = documents.map { doc ->
        Receipt(
            id = doc.long("id"),
            placeName = doc.str("placeName"),
            locationAddress = doc.str("locationAddress"),
            memberId = doc.optLong("memberId") ?: doc.optString("memberID")?.let { memberIdsBySyncId[it] } ?: doc.optString("memberUuid")?.let { memberIdsBySyncId[it] },
            customerName = doc.str("customerName"),
            customerPhone = doc.str("customerPhone"),
            customerEmail = doc.str("customerEmail"),
            currencyCode = doc.str("currencyCode").ifBlank { "PKR" },
            category = doc.str("category").ifBlank { "SHOPPING" },
            paymentType = doc.str("paymentType").ifBlank { "CASH" },
            subtotal = doc.dbl("subtotal"),
            discount = doc.dbl("discount"),
            taxPercent = doc.dbl("taxPercent"),
            total = doc.dbl("total"),
            cashGiven = doc.dbl("cashGiven"),
            extraFees = doc.dbl("extraFees"),
            taxBreakdownJson = doc.str("taxBreakdownJson").ifBlank { "[]" },
            latitude = doc.optDouble("latitude"),
            longitude = doc.optDouble("longitude"),
            issuerName = doc.str("issuerName"),
            issuerEmail = doc.str("issuerEmail"),
            notesPage1 = doc.str("notesPage1"),
            notesPage2 = doc.str("notesPage2"),
            signatureBase64 = doc.optString("signatureBase64"),
            itemsJson = doc.str("itemsJson").ifBlank { "[]" },
            annotationsJson = doc.str("annotationsJson").ifBlank { "[]" },
            sourceImageUri = doc.optString("sourceImageUri"),
            pinned = doc.optBool("pinned") ?: false,
            createdAt = doc.long("createdAt"),
            // Documents written before updatedAt existed count as last changed when they were created.
            updatedAt = doc.long("updatedAt").takeIf { it > 0L } ?: doc.long("createdAt"),
            splitJson = doc.str("splitJson"),
        )
    }.filter { it.id > 0L }

    /** Maps the original cashMemos schema: display-case fields and an items array. */
    private fun QuerySnapshot.toLegacyReceipts(memberIdsBySyncId: Map<String, Long> = emptyMap()): List<Receipt> = documents.mapNotNull { doc ->
        // A UUID-named document is an iOS mirror of a memo that is already in `receipts`; its numeric id is the iOS
        // receipt number, which could collide with a different Android receipt.
        if (doc.id.length == 36 && doc.id.count { it == '-' } == 4) return@mapNotNull null
        // A document whose id is not a positive whole number (the iOS app's UUID-named memos) is skipped here:
        // the iOS app also writes every memo to `receipts` with a numeric id, and that copy is the one read.
        val id = (doc.optLong("id") ?: doc.id.toLongOrNull())?.takeIf { it > 0L } ?: return@mapNotNull null
        val createdAt = doc.optLong("timestamp")?.takeIf { it > 0L }
            ?: doc.optTimestamp("createdAt")?.toDate()?.time ?: return@mapNotNull null
        val updatedAt = doc.optLong("lastModified")?.takeIf { it > 0L }
            ?: doc.optLong("lastSynced")?.takeIf { it > 0L } ?: createdAt
        val rows = (doc.get("items") as? List<*>)?.mapNotNull { value ->
            val item = value as? Map<*, *> ?: return@mapNotNull null
            val name = item["name"] as? String ?: item["productName"] as? String ?: return@mapNotNull null
            val quantity = (item["quantity"] as? Number)?.toDouble() ?: (item["qty"] as? Number)?.toDouble() ?: 1.0
            val lineTotal = (item["totalPrice"] as? Number)?.toDouble()
                ?: ((item["unitPrice"] as? Number)?.toDouble() ?: 0.0) * quantity
            mapOf("productName" to name, "qty" to quantity, "unitPrice" to if (quantity == 0.0) 0.0 else lineTotal / quantity)
        } ?: emptyList()
        val rawCategory = doc.str("category").trim().uppercase()
        val category = when (rawCategory) {
            "BILLS" -> "UTILITIES"
            "GROCERY" -> "GROCERIES"
            "HEALTH" -> "MEDICAL"
            "TRANSPORT" -> "TRAVEL"
            else -> rawCategory.ifBlank { "SHOPPING" }
        }
        Receipt(
            id = id,
            placeName = doc.str("place").ifBlank { doc.str("title") },
            locationAddress = doc.str("locationAddress"),
            memberId = doc.optLong("memberId") ?: doc.optString("memberID")?.let { memberIdsBySyncId[it] }
                ?: doc.optString("memberUuid")?.let { memberIdsBySyncId[it] },
            customerName = doc.str("customerName"), customerPhone = doc.str("customerPhone"),
            customerEmail = doc.str("customerEmail"), currencyCode = doc.str("currency").ifBlank { "PKR" },
            category = category,
            paymentType = doc.str("paymentType").ifBlank { "CASH" }.uppercase().replace(" ", "_"),
            subtotal = doc.dbl("subtotal"), discount = doc.dbl("discountValue"),
            taxPercent = doc.dbl("taxPercentage"), total = doc.optDouble("grandTotal") ?: doc.dbl("total"),
            cashGiven = doc.dbl("cashGiven"), extraFees = doc.dbl("extraFees"),
            taxBreakdownJson = doc.str("taxBreakdownJson").ifBlank { "[]"},
            latitude = doc.optDouble("latitude"), longitude = doc.optDouble("longitude"),
            issuerName = doc.str("accountName"), issuerEmail = doc.str("accountEmail"),
            notesPage1 = doc.str("note"), notesPage2 = doc.str("notePage2"),
            signatureBase64 = doc.optString("signatureBase64"),
            itemsJson = org.json.JSONArray(rows).toString(),
            annotationsJson = doc.str("annotationsJson").ifBlank { "[]"},
            sourceImageUri = null, pinned = doc.optBool("pinned") ?: false,
            createdAt = createdAt, updatedAt = updatedAt, splitJson = doc.str("splitJson"),
        )
    }
    private fun QuerySnapshot.toProducts(): List<Product> = documents.mapNotNull { doc ->
        val id = doc.optLong("id") ?: doc.id.toLongOrNull() ?: 0L
        val syncId = doc.optString("productUuid") ?: doc.optString("syncId")
            ?: doc.id.takeIf { it.length == 36 }
            ?: id.takeIf { it > 0L }?.let { java.util.UUID.nameUUIDFromBytes("CashMemerAS-product-$it".toByteArray()).toString() }
            ?: return@mapNotNull null
        Product(
            id = id,
            syncId = syncId,
            name = doc.str("name"),
            barcode = doc.str("barcode"),
            brand = doc.str("brand").ifBlank { doc.str("notes") },
            category = doc.str("category"),
            purchasePrice = doc.optDouble("purchasePrice") ?: doc.dbl("costPrice"),
            price = doc.optDouble("price") ?: doc.dbl("sellingPrice"),
            taxPercent = doc.dbl("taxPercent"),
            stock = doc.dbl("stock"),
            unit = doc.str("unit").ifBlank { "piece" },
            archived = doc.optBool("archived") ?: doc.optBool("isArchived") ?: false,
            inPriceList = doc.optBool("inPriceList") ?: false,
            updatedAt = doc.long("updatedAt").takeIf { it > 0L } ?: doc.long("lastUpdated"),
        )
    }

    private fun QuerySnapshot.toMembers(): List<Member> = documents.mapNotNull { doc ->
        val id = doc.optLong("id") ?: doc.id.toLongOrNull() ?: 0L
        val syncId = doc.optString("memberUuid") ?: doc.optString("syncId")
            ?: doc.optString("id")?.takeIf { it.length == 36 }
            ?: doc.id.takeIf { it.length == 36 }
            ?: id.takeIf { it > 0L }?.let { java.util.UUID.nameUUIDFromBytes("CashMemerAS-member-$it".toByteArray()).toString() }
            ?: return@mapNotNull null
        Member(
            id = id,
            syncId = syncId,
            name = doc.str("name"),
            phone = doc.str("phone"),
            email = doc.str("email"),
            address = doc.str("address").ifBlank { doc.str("notes") },
            photoUri = doc.optString("photoUri"),
            archived = doc.optBool("archived") ?: false,
            createdAt = doc.optTimestamp("createdAt")?.toDate()?.time ?: doc.long("createdAt"),
            updatedAt = doc.optTimestamp("updatedAt")?.toDate()?.time ?: doc.long("updatedAt").takeIf { it > 0L } ?: doc.long("createdAt"),
        )
    }

    // ---- Safe field readers ----------------------------------------------------------------------
    // Firestore's own getString/getLong/getDouble THROW when a field holds a different type. The iOS app stores
    // "id" as a UUID string and dates as Timestamps, where Android used numbers, so one such field used to make
    // the whole sync fail before anything moved. These readers return null for a field of the wrong type instead.

    private fun com.google.firebase.firestore.DocumentSnapshot.optString(field: String): String? = get(field) as? String
    private fun com.google.firebase.firestore.DocumentSnapshot.optBool(field: String): Boolean? = get(field) as? Boolean
    private fun com.google.firebase.firestore.DocumentSnapshot.optDouble(field: String): Double? = (get(field) as? Number)?.toDouble()
    private fun com.google.firebase.firestore.DocumentSnapshot.optTimestamp(field: String): com.google.firebase.Timestamp? = get(field) as? com.google.firebase.Timestamp

    /** A whole number, or a date (Timestamp) as milliseconds. null when the field is missing or holds text. */
    private fun com.google.firebase.firestore.DocumentSnapshot.optLong(field: String): Long? = when (val v = get(field)) {
        is Number -> v.toLong()
        is com.google.firebase.Timestamp -> v.toDate().time
        else -> null
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.str(field: String): String = optString(field).orEmpty()
    private fun com.google.firebase.firestore.DocumentSnapshot.dbl(field: String): Double = optDouble(field) ?: 0.0
    private fun com.google.firebase.firestore.DocumentSnapshot.long(field: String): Long = optLong(field) ?: 0L

    /**
     * Minimal Task-to-coroutine bridge so this file does not pull in
     * kotlinx-coroutines-play-services for one function.
     */
    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(it) }
        addOnFailureListener { continuation.resumeWithException(it) }
        addOnCanceledListener { continuation.cancel() }
    }
}
