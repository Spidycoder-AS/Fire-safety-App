package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CertificateItem
import com.example.data.model.LiveClassItem
import com.example.data.model.PersonalNote
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatAttemptDateTime

@Composable
fun LiveClassesScreen(
    liveClasses: List<LiveClassItem>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("live_classes_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Live Classes",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        if (liveClasses.isNotEmpty()) {
                            Text(
                                text = "${liveClasses.size} scheduled",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (liveClasses.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_classes_empty_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "No Live Classes",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Scheduled sessions appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(liveClasses, key = { it.id }) { session ->
                    val safeMeetingUrl = session.meetingUrl.trim().takeIf {
                        it.startsWith("https://", ignoreCase = true) ||
                            it.startsWith("http://", ignoreCase = true)
                    }

                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "${session.durationMinutes} min",
                                containerColor = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                                icon = Icons.Rounded.Schedule
                            )
                            if (session.instructorName.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = session.instructorName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (session.scheduledAtMillis > 0L) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.EventAvailable,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formatAttemptDateTime(session.scheduledAtMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        if (safeMeetingUrl != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            PrimaryYellowButton(
                                text = "Join Class",
                                icon = Icons.Rounded.Videocam,
                                fullWidth = false,
                                onClick = { runCatching { uriHandler.openUri(safeMeetingUrl) } },
                                modifier = Modifier.testTag("join_live_class_${session.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CertificatesScreen(
    certificates: List<CertificateItem>,
    onBack: () -> Unit,
    isGuestMode: Boolean = false,
    onSignInClick: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current

    var activeCertificate by remember { mutableStateOf<CertificateItem?>(null) }
    var certLoadNonce by remember { mutableStateOf(0) }
    var isLoadingCertPdf by remember { mutableStateOf(false) }
    var certPdfFile by remember { mutableStateOf<java.io.File?>(null) }
    var certPdfError by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(isGuestMode, activeCertificate?.id, certLoadNonce) {
        val cert = activeCertificate
        if (isGuestMode || cert == null || cert.storagePath.isBlank()) {
            certPdfFile = null
            isLoadingCertPdf = false
            certPdfError = null
            return@LaunchedEffect
        }
        isLoadingCertPdf = true
        certPdfError = null
        val res = com.example.data.remote.AuthenticatedMediaLoader.downloadCertificatePdfToCache(
            context = context,
            storagePath = cert.storagePath,
            forceRefresh = certLoadNonce > 0
        )
        res.onSuccess { file ->
            certPdfFile = file
            isLoadingCertPdf = false
        }.onFailure { err ->
            certPdfFile = null
            isLoadingCertPdf = false
            certPdfError = err.message ?: "Unable to load certificate PDF."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("certificates_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Certificates",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                }
            }

            if (isGuestMode) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("certificates_guest_restricted_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Student Account Required",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sign in with a verified student account to access institute certificates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            PrimaryYellowButton(
                                text = "Sign In",
                                fullWidth = false,
                                onClick = onSignInClick,
                                modifier = Modifier.testTag("certificates_guest_sign_in_button")
                            )
                        }
                    }
                }
            } else if (certificates.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("certificates_empty_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = colors.secondaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = colors.onSecondaryContainer,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "No certificates yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Earned certificates appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(certificates, key = { it.id }) { cert ->
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (cert.revoked) "Revoked" else "Verified",
                                containerColor = if (cert.revoked) colors.errorContainer else colors.tertiaryContainer,
                                contentColor = if (cert.revoked) colors.error else colors.onTertiaryContainer
                            )
                            Text(
                                text = cert.certificateNumber,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = cert.courseTitle.ifBlank { "Fire & Safety Certificate" },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        if (cert.issuedAtMillis > 0L) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Issued: ${formatAttemptDateTime(cert.issuedAtMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (!cert.revoked && cert.storagePath.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            PrimaryYellowButton(
                                text = "View PDF",
                                icon = Icons.Rounded.WorkspacePremium,
                                fullWidth = false,
                                onClick = {
                                    certLoadNonce = 0
                                    activeCertificate = cert
                                },
                                modifier = Modifier.testTag("view_certificate_${cert.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedCert = activeCertificate
    if (selectedCert != null) {
        AlertDialog(
            onDismissRequest = { activeCertificate = null },
            containerColor = colors.surface,
            title = {
                Column {
                    Text(
                        text = selectedCert.courseTitle.ifBlank { "Course Certificate" },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedCert.certificateNumber,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            text = {
                when {
                    isLoadingCertPdf -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary
                            )
                            Text(
                                text = "Loading PDF...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    certPdfError != null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = certPdfError ?: "Unable to open certificate PDF.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                            PrimaryYellowButton(
                                text = "Retry",
                                onClick = { certLoadNonce++ },
                                modifier = Modifier.testTag("retry_certificate_pdf_button")
                            )
                        }
                    }
                    certPdfFile != null -> {
                        InAppPdfViewer(file = certPdfFile!!)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeCertificate = null }) {
                    Text("Close", color = colors.primary)
                }
            }
        )
    }
}

@Composable
fun PersonalNotesScreen(
    notes: List<PersonalNote>,
    onSaveNote: (title: String, content: String, onDone: (Boolean) -> Unit) -> Unit,
    onDeleteNote: (String) -> Unit,
    onBack: () -> Unit,
    isGuestMode: Boolean = false,
    onSignInClick: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    var showCreateDialog by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("notes_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = colors.onSurface
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Personal Notes",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onBackground
                            )
                            if (notes.isNotEmpty()) {
                                Text(
                                    text = "${notes.size} saved",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (!isGuestMode) {
                        Surface(
                            shape = CircleShape,
                            color = colors.secondary
                        ) {
                            IconButton(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.testTag("add_note_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add Note",
                                    tint = colors.onSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (isGuestMode) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_guest_restricted_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Student Account Required",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sign in with a student account to create and sync personal notes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            PrimaryYellowButton(
                                text = "Sign In",
                                fullWidth = false,
                                onClick = onSignInClick,
                                modifier = Modifier.testTag("notes_guest_sign_in_button")
                            )
                        }
                    }
                }
            } else if (notes.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notes_empty_card")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "No notes yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Save formulas, checklists, or reminders.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        PrimaryYellowButton(
                            text = "Add Note",
                            icon = Icons.Rounded.Add,
                            fullWidth = false,
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("create_first_note_button")
                        )
                    }
                }
            } else {
                items(notes, key = { it.id }) { note ->
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteNote(note.id) },
                                modifier = Modifier.testTag("delete_note_${note.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete note",
                                    tint = colors.error
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = colors.surface,
            title = { Text("New Note", color = colors.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(120) },
                        label = { Text("Title") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it.take(2000) },
                        label = { Text("Notes") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    enabled = draftTitle.trim().isNotEmpty() && draftContent.trim().isNotEmpty(),
                    onClick = {
                        onSaveNote(draftTitle.trim(), draftContent.trim()) { ok ->
                            if (ok) {
                                draftTitle = ""
                                draftContent = ""
                                showCreateDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = colors.onSecondary
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
