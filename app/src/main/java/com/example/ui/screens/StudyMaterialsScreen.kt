package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.PdfSection
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.BackendCallException
import com.example.data.remote.BackendErrorReason
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun StudyMaterialsScreen(
    courseId: String,
    lessonIndex: Int,
    courses: List<Course>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val course = courses.firstOrNull { it.id == courseId }

    if (course == null || lessonIndex !in course.lessons.indices) {
        val unavailableTitle = if (course == null) "Course Unavailable" else "Study Material Unavailable"
        val unavailableBody = if (course == null) {
            "Course not found or unavailable."
        } else {
            "Study materials not found."
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            BrandCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .testTag("study_materials_unavailable_card")
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = unavailableTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = unavailableBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryYellowButton(
                    text = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("study_materials_unavailable_back_button")
                )
            }
        }
        return
    }

    val lesson = course.lessons[lessonIndex]
    val pdf = lesson.pdfMaterial
    val pdfStoragePath = lesson.pdfStoragePath?.takeIf { it.isNotBlank() }
    var showNotesModal by remember { mutableStateOf(false) }

    var downloadNonce by remember(lesson.id, pdfStoragePath) { mutableIntStateOf(0) }
    var isDownloadingPdf by remember(lesson.id, pdfStoragePath) { mutableStateOf(false) }
    var downloadedPdfFile by remember(lesson.id, pdfStoragePath) { mutableStateOf<File?>(null) }
    var isOfflineError by remember(lesson.id, pdfStoragePath) { mutableStateOf(false) }
    var pdfDownloadError by remember(lesson.id, pdfStoragePath) { mutableStateOf<String?>(null) }
    val isCachedOffline = remember(lesson.id, pdfStoragePath, downloadedPdfFile) {
        pdfStoragePath != null &&
            (downloadedPdfFile != null || AuthenticatedMediaLoader.canResolvePdfOffline(context, pdfStoragePath))
    }

    LaunchedEffect(pdfStoragePath, downloadNonce) {
        if (pdfStoragePath == null) {
            downloadedPdfFile = null
            isDownloadingPdf = false
            isOfflineError = false
            pdfDownloadError = null
            return@LaunchedEffect
        }
        val availableOffline = AuthenticatedMediaLoader.canResolvePdfOffline(context, pdfStoragePath)
        if (!availableOffline && !AuthenticatedMediaLoader.hasActiveInternetConnection(context)) {
            downloadedPdfFile = null
            isDownloadingPdf = false
            isOfflineError = true
            pdfDownloadError = "You are offline. Connect to the internet to load PDF notes."
            return@LaunchedEffect
        }
        isDownloadingPdf = true
        isOfflineError = false
        pdfDownloadError = null
        val res = AuthenticatedMediaLoader.downloadPdfToCache(
            context = context,
            storagePath = pdfStoragePath,
            forceRefresh = downloadNonce > 0
        )
        res.onSuccess { file ->
            downloadedPdfFile = file
            isDownloadingPdf = false
        }.onFailure { err ->
            downloadedPdfFile = null
            isDownloadingPdf = false
            val reason = (err as? BackendCallException)?.reason
            isOfflineError = reason == BackendErrorReason.UNAVAILABLE ||
                !AuthenticatedMediaLoader.hasActiveInternetConnection(context)
            pdfDownloadError = if (isOfflineError) {
                "You are offline. Connect to the internet and tap Retry."
            } else {
                err.message ?: "Unable to download PDF study notes."
            }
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            modifier = Modifier.testTag("study_materials_back_button")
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
                        text = "Study Notes (PDF)",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    if (isCachedOffline && downloadedPdfFile != null) {
                        StatusPill(
                            text = "Offline Ready",
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer
                        )
                    }
                }
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    if (pdf == null && pdfStoragePath == null) {
                        Text(
                            text = "No PDF attached",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No guide uploaded for \"${lesson.title}\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        PrimaryYellowButton(
                            text = "Back",
                            fullWidth = false,
                            onClick = onBack,
                            modifier = Modifier.testTag("study_materials_empty_back_button")
                        )
                    } else {
                        val displayTitle = pdf?.title ?: "${lesson.title} — Study Guide"
                        val fileName = pdf?.fileName?.ifBlank { null }
                            ?: pdfStoragePath?.substringAfterLast('/')
                            ?: "study_guide.pdf"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = "PDF Document",
                                        tint = colors.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${lesson.subjectName} • $fileName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        if (pdf?.sections?.isNotEmpty() == true) {
                            Spacer(modifier = Modifier.height(14.dp))
                            PrimaryYellowButton(
                                text = "Study Notes",
                                fullWidth = false,
                                onClick = { showNotesModal = true },
                                icon = Icons.Rounded.Description,
                                modifier = Modifier.testTag("view_study_notes_button")
                            )
                        }
                    }
                }
            }

            if (pdfStoragePath != null) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pdf_document_viewer_card")
                    ) {
                        when {
                            isDownloadingPdf -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = colors.primary)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Loading PDF...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            pdfDownloadError != null -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp)
                                        .testTag(if (isOfflineError) "pdf_offline_state" else "pdf_error_state"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = if (isOfflineError) Icons.Rounded.WifiOff else Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = colors.error,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = pdfDownloadError ?: "Failed to load PDF.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    PrimaryYellowButton(
                                        text = "Retry",
                                        icon = Icons.Rounded.Refresh,
                                        fullWidth = false,
                                        onClick = { downloadNonce++ },
                                        modifier = Modifier.testTag("pdf_retry_download_button")
                                    )
                                }
                            }

                            downloadedPdfFile != null -> {
                                InAppPdfViewer(
                                    file = downloadedPdfFile!!,
                                    fallbackSections = pdf?.sections.orEmpty()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotesModal && pdf != null) {
        AlertDialog(
            onDismissRequest = { showNotesModal = false },
            containerColor = colors.surface,
            title = {
                Column {
                    Text(pdf.title, style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                    Text(
                        lesson.subjectName,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pdf.sections.forEach { section ->
                        Column {
                            Text(
                                text = section.heading,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            section.bullets.forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showNotesModal = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
internal fun InAppPdfViewer(
    file: File,
    fallbackSections: List<PdfSection> = emptyList()
) {
    val colors = MaterialTheme.colorScheme
    var currentPageIndex by remember(file.absolutePath) { mutableIntStateOf(0) }
    var totalPages by remember(file.absolutePath) { mutableIntStateOf(0) }
    var renderedBitmap by remember(file.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
    var pageAspectRatio by remember(file.absolutePath) { mutableStateOf(0.707f) }
    var renderError by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var isRendering by remember(file.absolutePath) { mutableStateOf(true) }

    var rendererHolder by remember(file.absolutePath) {
        mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null)
    }

    DisposableEffect(file.absolutePath) {
        val opened = runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            pfd to renderer
        }.onFailure { err ->
            renderError = err.message ?: "Unable to open PDF document."
            isRendering = false
        }.getOrNull()

        if (opened != null) {
            rendererHolder = opened
            totalPages = opened.second.pageCount
        }

        onDispose {
            runCatching { opened?.second?.close() }
            runCatching { opened?.first?.close() }
            rendererHolder = null
        }
    }

    LaunchedEffect(rendererHolder, currentPageIndex) {
        val renderer = rendererHolder?.second ?: return@LaunchedEffect
        if (renderer.pageCount <= 0) {
            renderError = "This PDF document has no pages."
            isRendering = false
            return@LaunchedEffect
        }
        val safePage = currentPageIndex.coerceIn(0, renderer.pageCount - 1)
        isRendering = true
        renderError = null
        val result = withContext(Dispatchers.IO) {
            runCatching {
                renderer.openPage(safePage).use { page ->
                    val targetWidth = 1440
                    val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                    val targetHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(
                        targetWidth,
                        targetHeight,
                        Bitmap.Config.ARGB_8888
                    )
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    Triple(
                        bitmap.asImageBitmap(),
                        page.width.toFloat() / page.height.coerceAtLeast(1),
                        renderer.pageCount
                    )
                }
            }
        }
        result.onSuccess { (bmp, ratio, count) ->
            renderedBitmap = bmp
            pageAspectRatio = ratio.coerceIn(0.45f, 1.8f)
            totalPages = count
            isRendering = false
        }.onFailure { err ->
            renderError = err.message ?: "Failed to render PDF page."
            isRendering = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (totalPages > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "Page ${currentPageIndex + 1} of $totalPages",
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer
                )
            }
        }

        if (renderError != null) {
            if (fallbackSections.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_fallback_notes_surface")
                ) {
                    fallbackSections.forEach { section ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.background,
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = section.heading,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                section.bullets.forEach { bullet ->
                                    Text(
                                        text = "• $bullet",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = renderError ?: "PDF rendering error.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.background,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(pageAspectRatio)
                    .testTag("pdf_rendered_page_surface")
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = renderedBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "PDF page ${currentPageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (isRendering) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                }
            }
        }

        if (totalPages > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { if (currentPageIndex > 0) currentPageIndex-- },
                    enabled = currentPageIndex > 0 && !isRendering,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pdf_prev_page_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Previous")
                }

                Button(
                    onClick = { if (currentPageIndex < totalPages - 1) currentPageIndex++ },
                    enabled = currentPageIndex < totalPages - 1 && !isRendering,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pdf_next_page_button")
                ) {
                    Text("Next", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
