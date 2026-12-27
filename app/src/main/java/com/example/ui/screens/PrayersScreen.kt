package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerType
import com.example.data.model.TaskStatus
import com.example.domain.DateUtil
import com.example.ui.components.AdaptiveContentContainer
import com.example.ui.components.AnimatedCheckCircle
import com.example.ui.components.NativeTimePickerDialog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.DisciplineViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayersScreen(
    viewModel: DisciplineViewModel
) {
    val haptics = LocalHapticFeedback.current
    val settings by viewModel.settings.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val prayers by viewModel.prayersForSelectedDate.collectAsState()
    val occurrences by viewModel.occurrencesForSelectedDate.collectAsState()
    val calendarMonthPrayers by viewModel.calendarMonthPrayers.collectAsState()
    val nowMillis by viewModel.nowTickMillis.collectAsState()

    var editingPrayerTime by remember { mutableStateOf<PrayerType?>(null) }
    var showCalcDialog by remember { mutableStateOf(false) }
    var showExtras by remember { mutableStateOf(false) }

    val prayerMap = remember(prayers) { prayers.associateBy { it.prayerType } }
    val fardCompleted = PrayerType.entries.filter { it.isFard }.count {
        prayerMap[it.name]?.status == TaskStatus.COMPLETED.name
    }

    val nowSecondsOfDay = remember(nowMillis) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        cal.get(Calendar.HOUR_OF_DAY) * 3600 +
            cal.get(Calendar.MINUTE) * 60 +
            cal.get(Calendar.SECOND)
    }
    val nextPrayerPair = remember(settings, nowSecondsOfDay) {
        val configured = PrayerType.entries.mapNotNull { p ->
            settings.manualPrayerTime(p)?.let { min -> p to (min * 60) }
        }.sortedBy { it.second }
        configured.firstOrNull { it.second > nowSecondsOfDay }
            ?: configured.firstOrNull()?.let { it.first to (it.second + 86400) }
    }

    val spiritualTasks = remember(occurrences) {
        occurrences.filter {
            it.categorySnapshot == "SPIRITUAL" && it.linkedPrayerTypeSnapshot == null
        }
    }

    val todayIso = remember { DateUtil.todayIso() }
    val last7Range = remember(todayIso) {
        (6 downTo 0).map { offset -> DateUtil.addDays(todayIso, -offset) }
    }
    val weeklyPrayerByDate = remember(calendarMonthPrayers, last7Range) {
        val fardNames = PrayerType.entries.filter { it.isFard }.map { it.name }.toSet()
        last7Range.map { iso ->
            val done = calendarMonthPrayers.count {
                it.scheduledDate == iso && it.prayerType in fardNames && it.status == TaskStatus.COMPLETED.name
            }
            DateUtil.dayOfWeekLetter(iso) to done
        }
    }

    AdaptiveContentContainer(
        modifier = Modifier.background(MaterialTheme.colorScheme.background)
    ) { _, hPad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = hPad, end = hPad, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Calm Hero Countdown Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 164.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.prayer_serenity_banner_1798045654911),
                        contentDescription = "Serene twilight banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x330B1424), Color(0xDD0F1F38))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Prayers",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFBFF0EA),
                                maxLines = 1
                            )
                            Text(
                                text = "$fardCompleted of 5 fard done",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFFD5E4F0),
                                maxLines = 1
                            )
                        }
                        if (nextPrayerPair != null) {
                            val (nextP, targetSec) = nextPrayerPair
                            val rem = (targetSec - nowSecondsOfDay).toLong().coerceAtLeast(0)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Next: ${nextP.displayName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFFD5E4F0)
                                )
                                Text(
                                    text = DateUtil.formatCountdown(rem),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = DateUtil.formatTime(settings.manualPrayerTime(nextP), settings.use24HourFormat),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB5CCE0),
                                    maxLines = 1
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Set prayer times",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "Tap any prayer time below or calculate offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD5E4F0)
                                )
                            }
                        }
                    }
                }
            }

            // Clean list of prayers (Name, Time, Checkmark) with simple dividers
            item {
                Spacer(modifier = Modifier.height(2.dp))
            }
            itemsIndexed(PrayerType.entries, key = { _, p -> p.name }) { index, prayer ->
                val rec = prayerMap[prayer.name]
                val isCompleted = rec?.status == TaskStatus.COMPLETED.name
                val configuredMin = settings.manualPrayerTime(prayer) ?: rec?.scheduledTimeMinutes

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prayer_card_${prayer.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val next = if (isCompleted) TaskStatus.PENDING else TaskStatus.COMPLETED
                                viewModel.setPrayerStatus(prayer, next, selectedDate)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedCheckCircle(
                            checked = isCompleted,
                            contentDescription = "Mark ${prayer.displayName} prayer",
                            onToggle = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val next = if (isCompleted) TaskStatus.PENDING else TaskStatus.COMPLETED
                                viewModel.setPrayerStatus(prayer, next, selectedDate)
                            },
                            modifier = Modifier.testTag("prayer_toggle_${prayer.name.lowercase()}")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = prayer.displayName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (isCompleted) FontWeight.Normal else FontWeight.SemiBold,
                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!prayer.isFard) {
                                Text(
                                    text = "Optional",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        TextButton(
                            onClick = { editingPrayerTime = prayer },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (configuredMin != null) DateUtil.formatTime(configuredMin, settings.use24HourFormat) else "Set time",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    if (index < PrayerType.entries.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(start = 54.dp, end = 8.dp)
                        )
                    }
                }
            }

            // Quiet offline calculator link
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { showCalcDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("prayer_calc_button")
                    ) {
                        Icon(Icons.Outlined.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Calculate times offline", maxLines = 1)
                    }
                }
            }

            // Collapsible Weekly Summary & Spiritual Habits
            item {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showExtras = !showExtras }
                        .padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (spiritualTasks.isNotEmpty()) "This week & daily dhikr" else "This week",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showExtras) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(visible = showExtras) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Simple 7-day bar summary
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = { fardCompleted / 5f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weeklyPrayerByDate.forEach { (letter, count) ->
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "$count/5",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = if (count >= 5) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = letter,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (spiritualTasks.isNotEmpty()) {
                            Column {
                                Text(
                                    text = "Quran, Wazaif & Surahs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                                spiritualTasks.forEachIndexed { idx, occ ->
                                    val done = occ.status == TaskStatus.COMPLETED.name
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clickable {
                                                val next = if (done) TaskStatus.PENDING else TaskStatus.COMPLETED
                                                viewModel.setOccurrenceStatus(occ, next)
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AnimatedCheckCircle(
                                            checked = done,
                                            contentDescription = "Toggle ${occ.titleSnapshot}",
                                            onToggle = {
                                                val next = if (done) TaskStatus.PENDING else TaskStatus.COMPLETED
                                                viewModel.setOccurrenceStatus(occ, next)
                                            }
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = occ.titleSnapshot,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                            ),
                                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                            else MaterialTheme.colorScheme.onSurface,
                                            softWrap = true,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (idx < spiritualTasks.lastIndex) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(start = 54.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingPrayerTime?.let { prayer ->
        NativeTimePickerDialog(
            title = "${prayer.displayName} Time",
            initialMinutes = settings.manualPrayerTime(prayer),
            is24Hour = settings.use24HourFormat,
            allowClear = true,
            onDismiss = { editingPrayerTime = null },
            onConfirm = { min ->
                viewModel.setPrayerTime(prayer, min)
                editingPrayerTime = null
            }
        )
    }

    if (showCalcDialog) {
        var latText by remember { mutableStateOf(if (settings.prayerLatitude != 0.0) settings.prayerLatitude.toString() else "33.6844") }
        var lngText by remember { mutableStateOf(if (settings.prayerLongitude != 0.0) settings.prayerLongitude.toString() else "73.0479") }
        var method by remember { mutableStateOf(settings.prayerCalcMethod) }
        AlertDialog(
            onDismissRequest = { showCalcDialog = false },
            title = { Text("Offline Prayer Calculator") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Calculates prayer times completely offline using solar angles. Your times only update when you tap Apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it },
                            label = { Text("Latitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it },
                            label = { Text("Longitude") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text("Calculation Method", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PrayerCalcMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalcDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    val lat = latText.toDoubleOrNull()?.coerceIn(-66.0, 66.0) ?: return@Button
                    val lng = lngText.toDoubleOrNull()?.coerceIn(-180.0, 180.0) ?: return@Button
                    viewModel.applyOfflinePrayerCalculation(lat, lng, method)
                    showCalcDialog = false
                }) { Text("Apply") }
            }
        )
    }
}
