package com.fitlife.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val Context.dataStore by preferencesDataStore(name = "fitlife_data")
private val DATA_KEY = stringPreferencesKey("app_state")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        setContent { FitLifeApp(this) }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "fitlife_reminders",
                "Напоминания FitLife",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Напоминания о запланированных тренировках"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "fitlife_reminders",
                "Напоминания FitLife",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, "fitlife_reminders")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Время тренировки в FitLife!")
            .setContentText("Пора выполнить запланированный план и продлить ударный режим 🔥")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingOpen)
            .build()
        manager.notify(1001, notification)
    }
}

private fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderReceiver::class.java)
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        1001,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis()) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }
    alarmManager.setInexactRepeating(
        AlarmManager.RTC_WAKEUP,
        cal.timeInMillis,
        AlarmManager.INTERVAL_DAY,
        pendingIntent
    )
}

private fun cancelDailyReminder(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderReceiver::class.java)
    val pendingIntent = PendingIntent.getBroadcast(
        context,
        1001,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    alarmManager.cancel(pendingIntent)
}

private fun vibratePhone(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(450)
            }
        }
    } catch (_: Exception) {
    }
}

private data class Exercise(val name: String, val group: String, val description: String, val steps: String)

internal data class PlanExerciseItem(
    val name: String = "",
    val weight: String = "",
    val sets: String = "",
    val reps: String = "",
    val done: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("weight", weight)
        put("sets", sets)
        put("reps", reps)
        put("done", done)
    }

    companion object {
        fun fromJson(o: JSONObject): PlanExerciseItem = PlanExerciseItem(
            name = o.optString("name", ""),
            weight = o.optString("weight", ""),
            sets = o.optString("sets", ""),
            reps = o.optString("reps", ""),
            done = o.optBoolean("done", false)
        )
    }
}

private val exerciseList = listOf(
    Exercise("Отжимания от пола", "Грудь", "Упражнение с собственным весом для мышц груди, плеч и рук.", "1. Прими устойчивое положение. 2. Держи корпус ровно. 3. Опускайся плавно в комфортной амплитуде. 4. Вернись в исходное положение."),
    Exercise("Жим гантелей лёжа", "Грудь", "Упражнение для грудных мышц. Выполняй с контролем и подходящим весом.", "1. Ляг на устойчивую скамью. 2. Удерживай гантели над грудью. 3. Плавно опускай. 4. Подними без рывков."),
    Exercise("Тяга гантели в наклоне", "Спина", "Упражнение для мышц спины.", "1. Обопрись свободной рукой. 2. Сохраняй ровную спину. 3. Подтяни гантель к корпусу. 4. Медленно опусти."),
    Exercise("Тяга верхнего блока", "Спина", "Тяговое упражнение для мышц спины.", "1. Сядь устойчиво. 2. Возьми рукоять удобным хватом. 3. Потяни её к верхней части груди. 4. Верни плавно."),
    Exercise("Подъёмы рук в стороны", "Плечи", "Упражнение для средней части дельтовидных мышц.", "1. Встань ровно. 2. Поднимай руки в стороны без раскачивания. 3. Опускай медленно."),
    Exercise("Жим гантелей сидя", "Плечи", "Упражнение для плечевого пояса.", "1. Сядь с опорой. 2. Держи гантели на комфортной высоте. 3. Поднимай плавно. 4. Опускай под контролем."),
    Exercise("Сгибание рук с гантелями", "Бицепс", "Упражнение для сгибателей локтя.", "1. Держи локти около корпуса. 2. Согни руки без раскачивания. 3. Медленно опусти."),
    Exercise("Молотковые сгибания", "Бицепс", "Вариант сгибаний с нейтральным хватом.", "1. Держи гантели вдоль корпуса. 2. Согни руки, сохраняя ладони друг к другу. 3. Опусти плавно."),
    Exercise("Разгибание рук на блоке", "Трицепс", "Упражнение для задней поверхности плеча.", "1. Прижми локти к корпусу. 2. Разогни руки плавно. 3. Верни рукоять под контролем."),
    Exercise("Разгибание руки с гантелью", "Трицепс", "Упражнение для трицепса.", "1. Зафиксируй плечо. 2. Разогни предплечье без рывка. 3. Вернись плавно."),
    Exercise("Сгибание кистей", "Предплечья", "Лёгкое упражнение для мышц предплечья.", "1. Упрись предплечьями. 2. Двигай кистями в комфортной амплитуде. 3. Не делай резких движений."),
Exercise("Обратные сгибания кистей", "Предплечья", "Упражнение для разгибателей предплечья.", "1. Зафиксируй предплечья. 2. Подними кисти. 3. Медленно опусти."),
Exercise("Планка", "Пресс", "Статическое упражнение для мышц корпуса.", "1. Поставь предплечья на пол. 2. Сохраняй ровное положение. 3. Дыши спокойно и остановись при дискомфорте."),
Exercise("Скручивания", "Пресс", "Упражнение для мышц живота.", "1. Ляг на спину, согни колени. 2. Подними верх спины без рывка. 3. Плавно опустись."),
Exercise("Приседания с собственным весом", "Ноги", "Базовое движение для мышц ног.", "1. Поставь стопы устойчиво. 2. Отводи таз назад. 3. Сохраняй комфортную глубину. 4. Встань плавно."),
Exercise("Ягодичный мост", "Ноги", "Упражнение для ягодичных мышц и задней цепи.", "1. Ляг на спину, согни колени. 2. Подними таз. 3. Задержись ненадолго. 4. Опусти плавно."),
Exercise("Подъёмы на носки", "Ноги", "Упражнение для икроножных мышц.", "1. Встань устойчиво. 2. Поднимись на носки. 3. Медленно опустись.")
)
private val groups = listOf("Грудь", "Спина", "Плечи", "Бицепс", "Трицепс", "Предплечья", "Пресс", "Ноги")
private val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private data class AppState(
val planned: StringSet = emptySet(),
val completed: StringSet = emptySet(),
val favorites: StringSet = emptySet(),
val customWorkout: StringSet = emptySet(),
val logs: StringList = emptyList(),
val results: StringList = emptyList(),
val glass: Boolean = true,
val color1: String = "#5865F2",
val color2: String = "#A855F7",
val reminder: String = "",
val dayPlans: Map<String, PlanItemList> = emptyMap(),
val streak: Int = 0,
val lastStreakDate: String = "",
val weekKey: String = getCurrentIsoWeekKey()
) {
fun json(): String {
val o = JSONObject()
fun putSet(k: String, s: StringSet) { o.put(k, JSONArray(s.toList())) }
putSet("planned", planned); putSet("completed", completed); putSet("favorites", favorites); putSet("custom", customWorkout)
o.put("logs", JSONArray(logs)); o.put("results", JSONArray(results)); o.put("glass", glass)
o.put("c1", color1); o.put("c2", color2); o.put("reminder", reminder)
o.put("streak", streak); o.put("lastStreakDate", lastStreakDate)
o.put("weekKey", weekKey)
val plansObj = JSONObject()
dayPlans.forEach { (dayKey, items) ->
val arr = JSONArray()
items.forEach { arr.put(it.toJson()) }
plansObj.put(dayKey, arr)
}
o.put("dayPlans", plansObj)
return o.toString()
}
companion object {
fun parse(s: String?): AppState {
if (s.isNullOrBlank()) return AppState()
return try {
val o = JSONObject(s)
fun set(k: String): StringSet = buildSet {
val a = o.optJSONArray(k) ?: JSONArray()
for (i in 0 until a.length()) add(a.getString(i))
}
fun list(k: String): StringList = buildList {
val a = o.optJSONArray(k) ?: JSONArray()
for (i in 0 until a.length()) add(a.getString(i))
}
val plansMap = mutableMapOf<String, PlanItemList>()
val plansObj = o.optJSONObject("dayPlans")
if (plansObj != null) {
val keys = plansObj.keys()
while (keys.hasNext()) {
val k = keys.next()
val arr = plansObj.optJSONArray(k) ?: JSONArray()
val listItems = mutableListOf<PlanExerciseItem>()
for (i in 0 until arr.length()) {
listItems.add(PlanExerciseItem.fromJson(arr.getJSONObject(i)))
}
plansMap[k] = listItems
}
}
val parsed = AppState(
set("planned"), set("completed"), set("favorites"), set("custom"), list("logs"), list("results"),
o.optBoolean("glass", true), o.optString("c1", "#5865F2"), o.optString("c2", "#A855F7"),
o.optString("reminder", ""), plansMap, o.optInt("streak", 0), o.optString("lastStreakDate", ""),
o.optString("weekKey", getCurrentIsoWeekKey())
)
val nowWeek = getCurrentIsoWeekKey()
if (parsed.weekKey != nowWeek) {
parsed.copy(
completed = emptySet(),
dayPlans = parsed.dayPlans.mapValues { entry -> entry.value.map { it.copy(done = false) } },
weekKey = nowWeek
)
} else {
parsed
}
} catch (_: Exception) { AppState() }
}
}
}
private fun todayIso(): String = try {
    LocalDate.now().toString()
} catch (_: Exception) {
    val c = Calendar.getInstance()
    "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"
}

