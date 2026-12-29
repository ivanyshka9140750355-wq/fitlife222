package com.fitlife.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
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
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Напоминания о запланированных тренировках"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

private data class Exercise(val name: String, val group: String, val description: String, val steps: String)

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
    val planned: Set<String> = emptySet(),
    val completed: Set<String> = emptySet(),
    val favorites: Set<String> = emptySet(),
    val customWorkout: Set<String> = emptySet(),
    val logs: List<String> = emptyList(),
    val results: List<String> = emptyList(),
    val glass: Boolean = true,
    val color1: String = "#5865F2",
    val color2: String = "#A855F7",
    val reminder: String = ""
) {
    fun json(): String {
        val o = JSONObject()
        fun putSet(k: String, s: Set<String>) { o.put(k, JSONArray(s.toList())) }
        putSet("planned", planned); putSet("completed", completed); putSet("favorites", favorites); putSet("custom", customWorkout)
        o.put("logs", JSONArray(logs)); o.put("results", JSONArray(results)); o.put("glass", glass)
        o.put("c1", color1); o.put("c2", color2); o.put("reminder", reminder)
        return o.toString()
    }
    companion object {
        fun parse(s: String?): AppState {
            if (s.isNullOrBlank()) return AppState()
            return try {
                val o = JSONObject(s)
                fun set(k: String) = buildSet { val a = o.optJSONArray(k) ?: JSONArray(); for (i in 0 until a.length()) add(a.getString(i)) }
                fun list(k: String) = buildList { val a = o.optJSONArray(k) ?: JSONArray(); for (i in 0 until a.length()) add(a.getString(i)) }
                AppState(
                    set("planned"), set("completed"), set("favorites"), set("custom"), list("logs"), list("results"),
                    o.optBoolean("glass", true), o.optString("c1", "#5865F2"), o.optString("c2", "#A855F7"), o.optString("reminder", "")
                )
            } catch (_: Exception) { AppState() }
        }
    }
}

@Composable
private fun FitLifeApp(context: Context) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(AppState()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        state = AppState.parse(context.dataStore.data.first()[DATA_KEY]); loaded = true
    }
    fun update(s: AppState) { state = s; scope.launch { context.dataStore.edit { it[DATA_KEY] = s.json() } } }
    var tab by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var selectedExercise by remember { mutableStateOf<Exercise?>(null) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    val c1 = parseColor(state.color1, Color(0xFF5865F2))
    val c2 = parseColor(state.color2, Color(0xFFA855F7))
    val bg = Brush.linearGradient(listOf(c1.copy(alpha = if (state.glass) .22f else 1f), c2.copy(alpha = if (state.glass) .18f else 1f)))
    MaterialTheme(colorScheme = lightColorScheme(primary = c1, secondary = c2)) {
        Box(Modifier.fillMaxSize().background(if (state.glass) Brush.linearGradient(listOf(Color(0xFF101426), Color(0xFF20213B), Color(0xFF111827))) else bg)) {
            if (!loaded) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
            else if (settings) {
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
Используйте код с осторожностью.
Text("Твой тренировочный дневник", color = Color.White.copy(.7f), fontSize = 13.sp)
}
Box {
IconButton(onClick = { menu = true }) { Icon(Icons.Default.Menu, "Меню", tint = Color.White) }
DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
DropdownMenuItem(text = { Text("Настройки оформления") }, onClick = { menu = false; settings = true }, leadingIcon = { Icon(Icons.Default.Palette, null) })
DropdownMenuItem(text = { Text("Избранное") }, onClick = { menu = false; tab = 3; selectedGroup = "Избранное" }, leadingIcon = { Icon(Icons.Default.Favorite, null) })
}
}
}
Spacer(Modifier.height(16.dp))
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
border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(.15f))
) {
Column(Modifier.padding(16.dp), content = content)
}
}
@Composable
private fun H(text: String) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White) }
@Composable
private fun Muted(text: String) { Text(text, color = Color.White.copy(.72f), fontSize = 13.sp) }
@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, numeric: Boolean = false) {
OutlinedTextField(
value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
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
private fun PlanScreen(s: AppState, update: (AppState) -> Unit) {
var reminder by remember(s.reminder) { mutableStateOf(s.reminder) }
LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
item {
Panel {
H("Мой план на неделю"); Muted("Нажми на день, чтобы назначить или убрать тренировку.")
Spacer(Modifier.height(12.dp))
days.chunked(4).forEach { row ->
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
row.forEach { day ->
val active = day in s.planned
Surface(
color = if (active) Color(0xFF6475FF) else Color.White.copy(.10f),
shape = RoundedCornerShape(14.dp),
modifier = Modifier.weight(1f).clickable {
val next = s.planned.toMutableSet().apply { if (active) remove(day) else add(day) }
update(s.copy(planned = next))
}
) {
Column(Modifier.padding(vertical = 14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
Text(day, color = Color.White, fontWeight = FontWeight.Bold)
Text(if (active) "Тренировка" else "—", color = Color.White.copy(.8f), fontSize = 10.sp)
}
}
}
repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
}
}
Spacer(Modifier.height(8.dp))
Muted("Отмечай занятие выполненным после тренировки.")
s.planned.sortedBy { days.indexOf(it) }.forEach { day ->
Row(verticalAlignment = Alignment.CenterVertically) {
Text(day, Modifier.weight(1f), color = Color.White)
Checkbox(checked = day in s.completed, onCheckedChange = { checked ->
val done = s.completed.toMutableSet().apply { if (checked) add(day) else remove(day) }
val logs = if (checked) listOf("$day — выполнено") + s.logs else s.logs
update(s.copy(completed = done, logs = logs))
})
Text("Выполнено", color = Color.White.copy(.8f), fontSize = 12.sp)
}
}
}
}
item {
Panel {
H("Напоминание"); Muted("Выбери удобное время с 18:00 до 21:00. В этой версии время сохраняется как настройка; системное расписание уведомлений будет добавлено в следующем обновлении.")
Spacer(Modifier.height(8.dp))
Field(reminder, { reminder = it }, "Время, например 19:00")
Button(onClick = { update(s.copy(reminder = reminder)) }, modifier = Modifier.fillMaxWidth()) { Text("Сохранить время") }
}
}
item {
Panel {
H("История тренировок")
if (s.logs.isEmpty()) Muted("Здесь появятся выполненные тренировки.")
else s.logs.forEach { Text("• $it", color = Color.White, modifier = Modifier.padding(vertical = 3.dp)) }
}
}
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
text = { Text("$name$tag") },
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
border = androidx.compose.foundation.BorderStroke(1.dp, analysis.second.copy(alpha = 0.5f)),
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
