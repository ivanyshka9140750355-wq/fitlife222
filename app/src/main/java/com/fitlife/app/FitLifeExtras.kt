package com.fitlife.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Calendar

internal typealias StringSet = Set<String>
internal typealias StringList = List<String>
internal typealias PlanItemList = List<PlanExerciseItem>

internal fun getTodayDayShortName(): String {
    return try {
        when (LocalDate.now().dayOfWeek) {
            DayOfWeek.MONDAY -> "Пн"
            DayOfWeek.TUESDAY -> "Вт"
            DayOfWeek.WEDNESDAY -> "Ср"
            DayOfWeek.THURSDAY -> "Чт"
            DayOfWeek.FRIDAY -> "Пт"
            DayOfWeek.SATURDAY -> "Сб"
            DayOfWeek.SUNDAY -> "Вс"
        }
    } catch (_: Exception) {
        val cal = Calendar.getInstance()
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Пн"
            Calendar.TUESDAY -> "Вт"
            Calendar.WEDNESDAY -> "Ср"
            Calendar.THURSDAY -> "Чт"
            Calendar.FRIDAY -> "Пт"
            Calendar.SATURDAY -> "Сб"
            else -> "Вс"
        }
    }
}

internal fun getCurrentIsoWeekKey(): String {
    return try {
        val now = LocalDate.now()
        val wf = WeekFields.ISO
        val year = now.get(wf.weekBasedYear())
        val week = now.get(wf.weekOfWeekBasedYear())
        "$year-W$week"
    } catch (_: Exception) {
        val cal = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY }
        "${cal.get(Calendar.YEAR)}-W${cal.get(Calendar.WEEK_OF_YEAR)}"
    }
}

@Composable
internal fun ApplyAllConfirmDialog(
    selectedDay: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF181C30),
        title = {
            Text(
                text = "Применить ко всем дням?",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = "Скопировать тренировку из дня «$selectedDay» на всю неделю (Пн–Вс)? После этого любой день можно изменить отдельно.",
                color = Color.White.copy(alpha = 0.85f)
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Применить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = Color.White.copy(alpha = 0.75f))
            }
        }
    )
}