private fun markWorkoutCompletedWithStreak(s: AppState, dayLabel: String): AppState {
    val today = todayIso()
    val newStreak = when {
        s.lastStreakDate == today -> s.streak.coerceAtLeast(1)
        else -> s.streak + 1
    }
    val done = s.completed + dayLabel
    val logs = listOf("$dayLabel — выполнено (серия: $newStreak дн.)") + s.logs
    return s.copy(completed = done, logs = logs, streak = newStreak, lastStreakDate = today)
}

@Composable
private fun SplashScreenView(onFinished: () -> Unit) {
    var startAnim by remember { mutableStateOf(false) }
    val logoScale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.35f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "logoScale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 550),
        label = "logoAlpha"
    )
    val titleOffsetY by animateFloatAsState(
        targetValue = if (startAnim) 0f else 28f,
        animationSpec = tween(durationMillis = 650, delayMillis = 200, easing = FastOutSlowInEasing),
        label = "titleOffset"
    )
    val titleAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 650, delayMillis = 200),
        label = "titleAlpha"
    )
    val subAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 600, delayMillis = 550),
        label = "subAlpha"
    )
    LaunchedEffect(Unit) {
        startAnim = true
        delay(1850)
        onFinished()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF111827))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .scale(logoScale)
                    .alpha(logoAlpha)
                    .size(116.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF6366F1).copy(alpha = 0.45f), Color.Transparent)
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.size(92.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher),
                        contentDescription = "FitLife Logo",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "FitLife",
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .offset(y = titleOffsetY.dp)
                    .alpha(titleAlpha)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "made by Gemini",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFA5B4FC),
                letterSpacing = 1.2.sp,
                modifier = Modifier.alpha(subAlpha)
            )
        }
    }
}

