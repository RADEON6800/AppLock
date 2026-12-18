package app.hanage.AppLock.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanage.AppLock.ui.miuix.MiuixChip
import app.hanage.AppLock.ui.miuix.MiuixDialog
import app.hanage.AppLock.ui.miuix.MiuixNumberField
import app.hanage.AppLock.ui.miuix.MiuixPrimaryButton
import app.hanage.AppLock.ui.miuix.MiuixSecondaryButton
import app.hanage.AppLock.ui.miuix.MiuixSegmentedControl
import app.hanage.AppLock.ui.miuix.MiuixSwitch
import app.hanage.AppLock.ui.miuix.MiuixTheme
import app.hanage.AppLock.util.TimeFormatter
import kotlinx.coroutines.delay
import java.util.Calendar

private enum class StartMode(val label: String) {
    PRESET("プリセット"),
    CUSTOM("日時指定")
}

private enum class DurationMode(val label: String) {
    PRESET("プリセット"),
    CUSTOM_LENGTH("時間指定"),
    END_DATETIME("終了日時")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockDurationDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (startTimeMillis: Long, endTimeMillis: Long, isStrict: Boolean) -> Unit
) {
    val context = LocalContext.current
    val colors = MiuixTheme.colors
    val baseNow = remember { System.currentTimeMillis() }

    val startPresets = listOf(
        0L to "今すぐ",
        5L to "5分後",
        15L to "15分後",
        60L to "1時間後"
    )
    val durationPresets = listOf(
        15L to "15分",
        30L to "30分",
        60L to "1時間",
        120L to "2時間",
        360L to "6時間",
        1440L to "24時間"
    )

    var startMode by remember { mutableStateOf(StartMode.PRESET) }
    var selectedDelayMinutes by remember { mutableLongStateOf(0L) }
    var customStartMillis by remember { mutableLongStateOf(roundToNextMinute(baseNow)) }

    var durationMode by remember { mutableStateOf(DurationMode.PRESET) }
    var selectedPresetDurationMinutes by remember { mutableLongStateOf(60L) }
    var customDaysText by remember { mutableStateOf("0") }
    var customHoursText by remember { mutableStateOf("1") }
    var customMinutesText by remember { mutableStateOf("30") }
    var customEndMillis by remember {
        mutableLongStateOf(roundToNextMinute(baseNow) + 60L * 60_000L)
    }

    var isStrict by remember { mutableStateOf(false) }
    var showStrictConfirm by remember { mutableStateOf(false) }
    var pendingStartMillis by remember { mutableLongStateOf(0L) }
    var pendingEndMillis by remember { mutableLongStateOf(0L) }

    var nowForValidation by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowForValidation = System.currentTimeMillis()
            delay(5_000L)
        }
    }

    val computedStartMillis = when (startMode) {
        StartMode.PRESET -> nowForValidation + selectedDelayMinutes * 60_000L
        StartMode.CUSTOM -> customStartMillis
    }

    val customLengthDays = customDaysText.toLongOrNull()
    val customLengthHours = customHoursText.toLongOrNull()
    val customLengthMinutes = customMinutesText.toLongOrNull()
    val hasValidNumberInput = (customDaysText.isBlank() || customLengthDays != null) &&
        (customHoursText.isBlank() || customLengthHours != null) &&
        (customMinutesText.isBlank() || customLengthMinutes != null)

    val customLengthTotalMinutes = (customLengthDays ?: 0L) * 24L * 60L +
        (customLengthHours ?: 0L) * 60L +
        (customLengthMinutes ?: 0L)

    val computedEndMillis = when (durationMode) {
        DurationMode.PRESET -> computedStartMillis + selectedPresetDurationMinutes * 60_000L
        DurationMode.CUSTOM_LENGTH -> computedStartMillis + customLengthTotalMinutes * 60_000L
        DurationMode.END_DATETIME -> customEndMillis
    }

    val errorMessage: String? = when {
        durationMode == DurationMode.CUSTOM_LENGTH && !hasValidNumberInput -> {
            "日・時間・分には半角数字を入力してください"
        }
        durationMode == DurationMode.CUSTOM_LENGTH && customLengthTotalMinutes < 1L -> {
            "ブロック期間は 1 分以上で指定してください"
        }
        durationMode == DurationMode.CUSTOM_LENGTH && customLengthTotalMinutes > 365L * 24L * 60L -> {
            "ブロック期間は 365 日以内で指定してください"
        }
        computedEndMillis <= computedStartMillis -> {
            "終了日時は開始日時より後に設定してください"
        }
        computedEndMillis <= nowForValidation -> {
            "終了日時が現在時刻より前です"
        }
        else -> null
    }

    val startIsPastNotice = errorMessage == null &&
        startMode == StartMode.CUSTOM &&
        computedStartMillis <= nowForValidation

    val totalDurationMinutes = ((computedEndMillis - computedStartMillis) / 60_000L).coerceAtLeast(0L)

    val pickDate: (Long, (Long) -> Unit) -> Unit = { initialMillis, onPicked ->
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val updated = Calendar.getInstance().apply {
                    timeInMillis = initialMillis
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onPicked(updated.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val pickTime: (Long, (Long) -> Unit) -> Unit = { initialMillis, onPicked ->
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val updated = Calendar.getInstance().apply {
                    timeInMillis = initialMillis
                    set(Calendar.HOUR_OF_DAY, hourOfDay)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onPicked(updated.timeInMillis)
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            true
        ).show()
    }

    val computeFinalRange: () -> Pair<Long, Long>? = {
        val nowConfirm = System.currentTimeMillis()
        val finalStart = when (startMode) {
            StartMode.PRESET -> nowConfirm + selectedDelayMinutes * 60_000L
            StartMode.CUSTOM -> customStartMillis
        }
        val finalEnd = when (durationMode) {
            DurationMode.PRESET -> finalStart + selectedPresetDurationMinutes * 60_000L
            DurationMode.CUSTOM_LENGTH -> finalStart + customLengthTotalMinutes * 60_000L
            DurationMode.END_DATETIME -> customEndMillis
        }
        if (finalEnd > finalStart && finalEnd > nowConfirm) finalStart to finalEnd else null
    }

    val submitPrimary: () -> Unit = {
        val range = computeFinalRange()
        if (range != null) {
            if (isStrict) {
                pendingStartMillis = range.first
                pendingEndMillis = range.second
                showStrictConfirm = true
            } else {
                onConfirm(range.first, range.second, false)
            }
        }
    }

    if (showStrictConfirm) {
        val confirmDurationMinutes = ((pendingEndMillis - pendingStartMillis) / 60_000L).coerceAtLeast(0L)
        MiuixDialog(
            title = "厳格ブロックの確認",
            onDismissRequest = { showStrictConfirm = false },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.errorContainer,
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "適用後は期間終了まで解除できません",
                                    color = colors.onErrorContainer,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "予約中を含め、アプリ内からの解除・短縮・変更ができなくなります。また、再起動しない限り端末の日時変更による早期解除も防止されます。",
                                    color = colors.onErrorContainer,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "対象: ${selectedCount}件のアプリ",
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "期間: ${TimeFormatter.formatDurationMinutes(confirmDurationMinutes)}",
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${TimeFormatter.formatDateTime(pendingStartMillis)} 〜 ${TimeFormatter.formatDateTime(pendingEndMillis)}",
                                color = colors.onSurfaceSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Text(
                        text = "※Device Admin を使用しない構成のため、OS設定からの強制停止・データ消去・アンインストール等までは制限できません。",
                        color = colors.onSurfaceSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            },
            buttons = {
                MiuixSecondaryButton(
                    text = "戻る",
                    onClick = { showStrictConfirm = false },
                    modifier = Modifier.weight(1f)
                )
                MiuixPrimaryButton(
                    text = "確定して開始",
                    onClick = {
                        val nowConfirm = System.currentTimeMillis()
                        if (pendingEndMillis > pendingStartMillis && pendingEndMillis > nowConfirm) {
                            showStrictConfirm = false
                            onConfirm(pendingStartMillis, pendingEndMillis, true)
                        } else {
                            showStrictConfirm = false
                        }
                    },
                    containerColor = colors.error,
                    contentColor = colors.onPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        )
        return
    }

    MiuixDialog(
        title = "${selectedCount}件のアプリをブロック",
        onDismissRequest = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "開始タイミング",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                MiuixSegmentedControl(
                    options = StartMode.entries.map { it.label },
                    selectedIndex = StartMode.entries.indexOf(startMode),
                    onSelect = { index -> startMode = StartMode.entries[index] }
                )

                when (startMode) {
                    StartMode.PRESET -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            startPresets.forEach { (min, label) ->
                                MiuixChip(
                                    label = label,
                                    selected = selectedDelayMinutes == min,
                                    onClick = { selectedDelayMinutes = min }
                                )
                            }
                        }
                    }
                    StartMode.CUSTOM -> {
                        DateTimePickerRow(
                            millis = customStartMillis,
                            onPickDate = {
                                pickDate(customStartMillis) { picked ->
                                    customStartMillis = picked
                                    if (customEndMillis <= picked) {
                                        customEndMillis = picked + 60L * 60_000L
                                    }
                                }
                            },
                            onPickTime = {
                                pickTime(customStartMillis) { picked ->
                                    customStartMillis = picked
                                    if (customEndMillis <= picked) {
                                        customEndMillis = picked + 60L * 60_000L
                                    }
                                }
                            }
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.divider
                )

                Text(
                    text = "ブロック期間",
                    color = colors.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                MiuixSegmentedControl(
                    options = DurationMode.entries.map { it.label },
                    selectedIndex = DurationMode.entries.indexOf(durationMode),
                    onSelect = { index ->
                        val mode = DurationMode.entries[index]
                        if (mode == DurationMode.END_DATETIME && customEndMillis <= computedStartMillis) {
                            customEndMillis = computedStartMillis + 60L * 60_000L
                        }
                        durationMode = mode
                    }
                )

                when (durationMode) {
                    DurationMode.PRESET -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            durationPresets.forEach { (min, label) ->
                                MiuixChip(
                                    label = label,
                                    selected = selectedPresetDurationMinutes == min,
                                    onClick = { selectedPresetDurationMinutes = min }
                                )
                            }
                        }
                    }
                    DurationMode.CUSTOM_LENGTH -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MiuixNumberField(
                                value = customDaysText,
                                label = "日",
                                onValueChange = { customDaysText = it.filter(Char::isDigit).take(3) },
                                modifier = Modifier.weight(1f)
                            )
                            MiuixNumberField(
                                value = customHoursText,
                                label = "時間",
                                onValueChange = { customHoursText = it.filter(Char::isDigit).take(3) },
                                modifier = Modifier.weight(1f)
                            )
                            MiuixNumberField(
                                value = customMinutesText,
                                label = "分",
                                onValueChange = { customMinutesText = it.filter(Char::isDigit).take(4) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    DurationMode.END_DATETIME -> {
                        DateTimePickerRow(
                            millis = customEndMillis,
                            onPickDate = {
                                pickDate(customEndMillis) { picked -> customEndMillis = picked }
                            },
                            onPickTime = {
                                pickTime(customEndMillis) { picked -> customEndMillis = picked }
                            }
                        )
                    }
                }

                // 厳格ブロック オプション
                val strictShape = RoundedCornerShape(14.dp)
                Surface(
                    shape = strictShape,
                    color = if (isStrict) colors.errorContainer else colors.surfaceVariant,
                    border = if (isStrict) BorderStroke(1.dp, colors.error.copy(alpha = 0.55f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(strictShape)
                        .clickable { isStrict = !isStrict }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = if (isStrict) colors.error else colors.onSurfaceSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "厳格ブロック",
                                color = if (isStrict) colors.onErrorContainer else colors.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "適用後は終了日時まで解除・変更不可",
                                color = if (isStrict) {
                                    colors.onErrorContainer.copy(alpha = 0.85f)
                                } else {
                                    colors.onSurfaceSecondary
                                },
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        MiuixSwitch(
                            checked = isStrict,
                            onCheckedChange = { isStrict = it },
                            checkedTrackColor = colors.error
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (errorMessage != null) colors.errorContainer else colors.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "期間: ${TimeFormatter.formatDurationMinutes(totalDurationMinutes)}",
                                color = colors.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${TimeFormatter.formatDateTime(computedStartMillis)} 〜 ${TimeFormatter.formatDateTime(computedEndMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceSecondary
                            )
                            if (startIsPastNotice) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "※開始時刻が過去のため、保存と同時にブロックが開始されます。",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        buttons = {
            MiuixSecondaryButton(
                text = "キャンセル",
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            MiuixPrimaryButton(
                text = if (isStrict) "確認へ進む" else "ブロック開始",
                enabled = errorMessage == null,
                onClick = submitPrimary,
                containerColor = if (isStrict) colors.error else colors.primary,
                contentColor = colors.onPrimary,
                modifier = Modifier.weight(1f)
            )
        }
    )
}

@Composable
private fun DateTimePickerRow(
    millis: Long,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MiuixSecondaryButton(
            text = TimeFormatter.formatDateOnly(millis),
            leadingIcon = Icons.Outlined.CalendarMonth,
            onClick = onPickDate,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.weight(1.3f)
        )
        MiuixSecondaryButton(
            text = TimeFormatter.formatTimeOnly(millis),
            leadingIcon = Icons.Outlined.Schedule,
            onClick = onPickTime,
            contentPadding = PaddingValues(horizontal = 10.dp),
            modifier = Modifier.weight(0.9f)
        )
    }
}

private fun roundToNextMinute(millis: Long): Long {
    val rem = millis % 60_000L
    return if (rem == 0L) millis else millis + (60_000L - rem)
}
