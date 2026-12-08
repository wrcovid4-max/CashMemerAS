package com.cashmemer.core.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cashmemer_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** App colour. Green is the default and the original look. */
enum class AccentTheme { GREEN, BLUE, RED, YELLOW }

enum class MassPrintOption { PAGE_1, PAGE_2, BOTH }

/** How a single unit is labelled when showing the per-unit price on a memo. */
enum class PriceUnit(val unitLabel: String) {
    PIECE("Qty"),
    KILOGRAM("Kg"),
    GRAM("g"),
    LITRE("L");

    companion object {
        fun from(raw: String?): PriceUnit = entries.firstOrNull { it.name == raw } ?: PIECE
    }
}

/** Mirrors the Settings screen: appearance, general, print, and lock. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentTheme = AccentTheme.GREEN,
    val language: String = "en",
    val autoSend: Boolean = false,
    val saveSignature: Boolean = true,
    /** When on, the signature pad ignores touches so it can't be marked by accident. */
    val signatureLocked: Boolean = false,
    val defaultSignatureBase64: String? = null,
    /** When the default signature last changed on any device; decides which copy wins when signed in on two phones. */
    val signatureUpdatedAt: Long = 0L,
    val autoPrint: Boolean = false,
    val showPage1: Boolean = true,
    val showPage2: Boolean = true,
    val massPrint: MassPrintOption = MassPrintOption.BOTH,
    val priceUnit: PriceUnit = PriceUnit.PIECE,
    val appLock: Boolean = false,
    val passcode: String? = null,
    val defaultCurrency: String = "PKR",
    /** Pre-filled Page 1 note on a new receipt. Editable in Settings. */
    val defaultNotePage1: String = "Thank You for shopping !!!",
    /** When on, the Page 1 note on the receipt form is read-only — it always prints the default. */
    val notePage1Locked: Boolean = false,
    /** Pre-filled Page 2 note on a new receipt. Editable in Settings. */
    val defaultNotePage2: String = "",
    /** When on, the Page 2 note on the receipt form is read-only — it always prints the default. */
    val notePage2Locked: Boolean = false,
    /** When on, a scanned receipt lists each of its taxes instead of one combined tax. */
    val showTaxBreakdown: Boolean = false,
    /** When on, fees read from a scan (delivery, packing) are added to the receipt total. */
    val includeScanFees: Boolean = true,
    /** When off, bulk scanning pauses on mobile data and continues once Wi-Fi is back. */
    val allowBulkOnCellular: Boolean = true,
    /** Spooky sound effects on save, scan finish and photo pick. */
    val appSounds: Boolean = true,
    /** SAF tree uri of the folder auto-backups are written into. */
    val backupFolderUri: String? = null,
    val autoBackup: Boolean = false,
    /** Save a PDF of each receipt as soon as it is generated, including receipts saved from a bulk scan. */
    val autoDownloadPdf: Boolean = true,
    /** SAF tree uri of the folder those PDFs go into; null means Downloads/CashMemer. */
    val downloadFolderUri: String? = null,
    val lastBackupAt: Long = 0L,
    val lastBackupError: String? = null,
    val accountName: String? = null,
    val accountEmail: String? = null,
    val accountPhotoUrl: String? = null,
    // Connected Devices & Integrations
    val paymentTerminalEnabled: Boolean = true,
    val ocrCompanionEnabled: Boolean = true,
    val autoReconnect: Boolean = true,
    val autoConnectDefault: Boolean = true,
    val askBeforeNewDevice: Boolean = true,
    val showStatusInBar: Boolean = true,
    val connectionNotifications: Boolean = true,
    val confirmationSounds: Boolean = true,
    val vibrationFeedback: Boolean = true,
    val defaultDeviceAddress: String? = null,
) {
    val signedIn: Boolean get() = accountEmail != null
}