@Composable
private fun StreakBadge(streak: Int) {
    val infiniteTransition = rememberInfiniteTransition(label = "rainbowStreak")
    val shift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rainbowShift"
    )
    val rainbowColors = listOf(
        Color(0xFFEF4444),
        Color(0xFFF59E0B),
        Color(0xFF10B981),
        Color(0xFF3B82F6),
        Color(0xFF8B5CF6),
        Color(0xFFEC4899),
        Color(0xFFEF4444)
    )
    val isRainbow = streak > 150
    val solidColor = when {
        streak <= 0 -> Color(0xFF64748B)
        streak in 1..10 -> Color(0xFFEF4444)
        streak in 11..50 -> Color(0xFF3B82F6)
        streak in 51..75 -> Color(0xFF10B981)
        streak in 76..150 -> Color(0xFF8B5CF6)
        else -> Color(0xFFEC4899)
    }
    val badgeBrush = if (isRainbow) {
        Brush.linearGradient(
            colors = rainbowColors,
            start = Offset(shift, 0f),
            end = Offset(shift + 300f, 150f)
        )
    } else {
        Brush.linearGradient(listOf(solidColor, solidColor.copy(alpha = 0.78f)))
    }
    val rankLabel = when {
        streak <= 0 -> "Старт"
        streak in 1..10 -> "Новичок"
        streak in 11..50 -> "Боец"
        streak in 51..75 -> "Профи"
        streak in 76..150 -> "Мастер"
        else -> "Легенда"
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(badgeBrush)
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", fontSize = 15.sp)
            Spacer(Modifier.width(5.dp))
            Column {
                Text(
                    text = "$streak дн.",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                )
                Text(
                    text = rankLabel,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FitLifeApp(context: Context) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(AppState()) }
    var loaded by remember { mutableStateOf(false) }
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        state = AppState.parse(context.dataStore.data.first()[DATA_KEY])
        loaded = true
    }
    fun update(s: AppState) {
        state = s
        scope.launch { context.dataStore.edit { it[DATA_KEY] = s.json() } }
    }
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var selectedExercise by remember { mutableStateOf<Exercise?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val c1 = parseColor(state.color1, Color(0xFF5865F2))
    val c2 = parseColor(state.color2, Color(0xFFA855F7))
    val bg = Brush.linearGradient(listOf(c1.copy(alpha = if (state.glass) .22f else 1f), c2.copy(alpha = if (state.glass) .18f else 1f)))
    MaterialTheme(colorScheme = lightColorScheme(primary = c1, secondary = c2)) {
        if (showSplash) {
            SplashScreenView(onFinished = { showSplash = false })
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (state.glass) Brush.linearGradient(
                            listOf(Color(0xFF101426), Color(0xFF20213B), Color(0xFF111827))
                        ) else bg
                    )
                    .statusBarsPadding()
            ) {
                if (!loaded) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                } else if (settings) {
                    SettingsScreen(state, { update(it) }, { settings = false })
                } else if (selectedExercise != null) {
                    ExerciseDetail(
                        selectedExercise!!, state, { selectedExercise = null },
                        { name -> update(state.copy(favorites = state.favorites + name)) },
                        { name -> update(state.copy(customWorkout = state.customWorkout + name)) },
                        state.favorites.contains(selectedExercise!!.name), state.customWorkout.contains(selectedExercise!!.name)
                    )
                } else {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text("FitLife", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Твой тренировочный дневник", color = Color.White.copy(.7f), fontSize = 13.sp)
                            }
                            StreakBadge(streak = state.streak)
                            Spacer(Modifier.width(4.dp))
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.Menu, "Меню", tint = Color.White) }
DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
DropdownMenuItem(text = { Text("Настройки оформления") }, onClick = { menu = false; settings = true }, leadingIcon = { Icon(Icons.Default.Palette, null) })
DropdownMenuItem(text = { Text("Избранное") }, onClick = { menu = false; tab = 3; selectedGroup = "Избранное" }, leadingIcon = { Icon(Icons.Default.Favorite, null) })
}
}
}
Spacer(Modifier.height(14.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
listOf("План", "Здоровье", "Результаты", "Каталог").forEachIndexed { i, label ->
val active = tab == i
Surface(
color = if (active) c1 else Color.White.copy(alpha = .10f),
shape = RoundedCornerShape(14.dp),
modifier = Modifier.weight(1f).clickable { tab = i; selectedGroup = null }
) {
Text(
label,
modifier = Modifier.padding(vertical = 12.dp).fillMaxWidth(),
textAlign = TextAlign.Center,
color = Color.White,
fontSize = 11.sp,
fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
)
}
}
}
Spacer(Modifier.height(14.dp))
when (tab) {
0 -> PlanScreen(state) { update(it) }
1 -> HealthScreen()
2 -> ResultsScreen(state) { update(it) }
else -> CatalogScreen(state, { update(it) }, selectedGroup, { selectedGroup = it }, { selectedExercise = it })
}
}
}
}
}
}
}
private fun parseColor(s: String, fallback: Color): Color = try {
val clean = s.removePrefix("#")
Color(android.graphics.Color.parseColor("#$clean"))
} catch (_: Exception) { fallback }
@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
Surface(
color = Color.White.copy(alpha = .10f),
shape = RoundedCornerShape(22.dp),
modifier = Modifier.fillMaxWidth(),
border = BorderStroke(1.dp, Color.White.copy(.15f))
) {
Column(Modifier.padding(16.dp), content = content)
}
}
@Composable
private fun H(text: String) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White) }
@Composable
private fun Muted(text: String) { Text(text, color = Color.White.copy(.72f), fontSize = 13.sp) }
@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, numeric: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth()) {
OutlinedTextField(
value, onChange, label = { Text(label, fontSize = 12.sp) }, singleLine = true, modifier = modifier,
keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
colors = OutlinedTextFieldDefaults.colors(
focusedTextColor = Color.White, unfocusedTextColor = Color.White,
focusedLabelColor = Color.White, unfocusedLabelColor = Color.White.copy(.7f),
focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(.35f),
cursorColor = Color.White
)
)
}
@Composable
private fun RestTimerPanel() {
val context = LocalContext.current
var totalSeconds by remember { mutableIntStateOf(60) }
var remainingSeconds by remember { mutableIntStateOf(60) }
var isRunning by remember { mutableStateOf(false) }
var showCustomDialog by remember { mutableStateOf(false) }
var customMin by remember { mutableStateOf("1") }
var customSec by remember { mutableStateOf("30") }
LaunchedEffect(isRunning, remainingSeconds) {
if (isRunning && remainingSeconds > 0) {
delay(1000L)
remainingSeconds -= 1
if (remainingSeconds == 0) {
isRunning = false
vibratePhone(context)
}
}
}
val mins = remainingSeconds / 60
val secs = remainingSeconds % 60
val formatted = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
val progress = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f
Panel {
Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
Column(Modifier.weight(1f)) {
H("Таймер отдыха")
Muted("Выбери интервал или задай свой")
}
Text(
text = formatted,
fontSize = 30.sp,
fontWeight = FontWeight.ExtraBold,
color = if (remainingSeconds == 0) Color(0xFF4ADE80) else Color.White
)
}
Spacer(Modifier.height(10.dp))
LinearProgressIndicator(
progress = { progress.coerceIn(0f, 1f) },
modifier = Modifier
.fillMaxWidth()
.height(8.dp)
.clip(RoundedCornerShape(8.dp)),
color = if (remainingSeconds == 0) Color(0xFF4ADE80) else Color(0xFF818CF8),
trackColor = Color.White.copy(alpha = 0.15f)
)
Spacer(Modifier.height(10.dp))
Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
listOf("30с" to 30, "60с" to 60, "90с" to 90, "2м" to 120).forEach { (label, sec) ->
Surface(
color = if (totalSeconds == sec) Color(0xFF6475FF) else Color.White.copy(alpha = 0.12f),
shape = RoundedCornerShape(10.dp),
modifier = Modifier
.weight(1f)
.clickable {
totalSeconds = sec
remainingSeconds = sec
isRunning = true
}
) {
Text(
label,
color = Color.White,
fontWeight = FontWeight.SemiBold,
fontSize = 12.sp,
textAlign = TextAlign.Center,
modifier = Modifier.padding(vertical = 8.dp)
)
}
}
Surface(
color = Color.White.copy(alpha = 0.18f),
shape = RoundedCornerShape(10.dp),
modifier = Modifier
.weight(1.3f)
.clickable { showCustomDialog = true }
) {
Text(
"Свой",
color = Color(0xFFA5B4FC),
fontWeight = FontWeight.Bold,
fontSize = 12.sp,
textAlign = TextAlign.Center,
modifier = Modifier.padding(vertical = 8.dp)
)
}
}
Spacer(Modifier.height(10.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
Button(
onClick = {
if (remainingSeconds == 0) remainingSeconds = totalSeconds
isRunning = !isRunning
},
modifier = Modifier.weight(1f)
) {
Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, null)
Spacer(Modifier.width(4.dp))
Text(if (isRunning) "Пауза" else "Старт")
}
OutlinedButton(
onClick = {
isRunning = false
remainingSeconds = totalSeconds
},
modifier = Modifier.weight(1f)
) {
Icon(Icons.Default.Refresh, null, tint = Color.White)
Spacer(Modifier.width(4.dp))
Text("Сброс", color = Color.White)
}
}
}
if (showCustomDialog) {
AlertDialog(
onDismissRequest = { showCustomDialog = false },
containerColor = Color(0xFF1E2238),
title = { Text("Свой таймер отдыха", color = Color.White, fontWeight = FontWeight.Bold) },
text = {
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
Field(customMin, { customMin = it.filter { c -> c.isDigit() } }, "Минуты", true, Modifier.weight(1f))
Field(customSec, { customSec = it.filter { c -> c.isDigit() } }, "Секунды", true, Modifier.weight(1f))
}
},
confirmButton = {
Button(onClick = {
val m = customMin.toIntOrNull() ?: 0
val sec = customSec.toIntOrNull() ?: 0
val total = (m * 60 + sec).coerceIn(5, 3600)
totalSeconds = total
remainingSeconds = total
isRunning = true
showCustomDialog = false
}) { Text("Запустить") }
},
dismissButton = {
TextButton(onClick = { showCustomDialog = false }) { Text("Отмена", color = Color.White.copy(0.75f)) }
}
)
}
}
@Composable
private fun PlanEditorDialog(
day: String,
initialItems: PlanItemList,
onDismiss: () -> Unit,
onSave: (PlanItemList) -> Unit
) {
val draft = remember {
mutableStateListOf<PlanExerciseItem>().apply {
if (initialItems.isEmpty()) add(PlanExerciseItem()) else addAll(initialItems.map { it.copy() })
}
}
AlertDialog(
onDismissRequest = onDismiss,
containerColor = Color(0xFF181C30),
title = {
Column {
Text("План тренировки • $day", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
Text("Заполни упражнения на этот день", color = Color.White.copy(0.7f), fontSize = 12.sp)
}
},
text = {
LazyColumn(
verticalArrangement = Arrangement.spacedBy(10.dp),
modifier = Modifier.heightIn(max = 380.dp)
) {
items(draft.size) { idx ->
val item = draft[idx]
Surface(
color = Color.White.copy(alpha = 0.08f),
shape = RoundedCornerShape(14.dp),
border = BorderStroke(1.dp, Color.White.copy(0.15f))
) {
Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
Row(verticalAlignment = Alignment.CenterVertically) {
Text("Упражнение #${idx + 1}", color = Color(0xFFA5B4FC), fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
if (draft.size > 1) {
IconButton(
onClick = { draft.removeAt(idx) },
modifier = Modifier.size(28.dp)
) {
Icon(Icons.Default.Delete, "Удалить", tint = Color(0xFFFCA5A5), modifier = Modifier.size(18.dp))
}
}
}
Field(
value = item.name,
onChange = { draft[idx] = item.copy(name = it) },
label = "Название упражнения"
)
Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
Field(
value = item.weight,
onChange = { draft[idx] = item.copy(weight = it) },
label = "Вес, кг",
numeric = true,
modifier = Modifier.weight(1f)
)
Field(
value = item.sets,
onChange = { draft[idx] = item.copy(sets = it) },
label = "Подходы",
numeric = true,
modifier = Modifier.weight(1f)
)
Field(
value = item.reps,
onChange = { draft[idx] = item.copy(reps = it) },
label = "Повторы",
numeric = true,
modifier = Modifier.weight(1f)
)
}
}
}
}
item {
OutlinedButton(
onClick = { draft.add(PlanExerciseItem()) },
modifier = Modifier.fillMaxWidth(),
border = BorderStroke(1.dp, Color(0xFF818CF8))
) {
Icon(Icons.Default.Add, null, tint = Color(0xFFA5B4FC))
Spacer(Modifier.width(6.dp))
Text("Добавить ещё", color = Color(0xFFA5B4FC), fontWeight = FontWeight.Bold)
}
}
}
},
confirmButton = {
Button(onClick = {
val valid = draft.filter { it.name.isNotBlank() }
onSave(valid)
}) {
Text("Сохранить план")
}
},
dismissButton = {
TextButton(onClick = onDismiss) {
Text("Отмена", color = Color.White.copy(0.75f))
}
}
)
}
@Composable
private fun PlanScreen(s: AppState, update: (AppState) -> Unit) {
val context = LocalContext.current
val todayDay = remember { getTodayDayShortName() }
var selectedDay by remember { mutableStateOf(todayDay) }
var showPlanEditor by remember { mutableStateOf(false) }
var showApplyAllConfirm by remember { mutableStateOf(false) }
val permissionLauncher = rememberLauncherForActivityResult(
ActivityResultContracts.RequestPermission()
) { }
val dayExercises = s.dayPlans[selectedDay].orEmpty()
val isDayCompleted = selectedDay in s.completed
LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
item {
Panel {
H("Календарь тренировок")
Muted("Сегодня: $todayDay. Отметки выполнения сбрасываются каждый понедельник, а сам план сохраняется навсегда.")
Spacer(Modifier.height(12.dp))
days.chunked(4).forEach { row ->
Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
row.forEach { day ->
val isSelected = selectedDay == day
val isToday = day == todayDay
val isDone = day in s.completed
val isPlanned = day in s.planned || !s.dayPlans[day].isNullOrEmpty()
val cardColor = when {
isDone -> Color(0xFF10B981).copy(alpha = if (isSelected) 0.55f else 0.30f)
isPlanned -> Color(0xFF3B82F6).copy(alpha = if (isSelected) 0.55f else 0.30f)
isSelected -> Color.White.copy(alpha = 0.22f)
else -> Color.White.copy(alpha = 0.08f)
}
val borderColor = when {
isSelected -> Color.White
isToday -> Color(0xFFFBBF24)
isDone -> Color(0xFF34D399)
isPlanned -> Color(0xFF60A5FA)
else -> Color.Transparent
}
Surface(
color = cardColor,
shape = RoundedCornerShape(14.dp),
border = BorderStroke(if (isSelected || isToday) 2.dp else 1.dp, borderColor),
modifier = Modifier
.weight(1f)
.clickable { selectedDay = day }
) {
Column(
Modifier.padding(vertical = 12.dp).fillMaxWidth(),
horizontalAlignment = Alignment.CenterHorizontally
) {
Text(if (isToday) "$day •" else day, color = if (isToday) Color(0xFFFDE68A) else Color.White, fontWeight = FontWeight.Bold)
Text(
text = when {
isDone -> "Готово ✓"
isPlanned -> "План"
else -> "Отдых"
},
color = Color.White.copy(.88f),
fontSize = 10.sp
)
}
}
}
repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
}
}
HorizontalDivider(color = Color.White.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 8.dp))
Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
Column(Modifier.weight(1f)) {
Text(if (selectedDay == todayDay) "День: $selectedDay (Сегодня)" else "День: $selectedDay", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
Muted(if (dayExercises.isEmpty()) "Упражнений пока нет" else "Упражнений в плане: ${dayExercises.size}")
}
Button(onClick = { showPlanEditor = true }) {
Icon(Icons.Default.Edit, null, modifier = Modifier.size(16.dp))
Spacer(Modifier.width(5.dp))
Text(if (dayExercises.isEmpty()) "Добавить план" else "Изменить")
}
}
if (dayExercises.isNotEmpty()) {
Spacer(Modifier.height(8.dp))
OutlinedButton(onClick = { showApplyAllConfirm = true }, modifier = Modifier.fillMaxWidth()) {
Text("Применить ко всем дням", color = Color(0xFFA5B4FC))
}
}
if (dayExercises.isNotEmpty()) {
Spacer(Modifier.height(10.dp))
dayExercises.forEachIndexed { idx, ex ->
Surface(
color = if (ex.done) Color(0xFF10B981).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
shape = RoundedCornerShape(12.dp),
modifier = Modifier
.fillMaxWidth()
.padding(vertical = 3.dp)
.clickable {
val updatedList = dayExercises.toMutableList().apply {
this[idx] = ex.copy(done = !ex.done)
}
val newMap = s.dayPlans.toMutableMap().apply { put(selectedDay, updatedList) }
val allDone = updatedList.all { it.done }
var nextState = s.copy(dayPlans = newMap, planned = s.planned + selectedDay)
if (allDone && selectedDay !in s.completed) {
nextState = markWorkoutCompletedWithStreak(nextState, selectedDay)
}
update(nextState)
}
) {
Row(
verticalAlignment = Alignment.CenterVertically,
modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
) {
Checkbox(
checked = ex.done,
onCheckedChange = null
)
Spacer(Modifier.width(8.dp))
Column(Modifier.weight(1f)) {
Text(ex.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
val details = buildList {
if (ex.weight.isNotBlank()) add("${ex.weight} кг")
if (ex.sets.isNotBlank()) add("${ex.sets} подх.")
if (ex.reps.isNotBlank()) add("${ex.reps} повт.")
}.joinToString(" • ")
if (details.isNotBlank()) {
Text(details, color = Color(0xFF93C5FD), fontSize = 12.sp)
}
}
}
}
}
}
Spacer(Modifier.height(10.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
Button(
onClick = {
if (isDayCompleted) {
update(s.copy(completed = s.completed - selectedDay))
} else {
update(markWorkoutCompletedWithStreak(s.copy(planned = s.planned + selectedDay), selectedDay))
}
},
colors = ButtonDefaults.buttonColors(
containerColor = if (isDayCompleted) Color(0xFF10B981) else Color(0xFF6475FF)
),
modifier = Modifier.weight(1f)
) {
Icon(if (isDayCompleted) Icons.Default.CheckCircle else Icons.Default.Done, null)
Spacer(Modifier.width(6.dp))
Text(if (isDayCompleted) "Тренировка выполнена ✓" else "Завершить тренировку")
}
}
}
}
item {
RestTimerPanel()
}
item {
Panel {
H("Уведомления о тренировках")
Muted("Выбери любое удобное время суток (24-часовой формат) — придёт системное напоминание.")
Spacer(Modifier.height(10.dp))
Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
Column(Modifier.weight(1f)) {
Text(
text = if (s.reminder.isBlank()) "Не настроено" else "Ежедневно в ${s.reminder}",
color = Color.White,
fontWeight = FontWeight.Bold,
fontSize = 16.sp
)
Muted("Любые часы с 00:00 до 23:59")
}
Button(onClick = {
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
}
}
val parts = s.reminder.split(":")
val initH = parts.getOrNull(0)?.toIntOrNull() ?: 18
val initM = parts.getOrNull(1)?.toIntOrNull() ?: 0
TimePickerDialog(
context,
{ _, hourOfDay, minute ->
val formattedTime = String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minute)
scheduleDailyReminder(context, hourOfDay, minute)
update(s.copy(reminder = formattedTime))
},
initH,
initM,
true
).show()
}) {
Icon(Icons.Default.NotificationsActive, null, modifier = Modifier.size(18.dp))
Spacer(Modifier.width(6.dp))
Text("Выбрать время")
}
}
if (s.reminder.isNotBlank()) {
Spacer(Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
OutlinedButton(
onClick = {
ReminderReceiver().onReceive(context, Intent(context, ReminderReceiver::class.java))
},
modifier = Modifier.weight(1f)
) {
Text("Тест уведомления", color = Color.White, fontSize = 12.sp)
}
OutlinedButton(
onClick = {
cancelDailyReminder(context)
update(s.copy(reminder = ""))
},
modifier = Modifier.weight(1f)
) {
Text("Отключить", color = Color(0xFFFCA5A5), fontSize = 12.sp)
}
}
}
}
}
item {
Panel {
H("История тренировок")
if (s.logs.isEmpty()) Muted("Здесь появятся выполненные тренировки.")
else s.logs.take(15).forEach { Text("• $it", color = Color.White, modifier = Modifier.padding(vertical = 3.dp)) }
}
}
}
if (showPlanEditor) {
PlanEditorDialog(
day = selectedDay,
initialItems = dayExercises,
onDismiss = { showPlanEditor = false },
onSave = { items ->
val nextMap = s.dayPlans.toMutableMap()
val nextPlanned = s.planned.toMutableSet()
if (items.isEmpty()) {
nextMap.remove(selectedDay)
nextPlanned.remove(selectedDay)
} else {
nextMap[selectedDay] = items
nextPlanned.add(selectedDay)
}
update(s.copy(dayPlans = nextMap, planned = nextPlanned))
showPlanEditor = false
}
)
}
if (showApplyAllConfirm) {
ApplyAllConfirmDialog(
selectedDay = selectedDay,
onConfirm = {
val nextMap = s.dayPlans.toMutableMap()
val nextPlanned = s.planned.toMutableSet()
days.forEach { d ->
nextMap[d] = dayExercises.map { it.copy(done = (d == selectedDay && it.done)) }
nextPlanned.add(d)
}
update(s.copy(dayPlans = nextMap, planned = nextPlanned))
showApplyAllConfirm = false
},
onDismiss = { showApplyAllConfirm = false }
)
}
}
@Composable
private fun HealthScreen() {
var height by remember { mutableStateOf("") }
var weight by remember { mutableStateOf("") }
var age by remember { mutableStateOf("") }
var isBoy by remember { mutableStateOf(true) }
var mother by remember { mutableStateOf("") }
var father by remember { mutableStateOf("") }
val bmi = remember(height, weight) {
val h = height.replace(',', '.').toDoubleOrNull()?.div(100)
val w = weight.replace(',', '.').toDoubleOrNull()
if (h != null && w != null && h > 0 && w > 0) w / (h * h) else null
}
val growthPoints = remember(height, age, isBoy, mother, father) {
val curH = height.replace(',', '.').toDoubleOrNull()
val curAge = age.replace(',', '.').toDoubleOrNull()?.roundToInt()
if (curH != null && curH in 100.0..230.0 && curAge != null && curAge in 6..20) {
val endAge = if (isBoy) 19 else 17
val mH = mother.replace(',', '.').toDoubleOrNull()
val fH = father.replace(',', '.').toDoubleOrNull()
val geneticTarget = if (mH != null && fH != null && mH > 120 && fH > 120) {
(mH + fH + (if (isBoy) 13.0 else -13.0)) / 2.0
} else null
val list = mutableListOf<Pair<Int, Int>>()
var h = curH
for (y in curAge..endAge) {
list.add(y to h.roundToInt())
val defaultGain = if (isBoy) {
when (y) {
in 6..11 -> 5.5
12 -> 6.5
13 -> 7.5
14 -> 6.5
15 -> 4.5
16 -> 2.5
17 -> 1.2
18 -> 0.5
else -> 0.0
}
} else {
when (y) {
in 6..10 -> 5.5
11 -> 7.0
12 -> 6.5
13 -> 4.0
14 -> 2.0
15 -> 0.8
16 -> 0.3
else -> 0.0
}
}
val gain = if (geneticTarget != null && y < endAge) {
val remainingYears = (endAge - y).coerceAtLeast(1)
val neededPerYear = ((geneticTarget - h) / remainingYears).coerceIn(0.0, 9.0)
(defaultGain * 0.5 + neededPerYear * 0.5)
} else {
defaultGain
}
h += gain
}
list
} else emptyList()
}
LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
item {
Panel {
H("Калькулятор здоровья")
Muted("Введи данные, чтобы увидеть расчёт. Для подростков ИМТ оценивают с учётом возраста и пола — само число не является диагнозом.")
Spacer(Modifier.height(10.dp))
Field(height, { height = it }, "Текущий рост, см", true)
Spacer(Modifier.height(6.dp))
Field(weight, { weight = it }, "Вес, кг", true)
Spacer(Modifier.height(8.dp))
Text(bmi?.let { "Твоё значение ИМТ: ${"%.1f".format(it)}" } ?: "Заполни рост и вес для расчёта.", color = Color.White, fontWeight = FontWeight.SemiBold)
Muted("Не используй это число для самостоятельных выводов о здоровье или изменения питания. При вопросах обсуди результат с врачом.")
}
}
item {
Panel {
H("График и прогноз роста")
Muted("Укажи текущий рост выше, возраст и (по желанию) рост родителей — приложение построит ориентировочный график по годам.")
Spacer(Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
Surface(
color = if (isBoy) Color(0xFF6475FF) else Color.White.copy(.12f),
shape = RoundedCornerShape(12.dp),
modifier = Modifier.weight(1f).clickable { isBoy = true }
) { Text("Мальчик", color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp)) }
Surface(
color = if (!isBoy) Color(0xFF6475FF) else Color.White.copy(.12f),
shape = RoundedCornerShape(12.dp),
modifier = Modifier.weight(1f).clickable { isBoy = false }
) { Text("Девочка", color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(10.dp)) }
}
Spacer(Modifier.height(8.dp))
Field(age, { age = it }, "Возраст, лет (от 6 до 20)", true)
Spacer(Modifier.height(6.dp))
Field(mother, { mother = it }, "Рост мамы, см (необязательно)", true)
Spacer(Modifier.height(6.dp))
Field(father, { father = it }, "Рост папы, см (необязательно)", true)
if (growthPoints.isNotEmpty()) {
Spacer(Modifier.height(14.dp))
val startH = growthPoints.first().second
val endH = growthPoints.last().second
val totalGain = (endH - startH).coerceAtLeast(0)
Text("Ориентир к ${growthPoints.last().first} годам: ~$endH см (+$totalGain см)", color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold, fontSize = 15.sp)
Spacer(Modifier.height(10.dp))
val maxH = growthPoints.maxOf { it.second }.toFloat()
val minH = (growthPoints.minOf { it.second } - 10).toFloat()
Row(
modifier = Modifier.fillMaxWidth().height(155.dp).background(Color.Black.copy(.2f), RoundedCornerShape(14.dp)).padding(10.dp),
horizontalArrangement = Arrangement.spacedBy(4.dp),
verticalAlignment = Alignment.Bottom
) {
growthPoints.takeLast(8).forEach { (yr, hVal) ->
val fraction = ((hVal - minH) / (maxH - minH).coerceAtLeast(1f)).coerceIn(0.2f, 1f)
Column(
modifier = Modifier.weight(1f),
horizontalAlignment = Alignment.CenterHorizontally
) {
Text("$hVal", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
Spacer(Modifier.height(3.dp))
Box(
modifier = Modifier
.fillMaxWidth()
.height((95 * fraction).dp)
.background(
Brush.verticalGradient(listOf(Color(0xFF818CF8), Color(0xFF4F46E5))),
RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
)
)
Spacer(Modifier.height(4.dp))
Text("${yr}л", color = Color.White.copy(.75f), fontSize = 9.sp)
}
}
}
Spacer(Modifier.height(8.dp))
Muted("График показывает усреднённые темпы роста. Реальный рост зависит от генетики, сна и питания и не заменяет консультацию врача.")
} else {
Spacer(Modifier.height(8.dp))
Muted("Введи «Текущий рост» (в верхнем блоке) и «Возраст», чтобы увидеть график по годам.")
}
}
}
}
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsScreen(s: AppState, update: (AppState) -> Unit) {
val catalogOptions = remember(s.customWorkout, s.favorites) {
val priority = (s.customWorkout + s.favorites).toList()
val allNames = exerciseList.map { it.name }
val rest = allNames.filter { it !in priority }
priority + rest
}
var exercise by remember(catalogOptions) { mutableStateOf(catalogOptions.firstOrNull() ?: "Отжимания от пола") }
var weight by remember { mutableStateOf("") }
var reps by remember { mutableStateOf("") }
val analysis = remember(weight, reps) {
val w = weight.replace(',', '.').toDoubleOrNull()
val r = reps.replace(',', '.').toIntOrNull()
if (w != null && r != null && w >= 0 && r > 0) {
when {
r < 6 -> Triple(
"Вес слишком тяжёлый ($r повт.) — снизь рабочий вес на 10–15% и делай больше повторений для безопасной техники.",
Color(0xFFFCA5A5),
"Тяжело"
)
r in 6..12 -> Triple(
"Отличный рабочий вес ($r повт.) — оптимальная нагрузка для роста силы и выносливости.",
Color(0xFF86EFAC),
"Оптимально"
)
else -> Triple(
"Вес уже лёгкий ($r повт.) — можно плавно увеличить рабочий вес на 1–2.5 кг в следующей тренировке.",
Color(0xFF93C5FD),
"Легко"
)
}
} else null
}
LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
item {
Panel {
H("Мои результаты")
Muted("Выбери любое упражнение из каталога, введи вес и повторения — приложение подскажет, подходит ли нагрузка.")
Spacer(Modifier.height(8.dp))
var expanded by remember { mutableStateOf(false) }
ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
OutlinedTextField(
value = exercise,
onValueChange = {},
readOnly = true,
label = { Text("Упражнение из каталога") },
trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
modifier = Modifier.menuAnchor().fillMaxWidth(),
colors = OutlinedTextFieldDefaults.colors(
focusedTextColor = Color.White, unfocusedTextColor = Color.White,
focusedLabelColor = Color.White, unfocusedLabelColor = Color.White.copy(.7f),
focusedBorderColor = Color.White, unfocusedBorderColor = Color.White.copy(.35f)
)
)
ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
catalogOptions.forEach { name ->
val tag = when {
name in s.customWorkout -> " ★ Моя тренировка"
name in s.favorites -> " ♥ Избранное"
else -> ""
}
DropdownMenuItem(
text = { Text(name + tag) },
onClick = { exercise = name; expanded = false }
)
}
}
}
Spacer(Modifier.height(6.dp))
Field(weight, { weight = it }, "Рабочий вес, кг (0 если без веса)", true)
Spacer(Modifier.height(6.dp))
Field(reps, { reps = it }, "Количество повторений", true)
if (analysis != null) {
Spacer(Modifier.height(10.dp))
Surface(
color = analysis.second.copy(alpha = 0.16f),
shape = RoundedCornerShape(14.dp),
border = BorderStroke(1.dp, analysis.second.copy(alpha = 0.5f)),
modifier = Modifier.fillMaxWidth()
) {
Column(Modifier.padding(12.dp)) {
Text("Оценка нагрузки: ${analysis.third}", color = analysis.second, fontWeight = FontWeight.Bold, fontSize = 14.sp)
Spacer(Modifier.height(4.dp))
Text(analysis.first, color = Color.White, fontSize = 13.sp)
}
}
}
Spacer(Modifier.height(10.dp))
Button(onClick = {
if (weight.isNotBlank() && reps.isNotBlank()) {
val badge = analysis?.third?.let { " [$it]" } ?: ""
update(s.copy(results = listOf("$exercise • $weight кг × $reps повт.$badge") + s.results))
weight = ""; reps = ""
}
}, modifier = Modifier.fillMaxWidth()) { Text("Сохранить результат") }
}
}
item {
Panel {
H("История результатов")
if (s.results.isEmpty()) Muted("Пока нет записей.")
else s.results.forEach { Text("• $it", color = Color.White, modifier = Modifier.padding(vertical = 4.dp)) }
}
}
}
}
@Composable
private fun CatalogScreen(s: AppState, update: (AppState) -> Unit, group: String?, choose: (String?) -> Unit, open: (Exercise) -> Unit) {
    val showing = group ?: "Группы мышц"
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
        item {
            Panel {
                H(showing)
                Muted(if (group == null) "Выбери группу мышц, чтобы посмотреть упражнения." else "Нажми на упражнение, чтобы открыть описание и инструкцию.")
                if (group != null) TextButton(onClick = { choose(null) }) { Text("← Все группы", color = Color.White) }
            }
        }
        if (group == null) {
            items(groups) { g ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { choose(g) }) {
                        Text(g, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Text("${exerciseList.count { it.group == g }} упражн.", color = Color.White.copy(.7f))
                        Text(" ›", color = Color.White, fontSize = 20.sp)
                    }
                }
            }
            item {
                Panel {
                    H("Избранное и моя тренировка")
                    Muted("Избранное: ${s.favorites.size} • В моей тренировке: ${s.customWorkout.size}")
                }
            }
        } else {
            val list = if (group == "Избранное") exerciseList.filter { it.name in s.favorites } else exerciseList.filter { it.group == group }
            items(list) { ex ->
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { open(ex) }) {
                            Text(ex.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Muted(ex.description)
                        }
                        IconButton(onClick = { update(s.copy(customWorkout = s.customWorkout + ex.name)) }) {
                            Text("+", color = Color(0xFF9FAAFF), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseDetail(ex: Exercise, s: AppState, back: () -> Unit, fav: (String) -> Unit, add: (String) -> Unit, isFav: Boolean, isAdded: Boolean) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = back) { Text("← Назад", color = Color.White) }
        Panel {
            Box(Modifier.fillMaxWidth().height(150.dp).background(Brush.linearGradient(listOf(Color(0xFF475569), Color(0xFF312E81))), RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Favorite, null, tint = Color.White.copy(.9f), modifier = Modifier.size(64.dp))
            }
            Spacer(Modifier.height(14.dp))
            H(ex.name)
            Muted(ex.group)
            Spacer(Modifier.height(10.dp))
            Text(ex.description, color = Color.White)
            Spacer(Modifier.height(12.dp))
            H("Как выполнять")
            Text(ex.steps, color = Color.White, lineHeight = 24.sp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { fav(ex.name) }, modifier = Modifier.weight(1f)) {
                    Icon(if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null)
                    Spacer(Modifier.width(5.dp)); Text(if (isFav) "В избранном" else "В избранное")
                }
                Button(onClick = { add(ex.name) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(5.dp)); Text(if (isAdded) "Добавлено" else "В тренировку")
                }
            }
            Spacer(Modifier.height(8.dp))
            Muted("Выполняй движения без боли и рывков. При освоении техники попроси тренера или другого квалифицированного взрослого помочь.")
        }
    }
}

