package com.haamo.gymtracker

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val Green = Color(0xFF39E75F)
private val Dark = Color(0xFF080A0B)
private val Card = Color(0xFF141819)
private val Muted = Color(0xFF9AA3A5)

data class Food(
    val id: Long,
    val name: String,
    val meal: String,
    val calories: Int,
    val protein: Int,
    val carbs: Int,
    val fat: Int,
    val date: String
)

data class Exercise(
    val name: String,
    val sets: Int,
    val reps: String,
    val weight: String
)

class GymStore(context: Context) {
    private val prefs = context.getSharedPreferences("gym_tracker", Context.MODE_PRIVATE)
    private fun today() = LocalDate.now().toString()

    var bodyWeight by mutableStateOf(prefs.getFloat("weight", 41f))
        private set
    var calorieGoal by mutableStateOf(prefs.getInt("calorieGoal", 3000))
        private set
    var proteinGoal by mutableStateOf(prefs.getInt("proteinGoal", 130))
        private set
    var water by mutableStateOf(prefs.getFloat("water_${today()}", 0f))
        private set

    var foods by mutableStateOf(loadFoods())
        private set

    // Exercise completion + workout timer, scoped per day so they persist
    // across tab switches and app restarts, and reset automatically on a new day.
    var doneExercises by mutableStateOf(loadDoneExercises())
        private set
    var workoutSeconds by mutableStateOf(prefs.getInt("seconds_${today()}", 0))
        private set

    val todayFoods: List<Food>
        get() = foods.filter { it.date == today() }

    fun setWeight(v: Float) {
        bodyWeight = v
        prefs.edit().putFloat("weight", v).apply()
    }

    fun updateCalorieGoal(v: Int) {
        calorieGoal = v
        prefs.edit().putInt("calorieGoal", v).apply()
    }

    fun updateProteinGoal(v: Int) {
        proteinGoal = v
        prefs.edit().putInt("proteinGoal", v).apply()
    }

    fun addWater(delta: Float) {
        water = (water + delta).coerceAtLeast(0f)
        prefs.edit().putFloat("water_${today()}", water).apply()
    }

    fun resetWater() {
        water = 0f
        prefs.edit().putFloat("water_${today()}", 0f).apply()
    }

    fun addFood(food: Food) {
        foods = foods + food
        saveFoods()
    }

    fun removeFood(id: Long) {
        foods = foods.filterNot { it.id == id }
        saveFoods()
    }

    fun toggleExercise(name: String) {
        doneExercises = if (doneExercises.contains(name)) {
            doneExercises - name
        } else {
            doneExercises + name
        }
        prefs.edit().putString("done_${today()}", doneExercises.joinToString("|")).apply()
    }

    fun updateWorkoutSeconds(v: Int) {
        workoutSeconds = v
        prefs.edit().putInt("seconds_${today()}", v).apply()
    }

    private fun loadDoneExercises(): Set<String> {
        val raw = prefs.getString("done_${today()}", "") ?: ""
        return if (raw.isBlank()) emptySet() else raw.split("|").toSet()
    }

    private fun saveFoods() {
        val raw = foods.joinToString("\n") {
            listOf(it.id, it.name, it.meal, it.calories, it.protein, it.carbs, it.fat, it.date)
                .joinToString("|")
        }
        prefs.edit().putString("foods", raw).apply()
    }