class SettingsStore(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_theme")
        val LANGUAGE = stringPreferencesKey("language")
        val AUTO_SEND = booleanPreferencesKey("auto_send")
        val SAVE_SIGNATURE = booleanPreferencesKey("save_signature")
        val SIGNATURE_LOCKED = booleanPreferencesKey("signature_locked")
        val DEFAULT_SIGNATURE = stringPreferencesKey("default_signature")
        val SIGNATURE_UPDATED_AT = longPreferencesKey("signature_updated_at")
        val AUTO_PRINT = booleanPreferencesKey("auto_print")
        val SHOW_PAGE_1 = booleanPreferencesKey("show_page_1")
        val SHOW_PAGE_2 = booleanPreferencesKey("show_page_2")
        val MASS_PRINT = stringPreferencesKey("mass_print")
        val PRICE_UNIT = stringPreferencesKey("price_unit")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val PASSCODE = stringPreferencesKey("passcode")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val DEFAULT_NOTE_PAGE1 = stringPreferencesKey("default_note_page1")
        val NOTE_PAGE1_LOCKED = booleanPreferencesKey("note_page1_locked")
        val DEFAULT_NOTE_PAGE2 = stringPreferencesKey("default_note_page2")
        val NOTE_PAGE2_LOCKED = booleanPreferencesKey("note_page2_locked")
        val SHOW_TAX_BREAKDOWN = booleanPreferencesKey("show_tax_breakdown")
        val INCLUDE_SCAN_FEES = booleanPreferencesKey("include_scan_fees")
        val ALLOW_BULK_CELLULAR = booleanPreferencesKey("allow_bulk_cellular")
        val APP_SOUNDS = booleanPreferencesKey("app_sounds")
        val BACKUP_FOLDER = stringPreferencesKey("backup_folder_uri")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        val AUTO_DOWNLOAD_PDF = booleanPreferencesKey("auto_download_pdf")
        val DOWNLOAD_FOLDER = stringPreferencesKey("download_folder_uri")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_ERROR = stringPreferencesKey("last_backup_error")
        val ACCOUNT_NAME = stringPreferencesKey("account_name")
        val ACCOUNT_EMAIL = stringPreferencesKey("account_email")
        val ACCOUNT_PHOTO = stringPreferencesKey("account_photo")
        val PAYMENT_TERMINAL = booleanPreferencesKey("payment_terminal_enabled")
        val OCR_COMPANION = booleanPreferencesKey("ocr_companion_enabled")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_CONNECT_DEFAULT = booleanPreferencesKey("auto_connect_default")
        val ASK_BEFORE_NEW = booleanPreferencesKey("ask_before_new_device")
        val SHOW_STATUS_BAR = booleanPreferencesKey("show_status_in_bar")
        val CONNECTION_NOTIFICATIONS = booleanPreferencesKey("connection_notifications")
        val CONFIRMATION_SOUNDS = booleanPreferencesKey("confirmation_sounds")
        val VIBRATION_FEEDBACK = booleanPreferencesKey("vibration_feedback")
        val DEFAULT_DEVICE = stringPreferencesKey("default_device_address")
    }

    /** Every device toggle, keyed by the enum the Devices screen renders from. */
    enum class DeviceToggle(internal val key: Preferences.Key<Boolean>, val label: String) {
        PAYMENT_TERMINAL(Keys.PAYMENT_TERMINAL, "Payment Terminal Integration"),
        OCR_COMPANION(Keys.OCR_COMPANION, "Android OCR Companion"),
        AUTO_RECONNECT(Keys.AUTO_RECONNECT, "Auto-reconnect to paired devices"),
        AUTO_CONNECT_DEFAULT(Keys.AUTO_CONNECT_DEFAULT, "Auto-connect to default device"),
        ASK_BEFORE_NEW(Keys.ASK_BEFORE_NEW, "Ask before connecting new device"),
        SHOW_STATUS_BAR(Keys.SHOW_STATUS_BAR, "Show status in status bar"),
        CONNECTION_NOTIFICATIONS(Keys.CONNECTION_NOTIFICATIONS, "Enable connection notifications"),
        CONFIRMATION_SOUNDS(Keys.CONFIRMATION_SOUNDS, "Scan/payment confirmation sounds"),
        VIBRATION_FEEDBACK(Keys.VIBRATION_FEEDBACK, "Vibration feedback"),
    }

    fun AppSettings.isEnabled(toggle: DeviceToggle): Boolean = when (toggle) {
        DeviceToggle.PAYMENT_TERMINAL -> paymentTerminalEnabled
        DeviceToggle.OCR_COMPANION -> ocrCompanionEnabled
        DeviceToggle.AUTO_RECONNECT -> autoReconnect
        DeviceToggle.AUTO_CONNECT_DEFAULT -> autoConnectDefault
        DeviceToggle.ASK_BEFORE_NEW -> askBeforeNewDevice
        DeviceToggle.SHOW_STATUS_BAR -> showStatusInBar
        DeviceToggle.CONNECTION_NOTIFICATIONS -> connectionNotifications
        DeviceToggle.CONFIRMATION_SOUNDS -> confirmationSounds
        DeviceToggle.VIBRATION_FEEDBACK -> vibrationFeedback
    }

    suspend fun setDeviceToggle(toggle: DeviceToggle, value: Boolean) =
        put(toggle.key, value)

    suspend fun setDefaultDevice(address: String?) {
        context.dataStore.edit { prefs ->
            if (address == null) prefs.remove(Keys.DEFAULT_DEVICE)
            else prefs[Keys.DEFAULT_DEVICE] = address
        }
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    private fun Preferences.toSettings() = AppSettings(
        themeMode = enumValueOrDefault(this[Keys.THEME], ThemeMode.SYSTEM),
        accent = enumValueOrDefault(this[Keys.ACCENT], AccentTheme.GREEN),
        language = this[Keys.LANGUAGE] ?: "en",
        autoSend = this[Keys.AUTO_SEND] ?: false,
        saveSignature = this[Keys.SAVE_SIGNATURE] ?: true,
        signatureLocked = this[Keys.SIGNATURE_LOCKED] ?: false,
        defaultSignatureBase64 = this[Keys.DEFAULT_SIGNATURE],
        signatureUpdatedAt = this[Keys.SIGNATURE_UPDATED_AT] ?: 0L,
        autoPrint = this[Keys.AUTO_PRINT] ?: false,
        showPage1 = this[Keys.SHOW_PAGE_1] ?: true,
        showPage2 = this[Keys.SHOW_PAGE_2] ?: true,
        massPrint = enumValueOrDefault(this[Keys.MASS_PRINT], MassPrintOption.BOTH),
        priceUnit = PriceUnit.from(this[Keys.PRICE_UNIT]),
        appLock = this[Keys.APP_LOCK] ?: false,
        passcode = this[Keys.PASSCODE],
        // Always PKR. An older build could save another currency here, and that value
        // would otherwise survive every rebuild and reopen the form in that currency.
        // No screen can change the default, so the stored value is ignored.
        defaultCurrency = "PKR",
        defaultNotePage1 = this[Keys.DEFAULT_NOTE_PAGE1] ?: "Thank You for shopping !!!",
        notePage1Locked = this[Keys.NOTE_PAGE1_LOCKED] ?: false,
        defaultNotePage2 = this[Keys.DEFAULT_NOTE_PAGE2] ?: "",
        notePage2Locked = this[Keys.NOTE_PAGE2_LOCKED] ?: false,
        showTaxBreakdown = this[Keys.SHOW_TAX_BREAKDOWN] ?: false,
        includeScanFees = this[Keys.INCLUDE_SCAN_FEES] ?: true,
        allowBulkOnCellular = this[Keys.ALLOW_BULK_CELLULAR] ?: true,
        appSounds = this[Keys.APP_SOUNDS] ?: true,
        backupFolderUri = this[Keys.BACKUP_FOLDER],
        autoBackup = this[Keys.AUTO_BACKUP] ?: false,
        autoDownloadPdf = this[Keys.AUTO_DOWNLOAD_PDF] ?: true,
        downloadFolderUri = this[Keys.DOWNLOAD_FOLDER],
        lastBackupAt = this[Keys.LAST_BACKUP_AT] ?: 0L,
        lastBackupError = this[Keys.LAST_BACKUP_ERROR],
        accountName = this[Keys.ACCOUNT_NAME],
        accountEmail = this[Keys.ACCOUNT_EMAIL],
        accountPhotoUrl = this[Keys.ACCOUNT_PHOTO],
        paymentTerminalEnabled = this[Keys.PAYMENT_TERMINAL] ?: true,
        ocrCompanionEnabled = this[Keys.OCR_COMPANION] ?: true,
        autoReconnect = this[Keys.AUTO_RECONNECT] ?: true,
        autoConnectDefault = this[Keys.AUTO_CONNECT_DEFAULT] ?: true,
        askBeforeNewDevice = this[Keys.ASK_BEFORE_NEW] ?: true,
        showStatusInBar = this[Keys.SHOW_STATUS_BAR] ?: true,
        connectionNotifications = this[Keys.CONNECTION_NOTIFICATIONS] ?: true,
        confirmationSounds = this[Keys.CONFIRMATION_SOUNDS] ?: true,
        vibrationFeedback = this[Keys.VIBRATION_FEEDBACK] ?: true,
        defaultDeviceAddress = this[Keys.DEFAULT_DEVICE],
    )

    suspend fun setThemeMode(mode: ThemeMode) = put(Keys.THEME, mode.name)

    /** Saves the colour and applies it straight away in every screen of the app (also remembered for the next launch). */
    suspend fun setAccent(accent: AccentTheme) {
        put(Keys.ACCENT, accent.name)
        com.cashmemer.core.ui.theme.AccentPreference.set(context, accent)
    }
    suspend fun setLanguage(tag: String) = put(Keys.LANGUAGE, tag)
    suspend fun setAutoSend(value: Boolean) = put(Keys.AUTO_SEND, value)

    suspend fun setSignatureLocked(value: Boolean) = put(Keys.SIGNATURE_LOCKED, value)
    suspend fun setSaveSignature(value: Boolean) = put(Keys.SAVE_SIGNATURE, value)
    suspend fun setAutoPrint(value: Boolean) = put(Keys.AUTO_PRINT, value)
    suspend fun setShowPage1(value: Boolean) = put(Keys.SHOW_PAGE_1, value)
    suspend fun setShowPage2(value: Boolean) = put(Keys.SHOW_PAGE_2, value)
    suspend fun setMassPrint(option: MassPrintOption) = put(Keys.MASS_PRINT, option.name)

    suspend fun setPriceUnit(unit: PriceUnit) = put(Keys.PRICE_UNIT, unit.name)
    suspend fun setAppLock(value: Boolean) = put(Keys.APP_LOCK, value)
    suspend fun setDefaultCurrency(code: String) = put(Keys.DEFAULT_CURRENCY, code)

    suspend fun setDefaultNotePage1(value: String) = put(Keys.DEFAULT_NOTE_PAGE1, value)
    suspend fun setNotePage1Locked(value: Boolean) = put(Keys.NOTE_PAGE1_LOCKED, value)
    suspend fun setDefaultNotePage2(value: String) = put(Keys.DEFAULT_NOTE_PAGE2, value)
    suspend fun setNotePage2Locked(value: Boolean) = put(Keys.NOTE_PAGE2_LOCKED, value)
    suspend fun setShowTaxBreakdown(value: Boolean) = put(Keys.SHOW_TAX_BREAKDOWN, value)
    suspend fun setIncludeScanFees(value: Boolean) = put(Keys.INCLUDE_SCAN_FEES, value)
    suspend fun setAllowBulkOnCellular(value: Boolean) = put(Keys.ALLOW_BULK_CELLULAR, value)
    suspend fun setAppSounds(value: Boolean) = put(Keys.APP_SOUNDS, value)
    suspend fun setAutoBackup(value: Boolean) = put(Keys.AUTO_BACKUP, value)
    suspend fun setAutoDownloadPdf(value: Boolean) = put(Keys.AUTO_DOWNLOAD_PDF, value)

    suspend fun setDownloadFolder(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.DOWNLOAD_FOLDER)
            else prefs[Keys.DOWNLOAD_FOLDER] = uri
        }
    }

    suspend fun setBackupFolder(uri: String?) {
        context.dataStore.edit { prefs ->
            if (uri == null) prefs.remove(Keys.BACKUP_FOLDER)
            else prefs[Keys.BACKUP_FOLDER] = uri
        }
    }

    /** Reset every preference to the declared AppSettings defaults on logout. */
    suspend fun resetToDefaults() {
        context.dataStore.edit { it.clear() }
    }

    /** Stores the signed-in Google identity, or clears it on sign-out. */
    suspend fun setAccount(name: String?, email: String?, photoUrl: String?) {
        context.dataStore.edit { prefs ->
            if (email == null) {
                prefs.remove(Keys.ACCOUNT_NAME)
                prefs.remove(Keys.ACCOUNT_EMAIL)
                prefs.remove(Keys.ACCOUNT_PHOTO)
            } else {
                prefs[Keys.ACCOUNT_EMAIL] = email
                name?.let { prefs[Keys.ACCOUNT_NAME] = it }
                photoUrl?.let { prefs[Keys.ACCOUNT_PHOTO] = it }
            }
        }
    }

    /** Records the outcome of a backup run so Settings can show it. */
    suspend fun recordBackupResult(succeededAt: Long?, error: String?) {
        context.dataStore.edit { prefs ->
            succeededAt?.let { prefs[Keys.LAST_BACKUP_AT] = it }
            if (error == null) prefs.remove(Keys.LAST_BACKUP_ERROR)
            else prefs[Keys.LAST_BACKUP_ERROR] = error
        }
    }

    suspend fun setDefaultSignature(base64: String?) {
        context.dataStore.edit { prefs ->
            if (base64 == null) prefs.remove(Keys.DEFAULT_SIGNATURE)
            else prefs[Keys.DEFAULT_SIGNATURE] = base64
            prefs[Keys.SIGNATURE_UPDATED_AT] = System.currentTimeMillis()
        }
    }

    /** Takes the signature that came from the cloud or a backup file, keeping its own timestamp. */
    suspend fun applyRemoteSignature(base64: String, locked: Boolean?, updatedAt: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SIGNATURE] = base64
            prefs[Keys.SIGNATURE_UPDATED_AT] = updatedAt
            if (locked != null) prefs[Keys.SIGNATURE_LOCKED] = locked
        }
    }

    suspend fun setPasscode(passcode: String?) {
        context.dataStore.edit { prefs ->
            if (passcode == null) prefs.remove(Keys.PASSCODE)
            else prefs[Keys.PASSCODE] = passcode
        }
    }

    private suspend fun put(key: Preferences.Key<String>, value: String) {
        context.dataStore.edit { it[key] = value }
    }

    private suspend fun put(key: Preferences.Key<Boolean>, value: Boolean) {
        context.dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: default
}