@Composable
private fun SettingsScreen(s: AppState, update: (AppState) -> Unit, back: () -> Unit) {
    var c1 by remember(s.color1) { mutableStateOf(s.color1) }
    var c2 by remember(s.color2) { mutableStateOf(s.color2) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = back) { Text("← Назад", color = Color.White) }
        Panel {
            H("Оформление")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Жидкое стекло", Modifier.weight(1f), color = Color.White)
                Switch(checked = s.glass, onCheckedChange = { update(s.copy(glass = it)) })
            }
            Muted("Выключи переключатель, чтобы использовать обычный градиент.")
            Spacer(Modifier.height(12.dp))
            Field(c1, { c1 = it }, "Первый цвет HEX")
            Spacer(Modifier.height(6.dp))
            Field(c2, { c2 = it }, "Второй цвет HEX")
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(70.dp).background(Brush.linearGradient(listOf(parseColor(c1, Color.Blue), parseColor(c2, Color.Magenta))), RoundedCornerShape(16.dp)))
            Spacer(Modifier.height(8.dp))
            Button(onClick = { update(s.copy(color1 = c1, color2 = c2)) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить цвета") }
            OutlinedButton(onClick = { update(s.copy(glass = true, color1 = "#5865F2", color2 = "#A855F7")) }, modifier = Modifier.fillMaxWidth()) { Text("Вернуть стандартную тему") }
        }
    }
}
