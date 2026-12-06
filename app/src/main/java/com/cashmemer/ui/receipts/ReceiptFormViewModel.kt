package com.cashmemer.ui.receipts

import com.cashmemer.core.data.SplitCodec
import com.cashmemer.core.split.SplitPlan
import com.cashmemer.core.split.afterItemRemoved
import com.cashmemer.util.FriendlyError
import com.cashmemer.core.network.ParsedReceipt
import com.cashmemer.core.data.TaxBreakdownCodec
import com.cashmemer.core.model.TaxLine
import com.cashmemer.core.data.AppleLogo
import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.cashmemer.print.ReceiptDownloader
import androidx.lifecycle.viewModelScope
import androidx.annotation.StringRes
import com.cashmemer.R
import com.cashmemer.core.data.CashMemerRepository
import com.cashmemer.core.data.ReceiptItemCodec
import com.cashmemer.core.data.SettingsStore
import com.cashmemer.core.model.Member
import com.cashmemer.core.model.PaymentType
import com.cashmemer.core.model.Product
import com.cashmemer.core.model.Receipt
import com.cashmemer.core.model.ReceiptCategory
import com.cashmemer.core.model.ReceiptItem
import com.cashmemer.core.util.Format
import com.cashmemer.core.network.GeminiOcrClient
import com.cashmemer.devices.TerminalManager
import com.cashmemer.location.LocationResolver
import com.cashmemer.sync.FirebaseSync
import com.cashmemer.wear.PhoneWearSyncManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Printed on page 1 of every receipt unless the shopkeeper edits it. */
const val DEFAULT_NOTE_1 = "Thank You for shopping !!!"

/** Everything the new-receipt form holds while it is being filled in. */
data class ReceiptFormState(
    /** Non-zero when editing an existing receipt rather than creating one. */
    val editingId: Long = 0,
    val placeName: String = "",
    val locationAddress: String = "",
    val selectedMember: Member? = null,
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val currencyCode: String = "PKR",
    val category: ReceiptCategory = ReceiptCategory.SHOPPING,
    val paymentType: PaymentType = PaymentType.CASH,
    val items: List<ReceiptItem> = emptyList(),
    /** The number typed in the Discount field — an amount, or a percent. */
    val discount: Double = 0.0,
    /** When true, [discount] is read as a percentage of the subtotal. */
    val discountIsPercent: Boolean = false,
    val taxPercent: Double = 0.0,
    /** Each tax from a scan, kept so the memo can list them. Cleared when tax is typed by hand. */
    val taxLines: List<TaxLine> = emptyList(),
    /** Other charges (delivery, packing) read from a scan. Added to the total. */
    val extraFees: Double = 0.0,
    /** How the bill is split between people; null when it is not split. */
    val split: SplitPlan? = null,
    /** Settings: list each tax on its own line instead of one combined tax. */
    val showTaxBreakdown: Boolean = false,
    val cashGiven: Double = 0.0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** Pre-filled with the standard thank-you; editable per receipt. */
    val notesPage1: String = DEFAULT_NOTE_1,
    /** Stays empty on purpose — page 2 is the shopkeeper's own note. */
    val notesPage2: String = "",
    /** The Settings default for Page 2, so an untouched pre-filled note doesn't count as content. */
    val notesPage2Default: String = "",
    val signatureBase64: String? = null,
    val sourceImageUri: String? = null,
    val saveSignatureAsDefault: Boolean = true,
    val scanning: Boolean = false,
    val locatingAddress: Boolean = false,
    /** Set when a scanned code matched nothing, so the UI can offer to add it. */
    val unknownBarcode: String? = null,
    val message: String? = null,
    val draftSavedAt: Long? = null,
) {
    val subtotal: Double get() = items.sumOf { it.lineTotal }

    /** The discount in money, whether it was entered as an amount or a percent. */
    val discountAmount: Double
        get() = if (discountIsPercent) subtotal * (discount / 100.0) else discount

    val taxAmount: Double
        get() = (subtotal - discountAmount).coerceAtLeast(0.0) * taxPercent / 100.0
    val total: Double get() = (subtotal - discountAmount).coerceAtLeast(0.0) + taxAmount + extraFees
    val changeAmount: Double get() = (cashGiven - total).coerceAtLeast(0.0)
    val canGenerate: Boolean get() = placeName.isNotBlank() && items.isNotEmpty()

    /**
     * Whether anything has been entered that would hurt to lose.
     *
     * The draft used to be thrown away unless a store name or an item existed,
     * which meant fetching a GPS address or taking a signature and then
     * switching apps silently wiped both — they were, by that test, "nothing".
     */
    val hasContent: Boolean
        get() = placeName.isNotBlank() ||
            items.isNotEmpty() ||
            locationAddress.isNotBlank() ||
            customerName.isNotBlank() ||
            customerPhone.isNotBlank() ||
            customerEmail.isNotBlank() ||
            selectedMember != null ||
            signatureBase64 != null ||
            discount > 0 ||
            taxPercent > 0 ||
            cashGiven > 0 ||
            (notesPage2.isNotBlank() && notesPage2 != notesPage2Default) ||
            notesPage1 != DEFAULT_NOTE_1
}

class ReceiptFormViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CashMemerRepository.get(application)
    private val settingsStore = SettingsStore(application)

    /**
     * ViewModels have no composable scope, so `stringResource` is unavailable —
     * every message the user reads goes through here instead, which is what
     * makes toasts follow the app language rather than staying English.
     */
    private fun str(@StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    private val _state = MutableStateFlow(ReceiptFormState())
    val state: StateFlow<ReceiptFormState> = _state.asStateFlow()

    /** Latest Settings value for the Page 1 note, used to pre-fill fresh forms. */
    private var defaultNotePage1: String = DEFAULT_NOTE_1
    private var defaultNotePage2: String = ""
    private var includeScanFees: Boolean = true
    private var defaultSignature: String? = null

    val members: StateFlow<List<Member>> = repository.observeMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val products: StateFlow<List<Product>> = repository.observeProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Emitted after Generate so the UI can auto-print / auto-send. */
    private val _generated = MutableSharedFlow<Receipt>(extraBufferCapacity = 4)
    val generated: SharedFlow<Receipt> = _generated.asSharedFlow()

    /** Transient confirmations. Shown as toasts so they cannot scroll away. */
    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    init {
        // Bring back whatever was being typed when the app last went away.
        viewModelScope.launch {
            DraftStore.load(application)?.let { draft ->
                _state.value = draft.copy(draftSavedAt = System.currentTimeMillis())
            }
            startDraftAutoSave()
        }

        // A hardware scanner on the counter feeds straight into the open sale.
        viewModelScope.launch {
            TerminalManager.scans.collect { barcode -> addByBarcode(barcode) }
        }

        // History asking us to open a receipt for editing.
        viewModelScope.launch {
            ReceiptEditBus.requestedId.collect { id ->
                if (id != null) {
                    loadForEdit(id)
                    ReceiptEditBus.consume()
                }
            }
        }

        // Restore the saved default signature and currency, as the original app did.
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                defaultNotePage1 = settings.defaultNotePage1
                defaultNotePage2 = settings.defaultNotePage2
                includeScanFees = settings.includeScanFees
                defaultSignature = settings.defaultSignatureBase64
                _state.update { current ->
                    val fresh = current.items.isEmpty() && current.placeName.isBlank()
                    current.copy(
                        currencyCode = if (fresh) settings.defaultCurrency else current.currencyCode,
                        // Fill the configured Page 1 note only while the form is
                        // fresh and still carries the built-in default — never
                        // overwrite a note the shopkeeper has already changed.
                        // Locked: always the Settings default, even over a note restored
                        // from an old draft, so the printed Page 1 note can't drift.
                        notesPage1 = when {
                            settings.notePage1Locked -> settings.defaultNotePage1
                            fresh && current.notesPage1 == DEFAULT_NOTE_1 -> settings.defaultNotePage1
                            else -> current.notesPage1
                        },
                        signatureBase64 = current.signatureBase64
                            ?: settings.defaultSignatureBase64,
                        notesPage2Default = settings.defaultNotePage2,
                        showTaxBreakdown = settings.showTaxBreakdown,
                        // Same rule as Page 1: locked always means the Settings default.
                        notesPage2 = when {
                            settings.notePage2Locked -> settings.defaultNotePage2
                            fresh && current.notesPage2.isBlank() -> settings.defaultNotePage2
                            else -> current.notesPage2
                        },
                        saveSignatureAsDefault = settings.saveSignature,
                    )
                }
            }
        }
    }

    /**
     * Writes the draft a beat after typing stops. Debounced because saving on
     * every keystroke would hammer DataStore while someone types a note.
     */
    @OptIn(FlowPreview::class)
    private fun startDraftAutoSave() {
        viewModelScope.launch {
            _state
                .debounce(DRAFT_DEBOUNCE_MILLIS)
                .distinctUntilChangedBy { it.draftFingerprint() }
                .collect { current ->
                    if (!current.hasContent) {
                        DraftStore.clear(getApplication<Application>())
                        return@collect
                    }
                    DraftStore.save(getApplication<Application>(), current)
                    _state.update { it.copy(draftSavedAt = System.currentTimeMillis()) }
                }
        }
    }

    /** Everything worth persisting — excludes transient UI flags. */
    private fun ReceiptFormState.draftFingerprint(): String = listOf(
        editingId, placeName, locationAddress, customerName, customerPhone,
        customerEmail, currencyCode, category, paymentType, items, discount,
        discountIsPercent, taxPercent, cashGiven, notesPage1, notesPage2,
        latitude, longitude,
        // Without this a signature drawn on an otherwise unchanged form never
        // triggers a write, so it is lost the moment the process is trimmed.
        signatureBase64?.length ?: 0,
    ).joinToString("|")

    fun setPlaceName(value: String) = _state.update { it.copy(placeName = AppleLogo.normalize(value)) }
    fun setLocationAddress(value: String) = _state.update { it.copy(locationAddress = AppleLogo.normalize(value)) }
    fun setCustomerName(value: String) = _state.update { it.copy(customerName = AppleLogo.normalize(value)) }
    fun setCustomerPhone(value: String) = _state.update { it.copy(customerPhone = value) }
    fun setCustomerEmail(value: String) = _state.update { it.copy(customerEmail = value) }
    fun setCurrency(code: String) = _state.update { it.copy(currencyCode = code) }
    fun setCategory(category: ReceiptCategory) = _state.update { it.copy(category = category) }
    fun setPaymentType(type: PaymentType) = _state.update { it.copy(paymentType = type) }
    fun setDiscount(value: Double) = _state.update { it.copy(discount = value) }
    fun setDiscountIsPercent(percent: Boolean) =
        _state.update { it.copy(discountIsPercent = percent) }
    fun setCashGiven(value: Double) = _state.update { it.copy(cashGiven = value) }
    fun setExtraFees(value: Double) = _state.update { it.copy(extraFees = value) }

    fun setSplitEnabled(on: Boolean) = _state.update {
        it.copy(split = if (on) (it.split ?: SplitPlan()) else null)
    }

    /** Changes the split plan. The rules for each edit live in the tested helpers in core.split. */
    fun updateSplit(change: (SplitPlan) -> SplitPlan) = _state.update { it.copy(split = it.split?.let(change)) }

    /** Applies a point chosen on the map, address and coordinates together. */
    fun setPickedLocation(address: String, latitude: Double, longitude: Double) =
        _state.update {
            it.copy(
                locationAddress = address,
                latitude = latitude,
                longitude = longitude,
                // No street address for that spot: say so instead of showing raw coordinates.
                message = if (address.isBlank()) str(R.string.msg_address_not_found) else it.message,
            )
        }
    fun setTaxPercent(value: Double) = _state.update { it.copy(taxPercent = value, taxLines = emptyList()) }
    fun setNotesPage1(value: String) = _state.update { it.copy(notesPage1 = AppleLogo.normalize(value)) }
    fun setNotesPage2(value: String) = _state.update { it.copy(notesPage2 = AppleLogo.normalize(value)) }
    fun setSaveSignatureAsDefault(value: Boolean) {
        _state.update { it.copy(saveSignatureAsDefault = value) }
        // Same saved value as the Settings toggle, so the two stay in sync.
        viewModelScope.launch { settingsStore.setSaveSignature(value) }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    /** Surfaces what auto-print / auto-send actually did. */
    fun reportDelivery(description: String) =
        _state.update {
            it.copy(message = str(R.string.msg_receipt_saved_delivery, description))
        }

    /** Fills the location field from the device's current position. */
    fun useCurrentLocation(asCoordinates: Boolean = false) {
        _state.update { it.copy(locatingAddress = true) }
        viewModelScope.launch {
            (if (asCoordinates) {
                LocationResolver.currentLatLng(getApplication<Application>())
                    .map { (lat, lng) -> "%.6f, %.6f".format(lat, lng) }
            } else {
                LocationResolver.currentAddress(getApplication<Application>())
            })
                .onSuccess { address ->
                    _state.update {
                        it.copy(locationAddress = address, locatingAddress = false)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            locatingAddress = false,
                            message = str(
                                if (error is LocationResolver.AddressUnavailableException) {
                                    R.string.msg_address_not_found
                                } else {
                                    R.string.msg_location_failed
                                },
                            ),
                        )
                    }
                }
        }
    }

    /** Picking a member fills the three customer fields in one go. */
    fun selectMember(member: Member?) = _state.update {
        if (member == null) {
            it.copy(selectedMember = null)
        } else {
            it.copy(
                selectedMember = member,
                customerName = member.name,
                customerPhone = member.phone,
                customerEmail = member.email,
            )
        }
    }

    /**
     * Adds a line, merging into an existing one for the same product at the
     * same price.
     *
     * Scanning a pack of crisps three times is one line reading ×3, not three
     * lines reading ×1 — that is what a till does, and it is what makes
     * continuous scanning usable. A different price for the same name stays a
     * separate line, since that is a genuinely different sale.
     */
    fun addItem(incoming: ReceiptItem) {
        val item = incoming.copy(productName = AppleLogo.normalize(incoming.productName))
        if (item.productName.isBlank()) return

        _state.update { current ->
            val index = current.items.indexOfFirst {
                it.productName.equals(item.productName.trim(), ignoreCase = true) &&
                    it.unitPrice == item.unitPrice
            }

            if (index < 0) {
                current.copy(items = current.items + item.copy(productName = item.productName.trim()))
            } else {
                current.copy(
                    items = current.items.mapIndexed { i, existing ->
                        if (i == index) existing.copy(qty = existing.qty + item.qty)
                        else existing
                    }
                )
            }
        }
    }

    /** Sets an exact quantity on a line, for the stepper on the item row. */
    fun setItemQty(index: Int, qty: Double) = _state.update { current ->
        if (qty <= 0) {
            current.copy(items = current.items.filterIndexed { i, _ -> i != index }, split = current.split?.afterItemRemoved(index))
        } else {
            current.copy(
                items = current.items.mapIndexed { i, item ->
                    if (i == index) item.copy(qty = qty) else item
                }
            )
        }
    }

    fun removeItem(index: Int) = _state.update {
        it.copy(items = it.items.filterIndexed { i, _ -> i != index }, split = it.split?.afterItemRemoved(index))
    }

    fun setSignature(base64: String?) = _state.update { it.copy(signatureBase64 = base64) }

    /**
     * Barcode scan: look the code up in inventory and add it as a line.
     *
     * A miss used to leave a note at the bottom of a long form that nobody
     * ever scrolled to, so scanning an unknown code looked like nothing had
     * happened. Hits now toast, and misses raise a prompt to add the product
     * on the spot — which is the whole point of scanning at a counter.
     */
    fun addByBarcode(barcode: String) {
        viewModelScope.launch {
            val product = repository.productByBarcode(barcode)

            if (product == null) {
                _state.update { it.copy(unknownBarcode = barcode) }
                _toasts.emit(str(R.string.msg_barcode_unknown, barcode))
                return@launch
            }

            addItem(
                ReceiptItem(
                    productName = product.name,
                    qty = 1.0,
                    unitPrice = product.price,
                )
            )

            // Report the running total, not "×1" — with continuous scanning the
            // useful feedback is "that's the third one", not "one was added".
            val running = _state.value.items
                .firstOrNull { it.productName.equals(product.name.trim(), ignoreCase = true) }
                ?.qty ?: 1.0
            _toasts.emit(str(R.string.msg_added_item, product.name, Format.amount(running)))
        }
    }

    /**
     * Adds a whole scanning session at once.
     *
     * Repeats in [barcodes] are quantity, and [addItem] folds them into one
     * line each. Unknown codes do not stop the rest going on the receipt — the
     * first one raises the "add this product" prompt and the rest are counted
     * in a single message, rather than throwing a dialog per miss.
     */
    fun addByBarcodes(barcodes: List<String>) {
        if (barcodes.isEmpty()) return

        viewModelScope.launch {
            var added = 0
            val unknown = mutableListOf<String>()

            barcodes.forEach { barcode ->
                val product = repository.productByBarcode(barcode)
                if (product == null) {
                    unknown += barcode
                } else {
                    addItem(
                        ReceiptItem(
                            productName = product.name,
                            qty = 1.0,
                            unitPrice = product.price,
                        )
                    )
                    added++
                }
            }

            if (added > 0) _toasts.emit(str(R.string.msg_added_scanned, added))

            unknown.firstOrNull()?.let { first ->
                _state.update { it.copy(unknownBarcode = first) }
                if (unknown.size > 1) {
                    _toasts.emit(str(R.string.msg_some_unknown, unknown.size))
                }
            }
        }
    }

    fun dismissUnknownBarcode() = _state.update { it.copy(unknownBarcode = null) }

    /**
     * Saves a scanned-but-unknown code as a real product, then puts it on the
     * receipt — so the next scan of the same item just works.
     */
    fun createProductForBarcode(barcode: String, name: String, price: Double) {
        viewModelScope.launch {
            repository.saveProduct(
                Product(name = name.trim(), barcode = barcode, price = price)
            )
            addItem(ReceiptItem(productName = name.trim(), qty = 1.0, unitPrice = price))
            _state.update { it.copy(unknownBarcode = null) }
            _toasts.emit(str(R.string.msg_saved_and_added, name.trim()))
        }
    }

    /**
     * Reads an image the user captured or picked, downscales it, and runs it
     * through the OCR parser.
     */
    fun scanReceiptFrom(uri: Uri) {
        viewModelScope.launch {
            val bitmap = decodeScaled(uri)
            if (bitmap == null) {
                _state.update { it.copy(message = str(R.string.msg_image_unreadable)) }
                return@launch
            }
            _state.update { it.copy(sourceImageUri = uri.toString()) }
            scanReceipt(bitmap)
        }
    }

    /** Bulk scan: parse each picked image in turn, merging every result. */
    fun scanReceipts(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { uri ->
                decodeScaled(uri)?.let { bitmap -> scanReceipt(bitmap).join() }
            }
        }
    }

    /**
     * Gemini charges by pixels and phone photos are far larger than the parser
     * needs, so cap the long edge before uploading.
     */
    private suspend fun decodeScaled(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = getApplication<Application>().contentResolver
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longEdge = maxOf(info.size.width, info.size.height)
                if (longEdge > MAX_SCAN_EDGE) {
                    val scale = MAX_SCAN_EDGE.toFloat() / longEdge
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt(),
                        (info.size.height * scale).toInt(),
                    )
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        }.getOrNull()
    }

    /** Send a photographed receipt through Gemini and merge the parsed fields in. */
    fun scanReceipt(bitmap: Bitmap) =
        viewModelScope.launch {
            _state.update { it.copy(scanning = true, message = null) }
            GeminiOcrClient.parse(bitmap)
                .onSuccess { parsed ->
                    _state.update { current ->
                        current.copy(
                            scanning = false,
                            placeName = parsed.placeName.ifBlank { current.placeName },
                            locationAddress = parsed.locationAddress
                                .ifBlank { current.locationAddress },
                            currencyCode = parsed.currencyCode
                                .ifBlank { current.currencyCode },
                            category = if (parsed.category.isBlank()) current.category
                            else ReceiptCategory.from(parsed.category),
                            paymentType = PaymentType.fromScanned(parsed.paymentType)
                                ?: current.paymentType,
                            discount = parsed.discount.takeIf { it > 0 } ?: current.discount,
                            taxLines = parsed.taxes,
                            extraFees = if (includeScanFees) parsed.extraFees else 0.0,
                            taxPercent = if (parsed.taxes.isNotEmpty()) parsed.taxes.sumOf { it.percent }
                            else parsed.taxPercent.takeIf { it > 0 } ?: current.taxPercent,
                            items = current.items + parsed.items,
                            message = str(R.string.msg_scanned_items, parsed.items.size),
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            scanning = false,
                            message = FriendlyError.message(getApplication<Application>(), error, R.string.msg_scan_failed),
                        )
                    }
                }
        }

    /** The form as it is now, handed back to the bulk screen when leaving for it. */
    val currentState: ReceiptFormState get() = _state.value

    /** Loads a bulk-scan item, or its last hand edit, into the form. */
    fun loadBulkItem(form: ReceiptFormState) {
        _state.value = form.copy(scanning = false, message = null)
    }

    /** A form filled in from a scan result; a blank form when there is no result. */
    fun stateFromParsed(parsed: ParsedReceipt?): ReceiptFormState {
        val current = _state.value
        val base = ReceiptFormState(
            currencyCode = current.currencyCode,
            signatureBase64 = defaultSignature,
            notesPage1 = current.notesPage1,
            notesPage2 = current.notesPage2,
        )
        if (parsed == null) return base
        return base.copy(
            placeName = parsed.placeName,
            locationAddress = parsed.locationAddress,
            currencyCode = parsed.currencyCode.ifBlank { base.currencyCode },
            category = if (parsed.category.isBlank()) base.category
            else ReceiptCategory.from(parsed.category),
            paymentType = PaymentType.fromScanned(parsed.paymentType) ?: base.paymentType,
            discount = parsed.discount.takeIf { it > 0 } ?: base.discount,
            taxLines = parsed.taxes,
            extraFees = if (includeScanFees) parsed.extraFees else 0.0,
            taxPercent = if (parsed.taxes.isNotEmpty()) parsed.taxes.sumOf { it.percent }
            else parsed.taxPercent.takeIf { it > 0 } ?: base.taxPercent,
            items = parsed.items,
            split = base.split?.copy(itemShares = emptyList()), // the lines changed, so who-shared-what no longer lines up
        )
    }

    /** Saves a batch of bulk-scan receipts. Any without a store name and an item are skipped. */
    fun saveBulk(forms: List<ReceiptFormState>) {
        viewModelScope.launch {
            val account = settingsStore.settings.first()
            var saved = 0
            var downloaded = 0
            forms.filter { it.canGenerate }.forEach { current ->
                val receipt = Receipt(
                    id = 0L,
                    issuerName = account.accountName.orEmpty(),
                    issuerEmail = account.accountEmail.orEmpty(),
                    placeName = current.placeName,
                    locationAddress = current.locationAddress,
                    memberId = current.selectedMember?.id,
                    customerName = current.customerName,
                    customerPhone = current.customerPhone,
                    customerEmail = current.customerEmail,
                    currencyCode = current.currencyCode,
                    category = current.category.name,
                    paymentType = current.paymentType.name,
                    subtotal = current.subtotal,
                    discount = current.discountAmount,
                    taxPercent = current.taxPercent,
                splitJson = SplitCodec.encode(current.split),
                    taxBreakdownJson = if (current.showTaxBreakdown) TaxBreakdownCodec.encode(current.taxLines) else "[]",
                    total = current.total,
                    extraFees = current.extraFees,
                    cashGiven = current.cashGiven,
                    latitude = current.latitude,
                    longitude = current.longitude,
                    notesPage1 = current.notesPage1,
                    notesPage2 = current.notesPage2,
                    signatureBase64 = current.signatureBase64,
                    sourceImageUri = current.sourceImageUri,
                    itemsJson = ReceiptItemCodec.encode(current.items),
                )
                val id = repository.saveReceipt(receipt)
                saved++
                if (account.autoDownloadPdf) {
                    repository.receipt(id)?.let { if (downloadPdf(it, account, announce = false)) downloaded++ }
                }
            }
            PhoneWearSyncManager.push(getApplication<Application>())
            _state.update { it.copy(message = str(R.string.bulk_saved, saved)) }
            if (downloaded > 0) {
                _toasts.emit(
                    str(
                        R.string.msg_pdfs_saved,
                        downloaded,
                        ReceiptDownloader.locationLabel(getApplication<Application>(), account),
                    ),
                )
            }
        }
    }

    /**
     * Saves [receipt]'s PDF to the download location. A failure is reported but never blocks the sale,
     * which is already committed. [announce] is false for bulk saves, which report once at the end.
     */
    private suspend fun downloadPdf(
        receipt: Receipt,
        settings: com.cashmemer.core.data.AppSettings,
        announce: Boolean = true,
    ): Boolean {
        val app = getApplication<Application>()
        val result = ReceiptDownloader.save(app, receipt, settings)
        result.onSuccess { where -> if (announce) _toasts.emit(str(R.string.msg_pdf_saved, where)) }
        result.onFailure { _toasts.emit(str(R.string.msg_pdf_save_failed)) }
        return result.isSuccess
    }

    /** Writes the receipt and clears the form, like the original Generate button. */
    fun generate(onGenerated: (Long) -> Unit = {}) {
        val current = _state.value
        if (!current.canGenerate) {
            _state.update { it.copy(message = str(R.string.msg_need_store_and_item)) }
            return
        }

        viewModelScope.launch {
            // Stamp the issuing account onto the receipt rather than reading it
            // at print time, so a receipt keeps whoever actually rang it up.
            val account = settingsStore.settings.first()

            val receipt = Receipt(
                id = current.editingId,
                issuerName = account.accountName.orEmpty(),
                issuerEmail = account.accountEmail.orEmpty(),
                placeName = current.placeName,
                locationAddress = current.locationAddress,
                memberId = current.selectedMember?.id,
                customerName = current.customerName,
                customerPhone = current.customerPhone,
                customerEmail = current.customerEmail,
                currencyCode = current.currencyCode,
                category = current.category.name,
                paymentType = current.paymentType.name,
                subtotal = current.subtotal,
                // Stored resolved to money, so a % discount prints and totals
                // the same as a fixed one and the receipt row stays simple.
                discount = current.discountAmount,
                taxPercent = current.taxPercent,
                splitJson = SplitCodec.encode(current.split),
                taxBreakdownJson = if (current.showTaxBreakdown) TaxBreakdownCodec.encode(current.taxLines) else "[]",
                total = current.total,
                extraFees = current.extraFees,
                cashGiven = current.cashGiven,
                latitude = current.latitude,
                longitude = current.longitude,
                notesPage1 = current.notesPage1,
                notesPage2 = current.notesPage2,
                signatureBase64 = current.signatureBase64,
                sourceImageUri = current.sourceImageUri,
                itemsJson = ReceiptItemCodec.encode(current.items),
            )

            val id = repository.saveReceipt(receipt)
            com.cashmemer.audio.AppSounds.play(getApplication(), com.cashmemer.audio.AppSounds.Kind.WHOOSH)

            if (current.saveSignatureAsDefault && current.signatureBase64 != null) {
                settingsStore.setDefaultSignature(current.signatureBase64)
            }
            // The currency picker is per-receipt, so generating a foreign-
            // currency memo must not change the app's base — that was flipping
            // the whole Dashboard and History to the last receipt's symbol.
            // The base is set only from Settings now.

            // Keep the watch's "today" figure honest right after a sale.
            PhoneWearSyncManager.push(getApplication<Application>())

            // Push the sale to the cloud immediately when signed in, so a lost
            // phone costs at most the receipt currently being typed.
            val saved = repository.receipt(id)
            saved?.let {
                val app = getApplication<Application>()
                if (FirebaseSync.pushReceipt(app, it).isFailure && FirebaseSync.signedInUid(app) != null) {
                    // The receipt is safe on this phone and uploads on the next sync.
                    _toasts.emit(str(R.string.msg_receipt_not_uploaded))
                }
            }

            // Auto-download PDF (Settings): the receipt's PDF goes straight to the chosen folder.
            if (account.autoDownloadPdf) saved?.let { downloadPdf(it, account) }

            // The sale is committed — the draft has served its purpose.
            DraftStore.clear(getApplication<Application>())

            // Lets the UI run auto-print / auto-send, which need an Activity.
            saved?.let { _generated.emit(it) }

            _state.value = ReceiptFormState(
                currencyCode = "PKR",
                notesPage1 = defaultNotePage1,
                notesPage2 = defaultNotePage2,
                notesPage2Default = defaultNotePage2,
                signatureBase64 = if (current.saveSignatureAsDefault) {
                    current.signatureBase64
                } else {
                    null
                },
                saveSignatureAsDefault = current.saveSignatureAsDefault,
                message = str(R.string.msg_receipt_generated, id),
            )
            onGenerated(id)
        }
    }

    /**
     * Loads an existing receipt back into the form. [editingId] is carried so
     * Generate updates the original rather than creating a second copy.
     */
    fun loadForEdit(id: Long) {
        viewModelScope.launch {
            val receipt = repository.receipt(id) ?: run {
                _state.update { it.copy(message = str(R.string.msg_receipt_missing, id)) }
                return@launch
            }

            _state.value = ReceiptFormState(
                editingId = receipt.id,
                placeName = receipt.placeName,
                locationAddress = receipt.locationAddress,
                customerName = receipt.customerName,
                customerPhone = receipt.customerPhone,
                customerEmail = receipt.customerEmail,
                currencyCode = receipt.currencyCode,
                category = ReceiptCategory.from(receipt.category),
                paymentType = PaymentType.from(receipt.paymentType),
                items = ReceiptItemCodec.decode(receipt.itemsJson),
                discount = receipt.discount,
                taxPercent = receipt.taxPercent,
                taxLines = TaxBreakdownCodec.decode(receipt.taxBreakdownJson),
                split = SplitCodec.decode(receipt.splitJson),
                extraFees = receipt.extraFees,
                cashGiven = receipt.cashGiven,
                latitude = receipt.latitude,
                longitude = receipt.longitude,
                notesPage1 = receipt.notesPage1,
                notesPage2 = receipt.notesPage2,
                signatureBase64 = receipt.signatureBase64,
                sourceImageUri = receipt.sourceImageUri,
                message = str(R.string.msg_editing_receipt, receipt.id),
            )
        }
    }

    /**
     * Clears the form for the next sale but keeps the signature — that is the
     * shopkeeper's own mark, reused all day. Only the Clear button inside the
     * signature box wipes it.
     */
    fun clear() {
        val current = _state.value
        _state.value = ReceiptFormState(
            // Back to the PKR default rather than carrying the last-used currency.
            currencyCode = "PKR",
            notesPage1 = defaultNotePage1,
            notesPage2 = defaultNotePage2,
            notesPage2Default = defaultNotePage2,
            signatureBase64 = current.signatureBase64,
            saveSignatureAsDefault = current.saveSignatureAsDefault,
        )
    }

    private companion object {
        /** Long-edge cap for images sent to the OCR parser. */
        const val MAX_SCAN_EDGE = 1600

        /** Quiet period after typing before a draft is written. */
        const val DRAFT_DEBOUNCE_MILLIS = 1_200L
    }
}
