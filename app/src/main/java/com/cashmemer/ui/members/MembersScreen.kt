package com.cashmemer.ui.members

import com.cashmemer.ui.components.AppleText
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cashmemer.R
import com.cashmemer.core.data.CashMemerRepository
import com.cashmemer.core.model.Member
import com.cashmemer.ui.components.DangerIconButton
import com.cashmemer.ui.components.SectionCard
import com.cashmemer.ui.components.SectionTitle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** The member's picture, or a person outline when there isn't one. */
@Composable
private fun MemberAvatar(photoUri: String?, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (photoUri == null) {
            Icon(
                Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        } else {
            AsyncImage(
                model = photoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        }
    }
}

/**
 * Copies a picked image into the app's files directory and returns the new
 * location.
 *
 * Storing the gallery uri directly looks like it works and then quietly breaks:
 * the read permission is granted to this process only, so after a reboot every
 * member photo would vanish.
 */
/**
 * Writes the directory as CSV (Name, Phone, Email, Address) and offers it to the share sheet — the
 * counterpart of the iOS "Export Members" action. Every cell is quoted, with embedded quotes doubled.
 */
private fun exportMembersCsv(context: Context, members: List<Member>) {
    fun cell(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
    val csv = (listOf("Name,Phone,Email,Address") +
        members.map { listOf(it.name, it.phone, it.email, it.address).joinToString(",") { c -> cell(c) } })
        .joinToString("\n")
    runCatching {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "CashMemer-Members.csv").apply { writeText(csv) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.export_members)))
    }
}

private fun copyMemberPhoto(context: Context, source: Uri): String? = runCatching {
    val dir = File(context.filesDir, "members").apply { mkdirs() }
    val target = File(dir, "member-${System.currentTimeMillis()}.jpg")

    context.contentResolver.openInputStream(source)?.use { input ->
        target.outputStream().use { output -> input.copyTo(output) }
    } ?: error("Could not read that image")

    Uri.fromFile(target).toString()
}.getOrNull()

class MembersViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = CashMemerRepository.get(application)

    val members: StateFlow<List<Member>> = repository.observeMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val archived: StateFlow<List<Member>> = repository.observeArchivedMembers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setArchived(member: Member, archived: Boolean) {
        viewModelScope.launch { repository.setMemberArchived(member.id, archived) }
    }

    fun save(member: Member) {
        viewModelScope.launch { repository.saveMember(member) }
    }

    fun delete(member: Member) {
        viewModelScope.launch { repository.deleteMember(member) }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MembersScreen(viewModel: MembersViewModel = viewModel()) {
    val activeMembers by viewModel.members.collectAsState()
    val archivedMembers by viewModel.archived.collectAsState()
    var editing by remember { mutableStateOf<Member?>(null) }
    var query by remember { mutableStateOf("") }
    var showArchive by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val source = if (showArchive) archivedMembers else activeMembers
    val members = remember(source, query) {
        val q = query.trim()
        if (q.isEmpty()) source
        else source.filter { m -> listOf(m.name, m.phone, m.email, m.address).any { it.contains(q, ignoreCase = true) } }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle(
                        stringResource(if (showArchive) R.string.members_archived_title else R.string.members_directory),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { exportMembersCsv(context, members) },
                        enabled = members.isNotEmpty(),
                    ) {
                        Icon(
                            Icons.Filled.FileDownload,
                            contentDescription = stringResource(R.string.export_members),
                        )
                    }
                    // Next to the download button: the archive, and back again.
                    IconButton(onClick = { showArchive = !showArchive; query = "" }) {
                        Icon(
                            if (showArchive) Icons.Filled.Person else Icons.Filled.Archive,
                            contentDescription = stringResource(if (showArchive) R.string.members_view_active else R.string.members_view_archive),
                            tint = if (showArchive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.members_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = null) }
                    },
                )
            }
            if (source.isNotEmpty()) {
                item {
                    AppleText(
                        stringResource(if (showArchive) R.string.members_swipe_hint_archived else R.string.members_swipe_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(members, key = { it.id }) { member ->
                val dismissState = androidx.compose.material3.rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) {
                            viewModel.setArchived(member, archived = !showArchive)
                            true
                        } else false
                    },
                )
                androidx.compose.material3.SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppleText(
                                    stringResource(if (showArchive) R.string.members_unarchive else R.string.members_archive),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Icon(
                                    if (showArchive) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    },
                ) {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MemberAvatar(photoUri = member.photoUri, size = 56.dp)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        ) {
                            AppleText(member.name, style = MaterialTheme.typography.titleLarge)
                            AppleText(
                                member.phone,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = { editing = member }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        DangerIconButton(
                            icon = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.delete_member),
                            onClick = { viewModel.delete(member) },
                        )
                    }
                }
                }
            }

            if (members.isEmpty()) {
                item {
                    AppleText(
                        stringResource(
                            when {
                                query.isNotBlank() -> R.string.members_no_match
                                showArchive -> R.string.members_archived_empty
                                else -> R.string.members_empty
                            },
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { editing = Member() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_member))
        }
    }

    editing?.let { member ->
        var name by remember(member.id) { mutableStateOf(member.name) }
        var phone by remember(member.id) { mutableStateOf(member.phone) }
        var email by remember(member.id) { mutableStateOf(member.email) }
        var address by remember(member.id) { mutableStateOf(member.address) }
        var photoUri by remember(member.id) { mutableStateOf(member.photoUri) }

        // The picture is copied into the app's own storage rather than stored
        // as a gallery uri, because that grant does not survive a reboot — the
        // photo would come back as a grey circle the next morning.
        val context = LocalContext.current
        val pickPhoto = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { picked ->
            picked?.let { photoUri = copyMemberPhoto(context, it) ?: photoUri }
        }

        Dialog(
            onDismissRequest = { editing = null },
            // decorFitsSystemWindows = false stops the dialog window from
            // resizing/re-centring when the keyboard appears — that resize was
            // the jump. The content handles the keyboard itself via imePadding.
            properties = DialogProperties(decorFitsSystemWindows = false),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                // Plain Dialog with a scrolling, ime-padded column instead of
                // AlertDialog. AlertDialog re-centres itself whenever the keyboard
                // insets change, which is what made the box jump up and down while
                // typing. Here the content scrolls under the keyboard and the box
                // stays put.
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppleText(
                        text = stringResource(
                            if (member.id == 0L) R.string.add_member else R.string.edit_member
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MemberAvatar(photoUri = photoUri, size = 64.dp)
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            TextButton(
                                onClick = {
                                    pickPhoto.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                                AppleText(
                                    text = stringResource(
                                        if (photoUri == null) R.string.add_photo
                                        else R.string.change_photo
                                    ),
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                            if (photoUri != null) {
                                TextButton(onClick = { photoUri = null }) {
                                    AppleText(
                                        text = stringResource(R.string.remove_photo),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { AppleText(stringResource(R.string.name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { AppleText(stringResource(R.string.phone)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { AppleText(stringResource(R.string.email)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { AppleText(stringResource(R.string.address)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { editing = null }) {
                            AppleText(stringResource(R.string.action_cancel))
                        }
                        TextButton(
                            onClick = {
                                viewModel.save(
                                    member.copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        email = email.trim(),
                                        address = address.trim(),
                                        photoUri = photoUri,
                                    )
                                )
                                editing = null
                            },
                            enabled = name.isNotBlank(),
                        ) { AppleText(stringResource(R.string.action_save)) }
                    }
                }
            }
        }
    }
}