    private fun loadFoods(): List<Food> {
        val raw = prefs.getString("foods", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull {
            val p = it.split("|")
            // Accept both the old 7-field format (pre-dates) and new 8-field format,
            // so upgrading the app doesn't wipe out previously logged meals.
            // Legacy entries without a date are treated as logged "today".
            when (p.size) {
                8 -> runCatching {
                    Food(p[0].toLong(), p[1], p[2], p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7])
                }.getOrNull()
                7 -> runCatching {
                    Food(p[0].toLong(), p[1], p[2], p[3].toInt(), p[4].toInt(), p[5].toInt(), p[6].toInt(), today())
                }.getOrNull()
                else -> null
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = GymStore(this)
        setContent { GymTrackerApp(store) }
    }
}

@Composable
fun GymTrackerApp(store: GymStore) {
    var tab by remember { mutableStateOf(0) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Green,
            background = Dark,
            surface = Card,
            onPrimary = Color.Black
        )
    ) {
        Scaffold(
            containerColor = Dark,
            bottomBar = {
                NavigationBar(containerColor = Color(0xFF0D1011)) {
                    val items = listOf(
                        "Home" to Icons.Default.Home,
                        "Workout" to Icons.Default.FitnessCenter,
                        "Nutrition" to Icons.Default.Restaurant,
                        "Progress" to Icons.Default.BarChart,
                        "Profile" to Icons.Default.Person
                    )
                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { Icon(item.second, contentDescription = item.first) },
                            label = { Text(item.first, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Green,
                                selectedTextColor = Green,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                when (tab) {
                    0 -> HomeScreen(store) { tab = 1 }
                    1 -> WorkoutScreen(store)
                    2 -> NutritionScreen(store)
                    3 -> ProgressScreen(store)
                    else -> ProfileScreen(store)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(store: GymStore, openWorkout: () -> Unit) {
    val calories = store.todayFoods.sumOf { it.calories }
    val protein = store.todayFoods.sumOf { it.protein }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Welcome back,", color = Color.White, fontSize = 18.sp)
            Text("Haamo! 🔥", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF102616)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Today's workout", color = Muted)
                        Text("CHEST & SHOULDER 💪", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Button(onClick = openWorkout) { Text("View") }
                }
            }
        }
        item {
            Text("Today's Overview", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard("Calories", "$calories / ${store.calorieGoal}", "kcal", Modifier.weight(1f))
                MetricCard("Protein", "$protein / ${store.proteinGoal}", "g", Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard("Weight", "%.1f".format(store.bodyWeight), "kg", Modifier.weight(1f))
                MetricCard("Water", "%.1f / 3.0".format(store.water), "L", Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Card)) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("💧 Log water", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { store.addWater(0.25f) }) { Text("+0.25L") }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { store.addWater(0.5f) }) { Text("+0.5L") }
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = { store.resetWater() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset water", tint = Muted)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Card)) {
                Column(Modifier.padding(18.dp)) {
                    Text("Quick actions", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("🍽️ Add food from the Nutrition tab", color = Color.White)
                    Text("🏋️ Complete today's exercises", color = Color.White)
                    Text("💧 Track your water intake", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun MetricCard(title: String, value: String, unit: String, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = Card)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Muted, fontSize = 13.sp)
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(unit, color = Green, fontSize = 12.sp)
        }
    }
}

private val defaultExercises = listOf(
    Exercise("Barbell Bench Press", 4, "8–10", "60 kg"),
    Exercise("Incline Dumbbell Press", 4, "8–12", "20 kg"),
    Exercise("Dumbbell Shoulder Press", 4, "8–12", "18 kg"),
    Exercise("Lateral Raises", 3, "12–15", "6 kg"),
    Exercise("Push Ups", 3, "Failure", "Bodyweight"),
    Exercise("Cable Fly", 3, "12–15", "12 kg")
)

@Composable
fun WorkoutScreen(store: GymStore) {
    val exercises = defaultExercises
    // Checkbox state and elapsed seconds live in GymStore, not local `remember`,
    // so they survive switching tabs (Compose disposes this screen's state
    // whenever the bottom nav moves away from Workout).
    var seconds by remember { mutableIntStateOf(store.workoutSeconds) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running) {
            kotlinx.coroutines.delay(1000)
            seconds++
            store.updateWorkoutSeconds(seconds)
        }
    }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Workout", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("Today", color = Green, fontWeight = FontWeight.Bold)
            Text("Exercises", color = Muted)
            Text("History", color = Muted)
        }
        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(exercises.indices.toList()) { i ->
                val e = exercises[i]
                val done = store.doneExercises.contains(e.name)
                Card(colors = CardDefaults.cardColors(containerColor = Card)) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(30.dp).clip(CircleShape)
                                .background(if (done) Green else Muted.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${i + 1}", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.name, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${e.sets} sets  •  ${e.reps} reps  •  ${e.weight}", color = Muted)
                        }
                        Checkbox(
                            checked = done,
                            onCheckedChange = { store.toggleExercise(e.name) },
                            colors = CheckboxDefaults.colors(checkedColor = Green)
                        )
                    }
                }
            }
        }

        Text(
            "%02d:%02d".format(seconds / 60, seconds % 60),
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = { running = !running },
                colors = ButtonDefaults.buttonColors(containerColor = Green)
            ) {
                Text(if (running) "PAUSE TIMER" else "START WORKOUT", color = Color.Black)
            }
            OutlinedButton(
                enabled = !running && seconds > 0,
                onClick = {
                    seconds = 0
                    store.updateWorkoutSeconds(0)
                },
                modifier = Modifier.width(100.dp)
            ) {
                Text("Reset")
            }
        }
    }
}

@Composable
fun NutritionScreen(store: GymStore) {
    var showAdd by remember { mutableStateOf(false) }
    val calories = store.todayFoods.sumOf { it.calories }
    val protein = store.todayFoods.sumOf { it.protein }
    val carbs = store.todayFoods.sumOf { it.carbs }
    val fat = store.todayFoods.sumOf { it.fat }

    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Nutrition", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color.White)
        }
        Spacer(Modifier.height(14.dp))

