package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PrayerType
import com.example.data.model.TaskStatus
import com.example.domain.DateUtil
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.DisciplineViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    viewModel: DisciplineViewModel,
    onOpenDateInToday: (String) -> Unit
) {
    val monthYear by viewModel.calendarMonth.collectAsState()
    val monthOccs by viewModel.calendarMonthOccurrences.collectAsState()
    val monthPrayers by viewModel.calendarMonthPrayers.collectAsState()
    val allReviews by viewModel.allReviews.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val reviewForSelected by viewModel.reviewForSelectedDate.collectAsState()

    val (year, month) = monthYear
    val todayIso = DateUtil.todayIso()
    var summaryDate by remember { mutableStateOf<String?>(null) }

    val occByDate = remember(monthOccs) { monthOccs.groupBy { it.scheduledDate } }
    val prayersByDate = remember(monthPrayers) { monthPrayers.groupBy { it.scheduledDate } }
    val reviewByDate = remember(allReviews) { allReviews.associateBy { it.date } }

    var rating by remember(reviewForSelected, selectedDate) { mutableIntStateOf(reviewForSelected?.rating ?: 3) }
    var wentWell by remember(reviewForSelected, selectedDate) { mutableStateOf(reviewForSelected?.wentWell ?: "") }
    var improve by remember(reviewForSelected, selectedDate) { mutableStateOf(reviewForSelected?.improveTomorrow ?: "") }
    var notes by remember(reviewForSelected, selectedDate) { mutableStateOf(reviewForSelected?.personalNotes ?: "") }

    AdaptiveContentContainer(
        modifier = Modifier.background(MaterialTheme.colorScheme.background)
    ) { _, hPad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(start = hPad, end = hPad, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Simple Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Calendar",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = DateUtil.formatMonthYear(year, month),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.shiftCalendarMonth(-1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        IconButton(onClick = { viewModel.shiftCalendarMonth(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                }
            }

            // Card 1: Clean single-hue heatmap calendar
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val headers = listOf("M", "T", "W", "T", "F", "S", "S")
                        Row(modifier = Modifier.fillMaxWidth()) {
                            headers.forEach { h ->
                                Text(
                                    text = h,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val firstIso = DateUtil.formatIso(year, month, 1)
                        val leadingEmpty = DateUtil.dayOfWeekIndex(firstIso)
                        val daysCount = DateUtil.daysInMonth(year, month)
                        val totalCells = ((leadingEmpty + daysCount + 6) / 7) * 7

                        for (week in 0 until (totalCells / 7)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (dow in 0..6) {
                                    val cellIdx = week * 7 + dow
                                    val dayNum = cellIdx - leadingEmpty + 1
                                    if (dayNum in 1..daysCount) {
                                        val iso = DateUtil.formatIso(year, month, dayNum)
                                        val dayOccs = occByDate[iso].orEmpty()
                                        val done = dayOccs.count { it.status == TaskStatus.COMPLETED.name }
                                        val pct = if (dayOccs.isNotEmpty()) (done * 100) / dayOccs.size else null
                                        val isToday = iso == todayIso
                                        val isSelected = iso == selectedDate

                                        val bgColor = when {
                                            pct == null -> Color.Transparent
                                            pct >= 80 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                            pct >= 50 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .heightIn(min = 38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(bgColor)
                                                .then(
                                                    when {
                                                        isToday -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                                        isSelected -> Modifier.border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                                        else -> Modifier
                                                    }
                                                )
                                                .clickable {
                                                    viewModel.selectDate(iso)
                                                    summaryDate = iso
                                                }
                                                .semantics {
                                                    contentDescription = "${DateUtil.formatDisplayDate(iso)}: ${pct?.let { "$it percent done" } ?: "no tasks"}"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = MonoFontFamily,
                                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                if (pct != null && pct >= 80) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Card 2: Simple Daily Reflection
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text(
                                text = "Daily Reflection",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = DateUtil.formatDisplayDate(selectedDate),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { rating = star },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = if (star <= rating) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = wentWell,
                            onValueChange = { wentWell = it },
                            label = { Text("What went well?") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = improve,
                            onValueChange = { improve = it },
                            label = { Text("One thing to improve tomorrow") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Private note (optional)") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { viewModel.saveDailyReview(selectedDate, rating, wentWell, improve, notes) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Save Reflection", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    summaryDate?.let { dateIso ->
        val dayOccs = occByDate[dateIso].orEmpty()
        val done = dayOccs.count { it.status == TaskStatus.COMPLETED.name }
        val pct = if (dayOccs.isNotEmpty()) (done * 100) / dayOccs.size else 0
        val fardSet = PrayerType.entries.filter { it.isFard }.map { it.name }.toSet()
        val prayerDone = prayersByDate[dateIso].orEmpty().count {
            it.prayerType in fardSet && it.status == TaskStatus.COMPLETED.name
        }
        val savedRev = reviewByDate[dateIso]

        ModalBottomSheet(
            onDismissRequest = { summaryDate = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = DateUtil.formatFullDisplayDate(dateIso),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$done of ${dayOccs.size} tasks done ($pct%)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "$prayerDone of 5 prayers",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (savedRev != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Reflection (${savedRev.rating}/5)", style = MaterialTheme.typography.titleSmall)
                        if (savedRev.wentWell.isNotBlank()) Text(savedRev.wentWell, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (savedRev.improveTomorrow.isNotBlank()) Text("Next: ${savedRev.improveTomorrow}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(
                    onClick = {
                        summaryDate = null
                        onOpenDateInToday(dateIso)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Open this day", maxLines = 1)
                }
            }
        }
    }
}
