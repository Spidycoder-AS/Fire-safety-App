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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GradedQuestionFeedback
import com.example.data.model.MockQuestion
import com.example.data.model.MockTest
import com.example.data.model.StudentAccount
import com.example.data.model.TestAttemptWithAnswers
import com.example.data.model.TestMode
import com.example.ui.components.BrandCard
import com.example.ui.components.CircularProgressGauge
import com.example.ui.components.PrimaryYellowButton
import com.example.ui.components.SecondaryOutlineButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatAttemptDateTime
import com.example.ui.components.formatMarksLabel
import kotlin.math.roundToInt

private enum class ReviewFilter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    INCORRECT("Incorrect"),
    UNANSWERED("Unanswered")
}

private data class ReviewDisplayItem(
    val questionIndex: Int,
    val topic: String,
    val prompt: String,
    val options: List<String>,
    val feedback: GradedQuestionFeedback
)

@Composable
fun ResultsHistoryScreen(
    completedAttempts: List<TestAttemptWithAnswers>,
    onBack: () -> Unit,
    onOpenAttemptDetail: (String) -> Unit,
    onTakeMockTest: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    val sortedAttempts = remember(completedAttempts) {
        completedAttempts.sortedByDescending { it.submittedAtMillis ?: it.startedAtMillis }
    }
    val totalAttempts = sortedAttempts.size
    val passedCount = sortedAttempts.count { it.passed }
    val failedCount = sortedAttempts.count { !it.passed }
    val averageScorePercent = remember(sortedAttempts) {
        if (sortedAttempts.isEmpty()) 0
        else (sortedAttempts.sumOf { it.scorePercent }.toDouble() / sortedAttempts.size).roundToInt().coerceIn(0, 100)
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
                            modifier = Modifier.testTag("results_history_back_button")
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
                        text = "My Results",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onBackground
                    )
                }
            }

            if (sortedAttempts.isEmpty()) {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_results_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Assessment,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.empty_results_message),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            PrimaryYellowButton(
                                text = "Take Test",
                                fullWidth = false,
                                onClick = onTakeMockTest,
                                modifier = Modifier.testTag("empty_results_take_test_button")
                            )
                        }
                    }
                }
            } else {
                item {
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("results_summary_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressGauge(
                                progressFraction = averageScorePercent / 100f,
                                centerLabel = "$averageScorePercent%",
                                caption = "Average",
                                activeColor = colors.primary,
                                trackColor = colors.background,
                                size = 86.dp,
                                strokeWidth = 8.dp
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMetricTile(
                                        value = "$totalAttempts",
                                        label = "Total Attempts",
                                        containerColor = colors.background,
                                        contentColor = colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricTile(
                                        value = "$averageScorePercent%",
                                        label = "Avg Score",
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SummaryMetricTile(
                                        value = "$passedCount",
                                        label = "Passed",
                                        containerColor = colors.tertiaryContainer,
                                        contentColor = colors.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricTile(
                                        value = "$failedCount",
                                        label = "Failed",
                                        containerColor = colors.errorContainer,
                                        contentColor = colors.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Attempts",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(sortedAttempts, key = { it.attemptId }) { attempt ->
                    BrandCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("attempt_history_card_${attempt.attemptId}"),
                        onClick = { onOpenAttemptDetail(attempt.attemptId) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = if (attempt.passed) "PASS" else "FAIL",
                                    containerColor = if (attempt.passed) colors.tertiaryContainer else colors.errorContainer,
                                    contentColor = if (attempt.passed) colors.onTertiaryContainer else colors.onErrorContainer
                                )
                                StatusPill(
                                    text = attempt.testMode.label,
                                    containerColor = colors.background,
                                    contentColor = colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${attempt.correctCount}/${attempt.totalQuestions} (${attempt.scorePercent}%)",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = attempt.testName,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val breakdownSummary = when {
                            attempt.unansweredCount > 0 ->
                                "${attempt.incorrectCount} wrong • ${attempt.unansweredCount} skipped"
                            attempt.incorrectCount > 0 ->
                                "${attempt.incorrectCount} wrong"
                            else -> "All correct"
                        }
                        Text(
                            text = breakdownSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = formatAttemptDateTime(attempt.submittedAtMillis ?: attempt.startedAtMillis),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "View details",
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    value: String,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AttemptDetailScreen(
    student: StudentAccount,
    attempt: TestAttemptWithAnswers?,
    tests: List<MockTest> = emptyList(),
    onBack: () -> Unit,
    onRetryTest: (String) -> Unit,
    onBackToDashboard: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme
    var reviewFilter by remember { mutableStateOf(ReviewFilter.ALL) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.TopCenter
    ) {
        if (attempt == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Attempt record not found",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "This test record may be unavailable or corrupted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBack) { Text("Back") }
                }
            }
            return
        }

        val test = tests.firstOrNull { it.id == attempt.testId }
        val questionList: List<MockQuestion> = remember(attempt.questions, test?.questions) {
            attempt.questions.ifEmpty { test?.questions.orEmpty() }
        }
        val questionByIndex = remember(questionList) { questionList.associateBy { it.index } }
        val feedbackByIndex = remember(attempt.gradedFeedback) {
            attempt.gradedFeedback.associateBy { it.questionIndex }
        }
        val total = attempt.totalQuestions.coerceAtLeast(1)
        val passingScore = attempt.passingScore.coerceIn(0, total)
        val passingPercent = ((passingScore * 100.0) / total).roundToInt().coerceIn(0, 100)
        val attemptDateLabel = formatAttemptDateTime(attempt.submittedAtMillis ?: attempt.startedAtMillis)

        val reviewItems = remember(attempt.gradedFeedback, questionByIndex) {
            attempt.gradedFeedback.sortedBy { it.questionIndex }.map { fb ->
                val q = questionByIndex[fb.questionIndex]
                ReviewDisplayItem(
                    questionIndex = fb.questionIndex,
                    topic = q?.topic ?: "Fire & Safety",
                    prompt = q?.prompt ?: "Question ${fb.questionIndex + 1}",
                    options = q?.options.orEmpty(),
                    feedback = fb
                )
            }
        }

        val topicStats = remember(reviewItems, questionList) {
            if (reviewItems.isEmpty() || questionList.isEmpty()) {
                emptyList()
            } else {
                questionList.groupBy { it.topic }.map { (topic, qs) ->
                    val correct = qs.count { q -> feedbackByIndex[q.index]?.isCorrect == true }
                    Triple(topic, correct, qs.size)
                }
            }
        }

        val filteredReviewItems = remember(reviewItems, reviewFilter) {
            reviewItems.filter { item ->
                val fb = item.feedback
                val isUnanswered = fb.selectedOptionIndex == null
                when (reviewFilter) {
                    ReviewFilter.ALL -> true
                    ReviewFilter.CORRECT -> fb.isCorrect
                    ReviewFilter.INCORRECT -> !isUnanswered && !fb.isCorrect
                    ReviewFilter.UNANSWERED -> isUnanswered
                }
            }
        }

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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outline)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("attempt_detail_back_button")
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
                            text = "Result Details",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                    }
                    StatusPill(
                        text = attempt.testMode.label,
                        containerColor = if (attempt.testMode == TestMode.EXAM) colors.secondaryContainer else colors.primaryContainer,
                        contentColor = if (attempt.testMode == TestMode.EXAM) colors.onSecondaryContainer else colors.onPrimaryContainer
                    )
                }
            }

            item {
                BrandCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressGauge(
                            progressFraction = attempt.scorePercent / 100f,
                            centerLabel = "${attempt.scorePercent}%",
                            caption = "${attempt.correctCount}/${attempt.totalQuestions}",
                            activeColor = if (attempt.passed) colors.tertiary else colors.error,
                            trackColor = colors.background,
                            size = 108.dp,
                            strokeWidth = 10.dp,
                            modifier = Modifier.testTag("attempt_final_score_text")
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        StatusPill(
                            text = if (attempt.passed) "Passed" else "Not Passed",
                            containerColor = if (attempt.passed) colors.tertiaryContainer else colors.errorContainer,
                            contentColor = if (attempt.passed) colors.onTertiaryContainer else colors.error,
                            modifier = Modifier.testTag("attempt_pass_fail_badge")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${attempt.testName} • ${student.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = attemptDateLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.testTag("attempt_date_text")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryMetricTile(
                                value = "${attempt.correctCount}",
                                label = "Correct",
                                containerColor = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricTile(
                                value = "${attempt.incorrectCount}",
                                label = "Incorrect",
                                containerColor = colors.errorContainer,
                                contentColor = colors.error,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryMetricTile(
                                value = "${attempt.unansweredCount}",
                                label = "Unanswered",
                                containerColor = colors.secondaryContainer,
                                contentColor = colors.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.background,
                            border = BorderStroke(1.dp, colors.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Passing Score",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                    Text(
                                        text = "$passingScore/${attempt.totalQuestions} ($passingPercent%)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.testTag("attempt_passing_score_text")
                                    )
                                }

                                val earned = attempt.earnedMarks
                                val maxMarks = attempt.maxMarks
                                val deducted = attempt.negativeMarksDeducted ?: 0.0
                                if ((earned != null && maxMarks != null) || deducted > 0.0) {
                                    HorizontalDivider(color = colors.outline)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (earned != null && maxMarks != null) {
                                            Column {
                                                Text(
                                                    text = "Marks Obtained",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "${formatMarksLabel(earned)} / ${formatMarksLabel(maxMarks)}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.testTag("attempt_marks_breakdown_text")
                                                )
                                            }
                                        }
                                        if (deducted > 0.0) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "Negative Deducted",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "-${formatMarksLabel(deducted)}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.error,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.testTag("attempt_negative_deducted_text")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        HorizontalDivider(color = colors.outline)
                        Spacer(modifier = Modifier.height(16.dp))

                        SecondaryOutlineButton(
                            text = "Retake Test",
                            onClick = { onRetryTest(attempt.testId) },
                            icon = Icons.Rounded.Refresh,
                            modifier = Modifier.testTag("retry_test_button")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        PrimaryYellowButton(
                            text = "Done",
                            onClick = onBackToDashboard,
                            modifier = Modifier.testTag("result_dashboard_button")
                        )
                    }
                }
            }

            if (topicStats.isNotEmpty()) {
                item {
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Topic Performance",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            topicStats.forEach { (topic, correct, qTotal) ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = topic,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "$correct/$qTotal",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { correct.toFloat() / qTotal.coerceAtLeast(1) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = if (correct == qTotal) colors.tertiary else colors.primary,
                                        trackColor = colors.background
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (reviewItems.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Answer Review",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ReviewFilter.entries) { filter ->
                                val selected = reviewFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { reviewFilter = filter },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primary,
                                        selectedLabelColor = colors.onPrimary,
                                        containerColor = colors.surface,
                                        labelColor = colors.onSurfaceVariant
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = colors.outline,
                                        selectedBorderColor = colors.primary
                                    )
                                )
                            }
                        }
                    }
                }

                if (filteredReviewItems.isEmpty()) {
                    item {
                        BrandCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No ${reviewFilter.label.lowercase()} questions in this attempt.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredReviewItems, key = { it.questionIndex }) { item ->
                        val fb = item.feedback
                        val isUnanswered = fb.selectedOptionIndex == null
                        val isCorrect = fb.isCorrect
                        val submittedText = fb.selectedOptionIndex?.let { selIdx ->
                            item.options.getOrElse(selIdx) { "Option ${selIdx + 1}" }
                        } ?: "Unanswered"
                        val correctText = if (fb.correctOptionIndex >= 0) {
                            item.options.getOrElse(fb.correctOptionIndex) { "Option ${fb.correctOptionIndex + 1}" }
                        } else {
                            ""
                        }

                        BrandCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Question ${item.questionIndex + 1} • ${item.topic}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primary
                                )
                                StatusPill(
                                    text = when {
                                        isCorrect -> "Correct"
                                        isUnanswered -> "Unanswered"
                                        else -> "Incorrect"
                                    },
                                    containerColor = when {
                                        isCorrect -> colors.tertiaryContainer
                                        isUnanswered -> colors.secondaryContainer
                                        else -> colors.errorContainer
                                    },
                                    contentColor = when {
                                        isCorrect -> colors.onTertiaryContainer
                                        isUnanswered -> colors.onSecondaryContainer
                                        else -> colors.error
                                    },
                                    icon = when {
                                        isCorrect -> Icons.Rounded.CheckCircle
                                        isUnanswered -> Icons.Rounded.HelpOutline
                                        else -> Icons.Rounded.Cancel
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.prompt,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Your Answer: $submittedText",
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    isCorrect -> colors.onTertiaryContainer
                                    isUnanswered -> colors.onSurfaceVariant
                                    else -> colors.error
                                }
                            )
                            if (!isCorrect && correctText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Correct Answer: $correctText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onTertiaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            val explanation = fb.explanation?.takeIf { it.isNotBlank() }
                            if (explanation != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.background,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    BrandCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Submitted Answers",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Official score saved; explanations unavailable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        attempt.answers.forEach { rec ->
                            val selectionLabel = rec.selectedOptionIndex
                                ?.takeIf { attempt.testMode == TestMode.PRACTICE || rec.isLocked }
                                ?.let { "Option ${it + 1}" }
                                ?: "Unanswered"
                            Text(
                                text = "Question ${rec.questionIndex + 1}: $selectionLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