        Card(colors = CardDefaults.cardColors(containerColor = Card)) {
            Column(Modifier.padding(18.dp)) {
                Text("$calories / ${store.calorieGoal} kcal", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (calories.toFloat() / store.calorieGoal).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = Green
                )
                Spacer(Modifier.height(12.dp))
                Text("Protein $protein/${store.proteinGoal} g", color = Green)
                Text("Carbs $carbs g  •  Fat $fat g", color = Muted)
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Meals", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Button(onClick = { showAdd = true }) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Add Food")
            }
        }

        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(store.todayFoods, key = { it.id }) { food ->
                Card(colors = CardDefaults.cardColors(containerColor = Card)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(food.name, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${food.meal} • ${food.protein}g protein • ${food.carbs}g carbs • ${food.fat}g fat", color = Muted, fontSize = 12.sp)
                        }
                        Text("${food.calories} kcal", color = Green, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { store.removeFood(food.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B))
                        }
                    }
                }
            }
        }
    }

    if (showAdd) AddFoodDialog(store) { showAdd = false }
}

@Composable
fun AddFoodDialog(store: GymStore, close: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var meal by remember { mutableStateOf("Snack") }
    var calories by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Add Food") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(name, { name = it }, label = { Text("Food name") }, singleLine = true)
                TextField(meal, { meal = it }, label = { Text("Meal") }, singleLine = true)
                NumberField("Calories (kcal)", calories) { calories = it }
                NumberField("Protein (g)", protein) { protein = it }
                NumberField("Carbs (g)", carbs) { carbs = it }
                NumberField("Fat (g)", fat) { fat = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val c = calories.toIntOrNull() ?: 0
                    store.addFood(
                        Food(
                            System.currentTimeMillis(),
                            name.ifBlank { "Food" },
                            meal,
                            c,
                            protein.toIntOrNull() ?: 0,
                            carbs.toIntOrNull() ?: 0,
                            fat.toIntOrNull() ?: 0,
                            LocalDate.now().toString()
                        )
                    )
                    close()
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } }
    )
}

@Composable
fun NumberField(label: String, value: String, onValue: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = { onValue(it.filter(Char::isDigit)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

@Composable
fun ProgressScreen(store: GymStore) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Progress", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Card)) {
            Column(Modifier.padding(20.dp)) {
                Text("Current weight", color = Muted)
                Text("%.1f kg".format(store.bodyWeight), color = Green, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Text("Goal: 70 kg", color = Color.White, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { ((store.bodyWeight - 41f) / (70f - 41f)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = Green
                )
                Spacer(Modifier.height(8.dp))
                Text("Keep tracking your weight weekly. Consistency matters more than daily fluctuations.", color = Muted)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Card)) {
            Column(Modifier.padding(20.dp)) {
                Text("6-month focus", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Progressive overload • Calorie surplus • Protein • Sleep • Recovery", color = Muted)
            }
        }
    }
}

@Composable
fun ProfileScreen(store: GymStore) {
    var weight by remember { mutableStateOf(store.bodyWeight.toString()) }
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text("Profile", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text("Body weight", color = Muted)
        TextField(
            value = weight,
            onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
        Spacer(Modifier.height(10.dp))
        Button(onClick = { weight.toFloatOrNull()?.let(store::setWeight) }) {
            Text("Save weight")
        }

        Spacer(Modifier.height(24.dp))
        Text("Daily calorie goal", color = Muted)
        var calorieGoal by remember(store.calorieGoal) { mutableStateOf(store.calorieGoal.toString()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = calorieGoal,
                onValueChange = { calorieGoal = it.filter(Char::isDigit) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { calorieGoal.toIntOrNull()?.let(store::updateCalorieGoal) }) {
                Text("Save")
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Daily protein goal (g)", color = Muted)
        var proteinGoal by remember(store.proteinGoal) { mutableStateOf(store.proteinGoal.toString()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = proteinGoal,
                onValueChange = { proteinGoal = it.filter(Char::isDigit) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { proteinGoal.toIntOrNull()?.let(store::updateProteinGoal) }) {
                Text("Save")
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("App version 1.0.0", color = Muted)
    }
}
