package com.cashmemer.ui.settings

import com.cashmemer.core.ui.theme.onSwatch
import com.cashmemer.core.ui.theme.swatch
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import com.cashmemer.ui.components.AppleText
import com.cashmemer.util.FriendlyError
import com.cashmemer.ui.components.InfoIcon
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Copyright
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Web
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cashmemer.R
import com.cashmemer.core.data.AppSettings
import com.cashmemer.core.data.CashMemerRepository
import com.cashmemer.core.data.MassPrintOption
import com.cashmemer.core.data.PriceUnit
import com.cashmemer.core.data.SettingsStore
import com.cashmemer.core.data.ThemeMode
import com.cashmemer.core.util.Format
import com.cashmemer.auth.GoogleAuth
import com.cashmemer.backup.BackupScheduler
import com.cashmemer.backup.BackupWriter
import com.cashmemer.sync.FirebaseSync
import com.cashmemer.ui.components.SectionCard
import com.cashmemer.ui.components.SectionTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)
    private val repository = CashMemerRepository.get(application)

    /** See ReceiptFormViewModel — no composable scope here either. */
    private fun str(@androidx.annotation.StringRes id: Int, vararg args: Any): String =
        getApplication<Application>().getString(id, *args)

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = launch { store.setThemeMode(mode) }
    fun setAccent(accent: com.cashmemer.core.data.AccentTheme) = launch { store.setAccent(accent) }
    fun setAutoSend(value: Boolean) = launch { store.setAutoSend(value) }
    fun setSaveSignature(value: Boolean) = launch { store.setSaveSignature(value) }
    fun setSignatureLocked(value: Boolean) = launch { store.setSignatureLocked(value) }
    fun setDefaultNotePage1(value: String) = launch { store.setDefaultNotePage1(value) }
    fun setNotePage1Locked(value: Boolean) = launch { store.setNotePage1Locked(value) }
    fun setDefaultNotePage2(value: String) = launch { store.setDefaultNotePage2(value) }
    fun setNotePage2Locked(value: Boolean) = launch { store.setNotePage2Locked(value) }
    fun setShowTaxBreakdown(value: Boolean) = launch { store.setShowTaxBreakdown(value) }
    fun setIncludeScanFees(value: Boolean) = launch { store.setIncludeScanFees(value) }
    fun setAllowBulkOnCellular(value: Boolean) = launch { store.setAllowBulkOnCellular(value) }
    fun setAppSounds(value: Boolean) = launch { store.setAppSounds(value) }
    fun setAutoPrint(value: Boolean) = launch { store.setAutoPrint(value) }
    fun setShowPage1(value: Boolean) = launch { store.setShowPage1(value) }
    fun setShowPage2(value: Boolean) = launch { store.setShowPage2(value) }
    fun setMassPrint(option: MassPrintOption) = launch { store.setMassPrint(option) }
    fun setPriceUnit(unit: PriceUnit) = launch { store.setPriceUnit(unit) }
    fun setAppLock(value: Boolean) = launch { store.setAppLock(value) }

    fun setPasscode(passcode: String, confirm: String) {
        if (passcode.length != 4 || passcode != confirm) {
            _message.value = str(R.string.msg_passcode_mismatch)
            return
        }
        launch {
            store.setPasscode(passcode)
            _message.value = str(R.string.msg_passcode_updated)
        }
    }

    /** Writes the whole database to the file the shopkeeper picked. */
    fun exportTo(uri: Uri) = launch {
        val app = getApplication<Application>()
        runCatching {
            val json = com.cashmemer.backup.BackupExtras.attach(app, repository.exportJson())
            app.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                ?: error(str(R.string.msg_file_write_failed))
        }
            .onSuccess { _message.value = str(R.string.msg_backup_saved) }
            .onFailure { _message.value = FriendlyError.message(getApplication<Application>(), it, R.string.msg_backup_failed) }
    }

    /** Replaces everything local with a previously saved copy. */
    fun importFrom(uri: Uri) = launch {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.openInputStream(uri)?.use {
                it.readBytes().decodeToString()
            } ?: error(str(R.string.msg_file_read_failed))
        }
            .mapCatching { json -> repository.importJson(json).getOrThrow().also { com.cashmemer.backup.BackupExtras.restore(app, json) } }
            .onSuccess { _message.value = str(R.string.msg_restored_records, it) }
            .onFailure { _message.value = FriendlyError.message(getApplication<Application>(), it, R.string.msg_restore_failed) }
    }

    /**
     * Stores the folder the user picked and takes a persistable grant so the
     * scheduled worker can still write to it after a reboot.
     */
    fun setBackupFolder(uri: Uri) = launch {
        val app = getApplication<Application>()
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        store.setBackupFolder(uri.toString())
        _message.value = str(R.string.msg_backup_folder_set)
    }

    fun setAutoDownloadPdf(value: Boolean) = launch { store.setAutoDownloadPdf(value) }

    /** Stores the folder receipt PDFs are downloaded into; null goes back to Downloads/CashMemer. */
    fun setDownloadFolder(uri: Uri?) = launch {
        val app = getApplication<Application>()
        if (uri != null) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        store.setDownloadFolder(uri?.toString())
    }

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    /** [activityContext] must be an Activity — the chooser needs a window. */
    fun signIn(activityContext: Context) = launch {
        GoogleAuth.signIn(activityContext)
            .onSuccess { account ->
                val app = getApplication<Application>()
                if (!FirebaseSync.isConfigured(app)) {
                    _message.value = str(R.string.msg_no_google_services)
                    return@onSuccess
                }

                // Do not persist a connected-account badge until Firebase has
                // actually accepted the Google ID token and issued a Firebase UID.
                FirebaseSync.authenticate(app, account.idToken)
                    .onSuccess {
                        store.setAccount(account.name, account.email, account.photoUrl)
                        _syncing.value = true
                        try {
                            FirebaseSync.sync(app)
                                .onSuccess { count ->
                                    _message.value = if (count == 0) str(R.string.msg_sync_up_to_date) else str(R.string.msg_synced_records, count)
                                }
                                .onFailure { error ->
                                    _message.value = FriendlyError.message(
                                        app, error, R.string.msg_sync_failed
                                    ) + detail(error)
                                }
                        } finally {
                            _syncing.value = false
                        }
                    }
                    .onFailure { error ->
                        _message.value = FriendlyError.message(
                            app, error, R.string.msg_sign_in_sync_failed_plain
                        )
                    }
            }
            .onFailure { error ->
                _message.value = when (error) {
                    is GoogleAuth.CancelledException -> null
                    is GoogleAuth.NotConfiguredException -> str(R.string.msg_no_web_client_id)
                    else -> FriendlyError.message(getApplication<Application>(), error, R.string.msg_sign_in_failed)
                }
            }
    }

    /** The real reason in brackets after the friendly text, so a failure can be diagnosed instead of guessed. */
    private fun detail(error: Throwable): String =
        " (${error.javaClass.simpleName}: ${(error.message ?: "no message").replace('\n', ' ').take(160)})"

    private var signOutWarnedAt = 0L

    fun signOut(activityContext: Context) = launch {
        val app = getApplication<Application>()
        // Signing out deletes this phone's copy, so bring the cloud copy up to date first. If that fails, keep the
        // receipts and say so; tapping Sign out again within a minute signs out anyway, so a broken cloud setup
        // can never trap the user.
        if (FirebaseSync.signedInUid(app) != null) {
            _syncing.value = true
            val result = try { FirebaseSync.sync(app) } finally { _syncing.value = false }
            if (result.isFailure) {
                val now = System.currentTimeMillis()
                if (now - signOutWarnedAt > 60_000L) {
                    signOutWarnedAt = now
                    _message.value = str(R.string.msg_signout_not_backed_up)
                    return@launch
                }
            }
        }
        // Disconnect first so no later background operation can repopulate the
        // local database after the user has explicitly logged out.
        FirebaseSync.signOut(app)
        repository.clearLocalData()
        com.cashmemer.ui.receipts.DraftStore.clear(app)
        com.cashmemer.ui.ai.AiChatHistory.clear(app)
        BackupScheduler.disable(app)
        store.resetToDefaults()
        GoogleAuth.signOut(activityContext, store)
        // The music is not tied to the account, so signing out must not stop it.
        _message.value = str(R.string.msg_signed_out)
    }

    /** Two-way sync: takes newer receipts from the cloud, uploads newer ones from this device. */
    fun syncUp() = runSync { FirebaseSync.sync(getApplication<Application>()) }

    /** Pulls the cloud copy down, replacing what is on this device. */
    fun syncDown() = runSync { FirebaseSync.pull(getApplication<Application>()) }

    private fun runSync(block: suspend () -> Result<Int>) = launch {
        if (_syncing.value) return@launch
        _syncing.value = true
        block()
            .onSuccess { _message.value = if (it == 0) str(R.string.msg_sync_up_to_date) else str(R.string.msg_synced_records, it) }
            .onFailure { error ->
                _message.value = when (error) {
                    is FirebaseSync.NotConfiguredException ->
                        str(R.string.msg_no_google_services)
                    is FirebaseSync.NotSignedInException -> str(R.string.msg_session_expired)
                    else -> FriendlyError.message(getApplication<Application>(), error, R.string.msg_sync_failed) + detail(error)
                }
            }
        _syncing.value = false
    }

    fun setAutoBackup(enabled: Boolean) = launch {
        store.setAutoBackup(enabled)
        val app = getApplication<Application>()
        if (enabled) BackupScheduler.enable(app) else BackupScheduler.disable(app)
    }

    fun backupNow() = launch {
        BackupWriter.run(getApplication<Application>())
            .onSuccess { _message.value = str(R.string.msg_saved_file, it) }
            .onFailure { _message.value = FriendlyError.message(getApplication<Application>(), it, R.string.msg_backup_failed) }
    }


    fun consumeMessage() {
        _message.value = null
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onOpenDevices: () -> Unit = {},
    viewModel: SettingsViewModel = viewModel(),
) {
    val message by viewModel.message.collectAsState()
    val syncing by viewModel.syncing.collectAsState()
    val context = LocalContext.current
    val cloudReady = remember(context) { FirebaseSync.isConfigured(context) }

    // The result of Sync, Restore and Back up used to be the last line of this long list, far below the buttons,
    // so pressing them looked like nothing happened. It now floats at the bottom of the screen wherever you are.
    androidx.compose.runtime.LaunchedEffect(message) {
        // Short for good news, longer for problems that need reading. The OK button closes it at once.
        val text = message
        if (text != null) {
            val bad = text.contains("(") && text.contains("Exception") || text.contains("fail", true) || text.contains("couldn", true) || text.contains("expired", true)
            kotlinx.coroutines.delay(if (bad) 10_000L else 3_000L)
            viewModel.consumeMessage()
        }
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            AccountCard(
                settings = settings,
                cloudReady = cloudReady,
                syncing = syncing,
                onSignIn = { viewModel.signIn(context) },
                onSignOut = { viewModel.signOut(context) },
                onSyncUp = viewModel::syncUp,
                onSyncDown = viewModel::syncDown,
            )
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Devices, stringResource(R.string.connected_devices))
                AppleText(
                    stringResource(R.string.connected_devices_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onOpenDevices, modifier = Modifier.fillMaxWidth()) {
                    AppleText(stringResource(R.string.action_open))
                }
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Palette, stringResource(R.string.appearance_settings))
                AppleText(
                    stringResource(R.string.appearance_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = {
                                AppleText(
                                    stringResource(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> R.string.theme_system
                                            ThemeMode.LIGHT -> R.string.theme_light
                                            ThemeMode.DARK -> R.string.theme_dark
                                        }
                                    )
                                )
                            },
                        )
                    }
                }
                AccentPicker(selected = settings.accent, onSelect = viewModel::setAccent)
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Settings, stringResource(R.string.general_settings))
                ToggleRow(stringResource(R.string.save_signature), settings.saveSignature, viewModel::setSaveSignature, info = stringResource(R.string.info_save_signature))
                ToggleRow(stringResource(R.string.lock_signature), settings.signatureLocked, viewModel::setSignatureLocked, info = stringResource(R.string.info_lock_signature))
                ToggleRow(
                    stringResource(R.string.show_tax_breakdown),
                    settings.showTaxBreakdown,
                    viewModel::setShowTaxBreakdown,
                    info = stringResource(R.string.info_show_tax_breakdown),
                )
                ToggleRow(
                    stringResource(R.string.show_scan_fees),
                    settings.includeScanFees,
                    viewModel::setIncludeScanFees,
                    info = stringResource(R.string.info_show_scan_fees),
                )
                ToggleRow(
                    stringResource(R.string.allow_bulk_cellular),
                    settings.allowBulkOnCellular,
                    viewModel::setAllowBulkOnCellular,
                    info = stringResource(R.string.info_allow_bulk_cellular),
                )
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Description, stringResource(R.string.default_note_page1))
                AppleText(
                    stringResource(R.string.default_note_page1_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                var note by remember(settings.defaultNotePage1) {
                    mutableStateOf(settings.defaultNotePage1)
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = {
                        note = it
                        viewModel.setDefaultNotePage1(it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                ToggleRow(
                    stringResource(R.string.lock_page1_note),
                    settings.notePage1Locked,
                    viewModel::setNotePage1Locked,
                    info = stringResource(R.string.info_lock_page1_note),
                )

                AppleText(
                    stringResource(R.string.default_note_page2),
                    style = MaterialTheme.typography.titleMedium,
                )
                var note2 by remember(settings.defaultNotePage2) {
                    mutableStateOf(settings.defaultNotePage2)
                }
                OutlinedTextField(
                    value = note2,
                    onValueChange = {
                        note2 = it
                        viewModel.setDefaultNotePage2(it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                ToggleRow(
                    stringResource(R.string.lock_page2_note),
                    settings.notePage2Locked,
                    viewModel::setNotePage2Locked,
                    info = stringResource(R.string.info_lock_page2_note),
                )
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Print, stringResource(R.string.print_settings))
                ToggleRow(stringResource(R.string.auto_print), settings.autoPrint, viewModel::setAutoPrint, info = stringResource(R.string.info_auto_print))
                ToggleRow(stringResource(R.string.show_page_1), settings.showPage1, viewModel::setShowPage1, info = stringResource(R.string.info_show_page_1))
                ToggleRow(stringResource(R.string.show_page_2), settings.showPage2, viewModel::setShowPage2, info = stringResource(R.string.info_show_page_2))

                AppleText(stringResource(R.string.mass_print_option), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MassPrintOption.entries.forEach { option ->
                        FilterChip(
                            selected = settings.massPrint == option,
                            onClick = { viewModel.setMassPrint(option) },
                            label = {
                                AppleText(
                                    when (option) {
                                        MassPrintOption.PAGE_1 -> stringResource(R.string.page_1)
                                        MassPrintOption.PAGE_2 -> stringResource(R.string.page_2)
                                        MassPrintOption.BOTH -> stringResource(R.string.both)
                                    }
                                )
                            },
                        )
                    }
                }
                AppleText(
                    stringResource(R.string.mass_print_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Settings, stringResource(R.string.price_unit_title))
                AppleText(
                    stringResource(R.string.price_unit_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriceUnit.entries.forEach { unit ->
                        FilterChip(
                            selected = settings.priceUnit == unit,
                            onClick = { viewModel.setPriceUnit(unit) },
                            label = { AppleText(unit.unitLabel) },
                        )
                    }
                }
            }
        }

        item {
            SectionCard {
                RowTitle(Icons.Filled.Lock, stringResource(R.string.app_lock))
                ToggleRow(stringResource(R.string.require_secure_lock), settings.appLock, viewModel::setAppLock, info = stringResource(R.string.info_app_lock))
                AppleText(
                    stringResource(R.string.app_lock_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item { PasscodeCard(onUpdate = viewModel::setPasscode) }

        item { AutoDownloadCard(settings = settings, viewModel = viewModel) }
        item { AutoBackupCard(settings = settings, viewModel = viewModel) }

        item { BackupCard(viewModel = viewModel) }

        item { AboutCard() }

    }
    message?.let { text ->
        androidx.compose.material3.Surface(
            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(16.dp).fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 8.dp,
        ) {
            androidx.compose.foundation.layout.Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                AppleText(
                    text = text,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                )
                androidx.compose.material3.TextButton(onClick = viewModel::consumeMessage) { AppleText("OK", color = MaterialTheme.colorScheme.inversePrimary) }
            }
        }
    }
    }
}

private const val SITE = "https://wrcovid4-max.github.io/Cash-Meter"

/** Links out to the Cash Memer website pages that make sense inside the app. */
@Composable
private fun AboutCard() {
    SectionCard {
        RowTitle(Icons.Filled.Info, stringResource(R.string.about_links))
        LinkRow(Icons.Filled.Language, R.string.link_website, "$SITE/index.html")
        LinkRow(Icons.Filled.Web, R.string.link_web_app, "$SITE/web-app.html")
        LinkRow(Icons.Filled.SupportAgent, R.string.link_support, "$SITE/support.html")
        LinkRow(Icons.Filled.Newspaper, R.string.link_news, "$SITE/news.html")
        LinkRow(Icons.Filled.Download, R.string.link_download, "$SITE/download.html")
        LinkRow(Icons.Filled.PrivacyTip, R.string.link_privacy, "$SITE/privacy.html")
        LinkRow(Icons.Filled.Description, R.string.link_terms, "$SITE/terms.html")
        LinkRow(Icons.Filled.Copyright, R.string.link_trademarks, "$SITE/trademarks.html")
    }
}

@Composable
private fun LinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    labelRes: Int,
    url: String,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        AppleText(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun RowTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        SectionTitle(title, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    info: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppleText(label, style = MaterialTheme.typography.titleMedium)
            if (info != null) InfoIcon(title = label, body = info)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PasscodeCard(onUpdate: (String, String) -> Unit) {
    var passcode by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    SectionCard {
        SectionTitle(stringResource(R.string.custom_passcode_lock))
        AppleText(
            stringResource(R.string.custom_passcode_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = passcode,
            onValueChange = { if (it.length <= 4) passcode = it.filter(Char::isDigit) },
            label = { AppleText(stringResource(R.string.enter_new_passcode)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = confirm,
            onValueChange = { if (it.length <= 4) confirm = it.filter(Char::isDigit) },
            label = { AppleText(stringResource(R.string.confirm_new_passcode)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    passcode = ""
                    confirm = ""
                },
                modifier = Modifier.weight(1f),
            ) { AppleText(stringResource(R.string.action_cancel)) }
            Button(
                onClick = { onUpdate(passcode, confirm) },
                modifier = Modifier.weight(1f),
            ) { AppleText(stringResource(R.string.action_update)) }
        }
    }
}

/**
 * Google account card. Sign-in establishes identity only — it is not a cloud
 * backup, so the copy here says so rather than implying the data is safe.
 */
@Composable
private fun AccountCard(
    settings: AppSettings,
    cloudReady: Boolean,
    syncing: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncUp: () -> Unit,
    onSyncDown: () -> Unit,
) {
    SectionCard {
        RowTitle(Icons.Filled.AccountCircle, stringResource(R.string.cloud_sync_backup))

        if (settings.signedIn) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!settings.accountPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = settings.accountPhotoUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column {
                    AppleText(
                        text = settings.accountName ?: "Signed in",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    AppleText(
                        text = settings.accountEmail.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (cloudReady) {
                AppleText(
                    text = stringResource(R.string.cloud_sync_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onSyncUp,
                        enabled = !syncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        AppleText(stringResource(R.string.sync))
                    }
                    OutlinedButton(
                        onClick = onSyncDown,
                        enabled = !syncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        AppleText(stringResource(R.string.restore))
                    }
                }
                AppleText(
                    text = stringResource(R.string.restore_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                AppleText(
                    text = stringResource(R.string.cloud_sync_off),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (syncing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                AppleText(stringResource(R.string.sign_out))
            }
        } else if (GoogleAuth.isConfigured) {
            AppleText(
                text = stringResource(R.string.sign_in_prompt),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onSignIn, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                AppleText(stringResource(R.string.sign_in_google))
            }
        } else {
            // Not an error — nothing is broken and nothing is lost. Offering a
            // button that can only fail, under a red line of code-speak, made
            // it look like both.
            var showingSteps by remember { mutableStateOf(false) }

            AppleText(
                text = stringResource(R.string.sign_in_optional),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { showingSteps = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.AccountCircle, contentDescription = null)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                AppleText(stringResource(R.string.sign_in_how_to))
            }

            if (showingSteps) {
                AlertDialog(
                    onDismissRequest = { showingSteps = false },
                    title = { AppleText(stringResource(R.string.setup_sign_in_title)) },
                    text = { AppleText(stringResource(R.string.setup_sign_in_steps)) },
                    confirmButton = {
                        TextButton(onClick = { showingSteps = false }) {
                            AppleText(stringResource(R.string.action_got_it))
                        }
                    },
                )
            }
        }
    }
}

/**
 * Scheduled backups. Point this at a Drive/Dropbox-synced folder and the
 * snapshots leave the phone on their own.
 */
/** Auto-download PDF: on/off, and where the PDFs go. */
@Composable
private fun AutoDownloadCard(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let(viewModel::setDownloadFolder) }

    SectionCard {
        RowTitle(Icons.Filled.FileDownload, stringResource(R.string.auto_download_pdf))
        ToggleRow(
            stringResource(R.string.auto_download_pdf),
            settings.autoDownloadPdf,
            viewModel::setAutoDownloadPdf,
            info = stringResource(R.string.info_auto_download_pdf),
        )

        AppleText(stringResource(R.string.download_location), style = MaterialTheme.typography.titleMedium)
        AppleText(
            text = com.cashmemer.print.ReceiptDownloader.locationLabel(context, settings),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            AppleText(
                if (settings.downloadFolderUri == null) stringResource(R.string.choose_download_folder)
                else stringResource(R.string.change_download_folder),
            )
        }
        if (settings.downloadFolderUri != null) {
            androidx.compose.material3.TextButton(onClick = { viewModel.setDownloadFolder(null) }) {
                AppleText(stringResource(R.string.use_default_download_folder))
            }
        }
    }
}

@Composable
private fun AutoBackupCard(
    settings: AppSettings,
    viewModel: SettingsViewModel,
) {
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let(viewModel::setBackupFolder) }

    SectionCard {
        RowTitle(Icons.Filled.Schedule, stringResource(R.string.automatic_backup))
        AppleText(
            stringResource(R.string.automatic_backup_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
            onClick = { folderPicker.launch(null) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.FolderOpen, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            AppleText(
                text = if (settings.backupFolderUri == null) stringResource(R.string.choose_backup_folder)
                else stringResource(R.string.change_backup_folder),
            )
        }

        settings.backupFolderUri?.let { uri ->
            AppleText(
                text = Uri.decode(uri.substringAfterLast(':')).ifBlank { uri },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ToggleRow(
            label = stringResource(R.string.daily_automatic_backup),
            checked = settings.autoBackup,
            onCheckedChange = viewModel::setAutoBackup,
        )

        Button(
            onClick = viewModel::backupNow,
            enabled = settings.backupFolderUri != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Save, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            AppleText(stringResource(R.string.back_up_now))
        }

        AppleText(
            text = when (val backupError = settings.lastBackupError) {
                null -> if (settings.lastBackupAt > 0L) {
                    stringResource(R.string.last_backup, Format.timestamp(settings.lastBackupAt))
                } else {
                    stringResource(R.string.no_backup_yet)
                }
                else -> stringResource(R.string.last_backup_failed, backupError)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = if (settings.lastBackupError != null) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Save a copy / restore a copy.
 *
 * This used to hand the shopkeeper a text box full of raw JSON and ask them to
 * copy it somewhere — which is a developer's debug tool wearing a feature's
 * clothes. It is two buttons and the system file picker now; the format has not
 * changed, it is simply no longer on screen.
 */
@Composable
private fun BackupCard(viewModel: SettingsViewModel) {
    val saveFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::exportTo) }

    val openFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importFrom) }

    var confirmingRestore by remember { mutableStateOf(false) }

    SectionCard {
        RowTitle(Icons.Filled.CloudUpload, stringResource(R.string.backup_recovery))
        AppleText(
            stringResource(R.string.backup_recovery_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = {
                saveFile.launch(BackupWriter.fileNameFor(System.currentTimeMillis()))
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Download, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            AppleText(
                text = stringResource(R.string.save_a_copy),
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        OutlinedButton(
            onClick = { confirmingRestore = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Filled.Restore, contentDescription = null)
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            AppleText(
                text = stringResource(R.string.restore_a_copy),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }

    // Restoring replaces everything. That is worth one tap of confirmation.
    if (confirmingRestore) {
        AlertDialog(
            onDismissRequest = { confirmingRestore = false },
            title = { AppleText(stringResource(R.string.restore_a_copy)) },
            text = { AppleText(stringResource(R.string.restore_warning_plain)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingRestore = false
                        openFile.launch(arrayOf("application/json", "text/plain"))
                    }
                ) { AppleText(stringResource(R.string.action_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRestore = false }) {
                    AppleText(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}


/** Theme colour choice: green (default), blue, red or yellow. Applies instantly everywhere. */
@androidx.compose.runtime.Composable
private fun AccentPicker(selected: com.cashmemer.core.data.AccentTheme, onSelect: (com.cashmemer.core.data.AccentTheme) -> Unit) {
    AppleText(stringResource(R.string.accent_color), style = MaterialTheme.typography.titleSmall)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        com.cashmemer.core.data.AccentTheme.entries.forEach { a ->
            val isSelected = a == selected
            val name = stringResource(
                when (a) {
                    com.cashmemer.core.data.AccentTheme.GREEN -> R.string.accent_green
                    com.cashmemer.core.data.AccentTheme.BLUE -> R.string.accent_blue
                    com.cashmemer.core.data.AccentTheme.RED -> R.string.accent_red
                    com.cashmemer.core.data.AccentTheme.YELLOW -> R.string.accent_yellow
                }
            )
            androidx.compose.foundation.layout.Box(
                Modifier
                    .size(48.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(a.swatch())
                    .border(
                        if (isSelected) 3.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        androidx.compose.foundation.shape.CircleShape,
                    )
                    .selectable(selected = isSelected, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = { onSelect(a) })
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = a.onSwatch())
            }
        }
    }
}
