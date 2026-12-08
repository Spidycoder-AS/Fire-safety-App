package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AttemptAnswerRecord
import com.example.data.model.AttemptStatus
import com.example.data.model.Course
import com.example.data.model.MockTest
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.example.ui.components.BrandCard
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMarksLabel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun MockTestHubScreen(
    inProgressAttempts: List<TestAttemptWithAnswers>,
    completedAttempts: List<TestAttemptWithAnswers>,
    tests: List<MockTest>,
    courses: List<Course> = emptyList(),
    isLoading: Boolean = false,
    isStartingTest: Boolean = false,
    onRefresh: () -> Unit = {},
    onStartNewTest: (String) -> Unit,
    onResumeAttempt: (attemptId: String, testId: String) -> Unit,
    onOpenHistory: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val courseTitleById = remember(courses) { courses.associate { it.id to it.title } }
    var showRulesDialog by remember { mutableStateOf(false) }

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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mock Tests",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showRulesDialog = true },
                            modifier = Modifier.testTag("mock_tests_rules_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Test rules and modes",
                                tint = colors.primary
                            )
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("mock_tests_refresh_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh mock tests",
                                    tint = colors.primary
                                )
                            }
                        }
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("mock_tests_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Assessment,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("History", color = colors.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (tests.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mock_tests_empty_state")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.primaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_exam_filled),
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (!isLoading) {
                            StatusPill(
                                text = "Coming Soon • Stay Prepared",
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = if (isLoading) "Loading Tests..." else "Mock Exams Coming Soon",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isLoading) {
                                "Preparing your fire & safety practice exams..."
                            } else {
                                "New practice exams are being prepared for you. Keep mastering lessons to stay exam-ready!"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        if (!isLoading) {
                            Spacer(modifier = Modifier.height(14.dp))
                            PrimaryYellowButton(
                                text = "Refresh",
                                icon = Icons.Rounded.Refresh,
                                fullWidth = false,
                                onClick = onRefresh,
                                modifier = Modifier.testTag("mock_tests_empty_refresh_button")
                            )
                        }
                    }
                }
            } else {
                items(tests, key = { it.id }) { test ->
                    val ongoing = inProgressAttempts.firstOrNull {
                        it.testId == test.id &&
                            (it.deadlineAtMillis == 0L || it.deadlineAtMillis > System.currentTimeMillis())
                    }
                    val bestScore = completedAttempts
                        .filter { it.testId == test.id }
                        .maxOfOrNull { it.scorePercent }
                    val qCount = test.resolvedQuestionCount
                    val passingPercent = if (qCount > 0) {
                        ((test.passingScore * 100.0) / qCount).roundToInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    val subjectLabel = test.courseId?.let { courseTitleById[it] }
                    val isExamMode = test.mode == TestMode.EXAM
                    val hasQuestions = qCount > 0

                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.primaryContainer,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_exam_filled),
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = test.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!subjectLabel.isNullOrBlank()) {
                                    Text(
                                        text = subjectLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.primary
                                    )
                                }
                            }
                            if (bestScore != null && qCount > 0) {
                                StatusPill(
                                    text = "Best $bestScore%",
                                    containerColor = if (bestScore >= passingPercent) colors.tertiaryContainer else colors.secondaryContainer,
                                    contentColor = if (bestScore >= passingPercent) colors.onTertiaryContainer else colors.onSecondaryContainer
                                )
                            }
                        }

                        if (test.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = test.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = test.mode.label,
                                containerColor = if (isExamMode) colors.secondaryContainer else colors.primaryContainer,
                                contentColor = if (isExamMode) colors.onSecondaryContainer else colors.onPrimaryContainer,
                                icon = if (isExamMode) Icons.Rounded.Lock else Icons.Rounded.Edit
                            )
                            TestMetaIconLabel(
                                icon = Icons.Rounded.HelpOutline,
                                text = "$qCount Qs"
                            )
                            TestMetaIconLabel(
                                icon = Icons.Rounded.Schedule,
                                text = "${test.estimatedMinutes}m"
                            )
                            if (qCount > 0) {
                                TestMetaIconLabel(
                                    icon = Icons.Rounded.CheckCircle,
                                    text = "Pass ${test.passingScore}/$qCount"
                                )
                            }
                        }

                        if (test.negativeMarking > 0.0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusPill(
                                text = "Negative -${formatMarksLabel(test.negativeMarking)}",
                                containerColor = colors.errorContainer,
                                contentColor = colors.error,
                                modifier = Modifier.testTag("test_negative_marking_${test.id}")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (!hasQuestions) {
                            PrimaryYellowButton(
                                text = "No Questions",
                                onClick = {},
                                enabled = false,
                                fullWidth = false,
                                modifier = Modifier.testTag("test_awaiting_questions_${test.id}")
                            )
                        } else if (ongoing != null) {
                            val ongoingExam = ongoing.testMode == TestMode.EXAM
                            val progressCount = if (ongoingExam) {
                                ongoing.answers.count { it.isLocked }
                            } else {
                                ongoing.answers.count { it.selectedOptionIndex != null }
                            }
                            PrimaryYellowButton(
                                text = if (isStartingTest) {
                                    "Opening..."
                                } else {
                                    "Resume ($progressCount/${ongoing.totalQuestions})"
                                },
                                enabled = !isStartingTest,
                                fullWidth = false,
                                onClick = { onResumeAttempt(ongoing.attemptId, test.id) },
                                icon = Icons.Rounded.PlayArrow,
                                modifier = Modifier.testTag("resume_test_button_${test.id}")
                            )
                        } else {
                            PrimaryYellowButton(
                                text = if (isStartingTest) "Starting..." else "Start Test",
                                onClick = { onStartNewTest(test.id) },
                                enabled = !isStartingTest,
                                fullWidth = false,
                                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                                modifier = Modifier.testTag("start_test_button_${test.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = colors.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = colors.primary
                )
            },
            title = {
                Text(
                    text = "Test Rules",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Practice Mode: Change answers until you submit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = "Exam Mode: Confirmed answers lock immediately. Timer and grading are server-enforced.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("Got it", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun TestMetaIconLabel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun MockExamPlayerScreen(
    attempt: TestAttemptWithAnswers?,
    tests: List<MockTest>,
    isSubmitting: Boolean = false,
    examError: String? = null,
    onDismissExamError: () -> Unit = {},
    onSelectOption: (attemptId: String, questionIndex: Int, optionIndex: Int) -> Unit,
    onConfirmAndLock: (attemptId: String, questionIndex: Int) -> Unit,
    onNavigateQuestion: (attemptId: String, questionIndex: Int) -> Unit,
    onSubmitTest: (attemptId: String) -> Unit,
    onBackToHub: () -> Unit
) {
    BackHandler(onBack = onBackToHub)

    val colors = MaterialTheme.colorScheme

    if (attempt == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Loading test...",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant
            )
        }
        return
    }

    val test = tests.firstOrNull { it.id == attempt.testId }
    val questions = remember(attempt.attemptId, attempt.questions, test?.questions) {
        attempt.questions.ifEmpty { test?.questions.orEmpty() }.sortedBy { it.index }
    }

    if (questions.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            BrandCard(modifier = Modifier.widthIn(max = 420.dp)) {
                Text(
                    text = "Questions Unavailable",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Questions could not load. Reconnect and resume from Mock Tests.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryYellowButton(
                    text = "Back",
                    onClick = onBackToHub,
                    modifier = Modifier.testTag("exam_error_back_button")
                )
            }
        }
        return
    }

    val isReadOnlyAttempt = attempt.status == AttemptStatus.COMPLETED
    val isExamMode = attempt.testMode == TestMode.EXAM
    val currentIndex = attempt.currentQuestionIndex.coerceIn(0, questions.lastIndex)
    val question = questions[currentIndex]
    val answerMap: Map<Int, AttemptAnswerRecord> = attempt.answers.associateBy { it.questionIndex }
    val currentAnswer = answerMap[currentIndex]
    val isLocked = isReadOnlyAttempt || (isExamMode && currentAnswer?.isLocked == true)
    val selectedOption = currentAnswer?.selectedOptionIndex

    var showLockDialog by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var hasAutoSubmitted by remember(attempt.attemptId) { mutableStateOf(false) }

    val fallbackDurationSeconds = ((test?.estimatedMinutes ?: 15) * 60).coerceAtLeast(60)
    val deadlineMillis = remember(attempt.attemptId, attempt.deadlineAtMillis, attempt.startedAtMillis, fallbackDurationSeconds) {
        if (attempt.deadlineAtMillis > 0L) {
            attempt.deadlineAtMillis
        } else {
            attempt.startedAtMillis + fallbackDurationSeconds * 1_000L
        }
    }
    val maxSeconds = remember(attempt.attemptId, deadlineMillis, attempt.startedAtMillis) {
        ((deadlineMillis - attempt.startedAtMillis) / 1_000L).toInt().coerceAtLeast(1)
    }

    var remainingSeconds by remember(attempt.attemptId, deadlineMillis) {
        val initialRemaining = ((deadlineMillis - System.currentTimeMillis()) / 1_000L)
            .toInt()
            .coerceIn(0, maxSeconds)
        mutableIntStateOf(initialRemaining)
    }

    LaunchedEffect(attempt.attemptId, deadlineMillis, isReadOnlyAttempt) {
        if (isReadOnlyAttempt) return@LaunchedEffect
        while (true) {
            val nextRemaining = ((deadlineMillis - System.currentTimeMillis()) / 1_000L)
                .toInt()
                .coerceIn(0, maxSeconds)
            remainingSeconds = nextRemaining
            if (nextRemaining <= 0) {
                if (!hasAutoSubmitted && !isSubmitting) {
                    hasAutoSubmitted = true
                    showLockDialog = false
                    showSubmitDialog = false
                    onSubmitTest(attempt.attemptId)
                }
                break
            }
            delay(1_000L)
        }
    }

    val timerText = remember(remainingSeconds) {
        val mins = remainingSeconds / 60
        val secs = remainingSeconds % 60
        String.format("%02d:%02d", mins, secs)
    }
    val lowTime = remainingSeconds <= 120

    val lockedTotal = attempt.answers.count { it.isLocked }
    val selectedTotal = attempt.answers.count { it.selectedOptionIndex != null }
    val draftUnconfirmedTotal = if (isExamMode) {
        attempt.answers.count { !it.isLocked && it.selectedOptionIndex != null }
    } else {
        0
    }
    val submittedAnsweredTotal = if (isExamMode) lockedTotal else selectedTotal
    val unansweredTotal = (attempt.totalQuestions - submittedAnsweredTotal).coerceAtLeast(0)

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
            if (!examError.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.errorContainer,
                        border = BorderStroke(1.dp, colors.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = examError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onErrorContainer
                                )
                            }
                            TextButton(onClick = onDismissExamError) {
                                Text("Dismiss", color = colors.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.outline)
                            ) {
                                IconButton(
                                    onClick = onBackToHub,
                                    modifier = Modifier.testTag("exam_back_button")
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
                                    text = "Question ${currentIndex + 1} of ${questions.size}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = attempt.testMode.label,
                                        containerColor = if (isExamMode) colors.secondaryContainer else colors.primaryContainer,
                                        contentColor = if (isExamMode) colors.onSecondaryContainer else colors.onPrimaryContainer,
                                        icon = if (isExamMode) Icons.Rounded.Lock else Icons.Rounded.School,
                                        modifier = Modifier.testTag("test_mode_badge")
                                    )
                                    StatusPill(
                                        text = timerText,
                                        containerColor = if (lowTime) colors.errorContainer else colors.surface,
                                        contentColor = if (lowTime) colors.error else colors.primary,
                                        icon = Icons.Rounded.Schedule,
                                        modifier = Modifier.testTag("exam_countdown_timer")
                                    )
                                }
                            }
                        }

                        if (!isReadOnlyAttempt) {
                            Button(
                                onClick = { showSubmitDialog = true },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("top_submit_test_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.secondary,
                                    contentColor = colors.onSecondary
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                            ) {
                                Text(
                                    text = if (isSubmitting) "Submitting..." else "Submit Test",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { submittedAnsweredTotal.toFloat() / attempt.totalQuestions.coerceAtLeast(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (isExamMode) colors.tertiary else colors.primary,
                        trackColor = colors.surface
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(questions.indices.toList()) { qIdx ->
                            val ans = answerMap[qIdx]
                            val qLocked = isReadOnlyAttempt || (isExamMode && ans?.isLocked == true)
                            val qSelected = ans?.selectedOptionIndex != null
                            val isCurrent = qIdx == currentIndex
                            val qStatusText = when {
                                qLocked -> "Locked"
                                qSelected -> "Answered"
                                else -> "Not Answered"
                            }
                            val bg = when {
                                qLocked -> colors.tertiaryContainer
                                qSelected -> colors.primaryContainer
                                else -> colors.surface
                            }
                            val border = when {
                                isCurrent -> colors.primary
                                qLocked -> colors.tertiary
                                else -> colors.outline
                            }
                            Surface(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onNavigateQuestion(attempt.attemptId, qIdx) }
                                    .semantics {
                                        contentDescription = "Question ${qIdx + 1}, $qStatusText" +
                                            if (isCurrent) ", Current" else ""
                                    }
                                    .testTag("question_nav_pill_$qIdx"),
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = BorderStroke(if (isCurrent) 2.5.dp else 1.dp, border)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "${qIdx + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                qLocked -> colors.onTertiaryContainer
                                                qSelected -> colors.onPrimaryContainer
                                                else -> colors.onSurface
                                            }
                                        )
                                        if (qLocked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = colors.onTertiaryContainer,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuestionLegendItem(
                            dotColor = colors.surface,
                            borderColor = colors.outline,
                            label = "Not Answered"
                        )
                        QuestionLegendItem(
                            dotColor = colors.primaryContainer,
                            borderColor = colors.primary,
                            label = "Answered"
                        )
                        if (isExamMode || isReadOnlyAttempt) {
                            QuestionLegendItem(
                                dotColor = colors.tertiaryContainer,
                                borderColor = colors.tertiary,
                                label = "Locked"
                            )
                        }
                    }
                }
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = question.topic,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        )
                        when {
                            isLocked -> {
                                StatusPill(
                                    text = stringResource(R.string.answer_locked_label),
                                    containerColor = colors.tertiaryContainer,
                                    contentColor = colors.onTertiaryContainer,
                                    icon = Icons.Rounded.Lock,
                                    modifier = Modifier.testTag("answer_locked_indicator")
                                )
                            }
                            selectedOption != null -> {
                                StatusPill(
                                    text = "Answered",
                                    containerColor = colors.primaryContainer,
                                    contentColor = colors.onPrimaryContainer,
                                    icon = Icons.Rounded.CheckCircle,
                                    modifier = Modifier.testTag("question_status_pill")
                                )
                            }
                            else -> {
                                StatusPill(
                                    text = "Not Answered",
                                    containerColor = colors.background,
                                    contentColor = colors.onSurfaceVariant,
                                    modifier = Modifier.testTag("question_status_pill")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val negativeMarking = test?.negativeMarking ?: 0.0
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            StatusPill(
                                text = "${question.marks} ${if (question.marks == 1) "Mark" else "Marks"}",
                                containerColor = colors.background,
                                contentColor = colors.onSurfaceVariant,
                                modifier = Modifier.testTag("question_marks_pill")
                            )
                        }
                        if (negativeMarking > 0.0) {
                            item {
                                StatusPill(
                                    text = "Negative -${formatMarksLabel(negativeMarking)} per wrong",
                                    containerColor = colors.errorContainer,
                                    contentColor = colors.error,
                                    modifier = Modifier.testTag("exam_negative_marking_pill")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = question.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val optionLetters = listOf("A", "B", "C", "D")
                    question.options.forEachIndexed { optIndex, optionText ->
                        val isSelected = selectedOption == optIndex
                        val bgColor = when {
                            isLocked && isSelected -> colors.tertiaryContainer
                            isSelected -> colors.primaryContainer
                            isLocked -> colors.background.copy(alpha = 0.6f)
                            else -> colors.surface
                        }
                        val borderColor = when {
                            isLocked && isSelected -> colors.tertiary
                            isSelected -> colors.primary
                            else -> colors.outline
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isLocked) {
                                    onSelectOption(attempt.attemptId, currentIndex, optIndex)
                                }
                                .testTag("option_choice_$optIndex"),
                            shape = RoundedCornerShape(14.dp),
                            color = bgColor,
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        isLocked && isSelected -> colors.tertiary
                                        isSelected -> colors.primary
                                        else -> colors.background
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = optionLetters.getOrElse(optIndex) { "${optIndex + 1}" },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) colors.onPrimary else colors.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = optionText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isLocked && !isSelected) colors.onSurfaceVariant else colors.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isLocked && isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked choice",
                                        tint = colors.onTertiaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isExamMode) {
                        Spacer(modifier = Modifier.height(14.dp))
                        PrimaryYellowButton(
                            text = if (isLocked) stringResource(R.string.answer_locked_label) else stringResource(R.string.lock_confirm_action),
                            onClick = { showLockDialog = true },
                            enabled = !isLocked && selectedOption != null,
                            icon = Icons.Rounded.Lock,
                            modifier = Modifier.testTag("confirm_answer_button")
                        )
                    } else if (!isReadOnlyAttempt) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Practice Mode: change answers until submit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.testTag("practice_mode_hint")
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (currentIndex > 0) {
                                onNavigateQuestion(attempt.attemptId, currentIndex - 1)
                            }
                        },
                        enabled = currentIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("previous_question_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurface
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Previous")
                    }

                    if (currentIndex < questions.lastIndex) {
                        Button(
                            onClick = {
                                onNavigateQuestion(attempt.attemptId, currentIndex + 1)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("next_question_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Text("Next", fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Button(
                            onClick = { showSubmitDialog = true },
                            enabled = !isReadOnlyAttempt && !isSubmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("bottom_submit_test_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.secondary,
                                contentColor = colors.onSecondary
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                        ) {
                            Text(
                                text = if (isSubmitting) "Submitting..." else "Submit Test",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLockDialog) {
        AlertDialog(
            onDismissRequest = { showLockDialog = false },
            containerColor = colors.surface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.lock_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.lock_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showLockDialog = false },
                    modifier = Modifier.testTag("lock_dialog_go_back_button")
                ) {
                    Text(stringResource(R.string.lock_go_back), color = colors.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLockDialog = false
                        onConfirmAndLock(attempt.attemptId, currentIndex)
                    },
                    modifier = Modifier.testTag("lock_dialog_confirm_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = colors.onSecondary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.lock_confirm_action),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (showSubmitDialog) {
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            containerColor = colors.surface,
            title = {
                Text("Submit Test?", style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.background,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isExamMode) {
                                    "Answered & Locked: $lockedTotal of ${attempt.totalQuestions}"
                                } else {
                                    "Answered: $submittedAnsweredTotal of ${attempt.totalQuestions}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Unanswered: $unansweredTotal",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    if (isExamMode && draftUnconfirmedTotal > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.secondaryContainer
                        ) {
                            Text(
                                text = "$draftUnconfirmedTotal selected answer(s) are not locked and will count as unanswered.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Text(
                        text = "Answers lock and are graded after submission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubmitDialog = false },
                    modifier = Modifier.testTag("submit_dialog_cancel_button")
                ) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitDialog = false
                        onSubmitTest(attempt.attemptId)
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("submit_dialog_confirm_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = colors.onSecondary
                    )
                ) {
                    Text(
                        text = if (isSubmitting) "Submitting..." else "Submit Test",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }
}

@Composable
private fun QuestionLegendItem(
    dotColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = dotColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(10.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
