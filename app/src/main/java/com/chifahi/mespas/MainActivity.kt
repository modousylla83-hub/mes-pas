package com.chifahi.mespas

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val FR = Locale.FRENCH
private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", FR)
private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM", FR)

/** Tout ce que l'écran affiche, lu d'un coup dans le stockage. */
data class Snap(
    val today: Int, val goal: Int, val hours: IntArray, val night: Int,
    val km: Double, val kcal: Int, val minutes: Int,
    val week: List<Pair<LocalDate, Int>>, val month: List<Pair<LocalDate, Int>>,
    val weekTotal: Int, val avg7: Int, val avg30: Int,
    val best: Pair<LocalDate, Int>?, val streak: Int, val stride: Double
)

fun snap(s: StepStore): Snap {
    val t = LocalDate.now()
    val steps = s.total(t)
    return Snap(
        today = steps, goal = s.goal, hours = s.hours(t), night = s.night(t),
        km = s.km(steps), kcal = s.kcal(steps), minutes = s.minutes(steps),
        week = (6 downTo 0).map { t.minusDays(it.toLong()) }.map { it to s.total(it) },
        month = (0 until 30).map { t.minusDays(it.toLong()) }.map { it to s.total(it) },
        weekTotal = s.weekTotal(), avg7 = s.average(7), avg30 = s.average(30),
        best = s.best(), streak = s.streak(), stride = s.strideM
    )
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = StepStore(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = C.Mint, background = C.Bg1)) {
                App(store)
            }
        }
    }
}

fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_LONG).show()

@Composable
fun App(store: StepStore) {
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf(snap(store)) }
    var counting by remember { mutableStateOf(false) }

    // Permissions : activité physique + notifications, puis démarrage du compteur
    val askPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        counting = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED
        if (counting) StepService.start(ctx)
    }
    LaunchedEffect(Unit) {
        val need = mutableListOf(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = need.filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) { counting = true; StepService.start(ctx) }
        else askPerms.launch(missing.toTypedArray())
    }
    // Mise à jour de l'écran toutes les 3 secondes
    LaunchedEffect(Unit) {
        while (true) {
            data = withContext(Dispatchers.Default) { snap(store) }
            delay(3000)
        }
    }

    Box(Modifier.fillMaxSize().background(BgBrush)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> TodayScreen(data, counting)
                    1 -> HistoryScreen(data)
                    2 -> CompareScreen(store)
                    else -> SettingsScreen(store) { data = snap(store) }
                }
            }
            NavigationBar(containerColor = C.Bg1.copy(alpha = 0.95f), tonalElevation = 0.dp) {
                val items = listOf(
                    Triple("Aujourd'hui", Icons.Filled.Home, 0),
                    Triple("Historique", Icons.Filled.DateRange, 1),
                    Triple("Comparer", Icons.Filled.Favorite, 2),
                    Triple("Réglages", Icons.Filled.Settings, 3)
                )
                items.forEach { (label, icon, i) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = C.Bg1, selectedTextColor = C.Mint,
                            indicatorColor = C.Mint, unselectedIconColor = C.Sub, unselectedTextColor = C.Sub
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun Screen(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun Header(title: String, sub: String) {
    Text(sub.replaceFirstChar { it.uppercase() }, color = C.Sub, fontSize = 14.sp)
    Text(title, color = C.Text, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
}

// ===================== AUJOURD'HUI =====================
@Composable
fun TodayScreen(d: Snap, counting: Boolean) {
    Screen {
        val hello = when (LocalTime.now().hour) {
            in 5..11 -> "Bonjour 👋"
            in 12..17 -> "Bon après-midi ☀️"
            in 18..21 -> "Bonsoir 🌇"
            else -> "Bonne nuit 🌙"
        }
        Header(hello, LocalDate.now().format(DAY))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(if (counting) C.Mint else C.Pink)
            Spacer(Modifier.width(6.dp))
            Text(
                if (counting) "Compteur actif jour et nuit" else "Autorisez « Activité physique »",
                color = if (counting) C.Mint else C.Pink, fontSize = 13.sp
            )
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            StepRing(d.today, d.goal)
        }
        RowGap {
            StatTile("📍", String.format(FR, "%.2f", d.km), "kilomètres", C.Cyan, Modifier.weight(1f))
            StatTile("🔥", fmt(d.kcal), "calories", C.Orange, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        RowGap {
            StatTile("⏱️", "${d.minutes} min", "temps actif", C.Mint, Modifier.weight(1f))
            StatTile("🌙", fmt(d.night), "pas de nuit", C.Violet, Modifier.weight(1f))
        }

        SectionTitle("Heure par heure")
        GlassCard {
            Column {
                Bars(d.hours, List(24) { if (it % 6 == 0) "${it}h" else "" },
                    highlight = LocalTime.now().hour, nightMode = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Legend(C.Mint, "Jour"); Legend(C.Violet, "Nuit (22 h – 6 h)"); Legend(C.Yellow, "Maintenant")
                }
            }
        }

        SectionTitle("Cette semaine")
        GlassCard {
            Column {
                Bars(d.week.map { it.second }.toIntArray(),
                    d.week.map { it.first.dayOfWeek.getDisplayName(TextStyle.SHORT, FR).take(3) },
                    highlight = 6, goal = d.goal)
                Spacer(Modifier.height(8.dp))
                Legend(C.Pink, "Ligne = objectif de ${fmt(d.goal)} pas")
            }
        }

        SectionTitle("Records")
        RowGap {
            StatTile("🏆", d.best?.let { fmt(it.second) } ?: "—",
                d.best?.let { "meilleur jour · " + it.first.format(SHORT) } ?: "meilleur jour",
                C.Yellow, Modifier.weight(1f))
            StatTile("⚡", "${d.streak} j", "objectif de suite", C.Pink, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        RowGap {
            StatTile("📅", fmt(d.weekTotal), "pas cette semaine", C.Cyan, Modifier.weight(1f))
            StatTile("📈", fmt(d.avg7), "moyenne 7 jours", C.Mint, Modifier.weight(1f))
        }
    }
}

// ===================== HISTORIQUE =====================
@Composable
fun HistoryScreen(d: Snap) {
    Screen {
        Header("Historique", "30 derniers jours")
        Spacer(Modifier.height(14.dp))
        GlassCard {
            Column {
                val days = d.month.reversed()
                Bars(days.map { it.second }.toIntArray(),
                    days.mapIndexed { i, p -> if (i % 7 == 0) p.first.dayOfMonth.toString() else "" },
                    highlight = days.size - 1, goal = d.goal, height = 130.dp)
            }
        }
        Spacer(Modifier.height(12.dp))
        RowGap {
            StatTile("📊", fmt(d.avg30), "moyenne 30 jours", C.Cyan, Modifier.weight(1f))
            StatTile("✅", "${d.month.count { it.second >= d.goal }}", "jours objectif atteint", C.Mint, Modifier.weight(1f))
        }
        SectionTitle("Jour par jour")
        d.month.forEach { (date, steps) ->
            DayRow(date, steps, d.goal, steps * d.stride / 1000.0)
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun DayRow(date: LocalDate, steps: Int, goal: Int, km: Double) {
    val ok = steps >= goal
    GlassCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .background(if (ok) Brush.linearGradient(listOf(C.Mint, C.Cyan))
                        else Brush.linearGradient(listOf(C.Card2, C.Card2))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (ok) "✓" else date.dayOfMonth.toString(),
                        color = if (ok) C.Bg1 else C.Text, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(date.format(SHORT).replaceFirstChar { it.uppercase() },
                        color = C.Text, fontWeight = FontWeight.SemiBold)
                    Text(String.format(FR, "%.1f km", km), color = C.Sub, fontSize = 12.sp)
                }
                Text(fmt(steps), color = if (ok) C.Mint else C.Text,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            ProgressLine(if (goal > 0) steps.toFloat() / goal else 0f,
                if (ok) listOf(C.Mint, C.Cyan) else listOf(C.Violet, C.Pink))
        }
    }
}

// ===================== COMPARER =====================
@Composable
fun CompareScreen(store: StepStore) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var health by remember { mutableStateOf<Map<LocalDate, Long>>(emptyMap()) }
    var status by remember { mutableStateOf("") }

    fun load() {
        scope.launch {
            status = "Lecture…"
            health = withContext(Dispatchers.IO) { HealthCompare.stepsByDay(ctx, 14) }
            status = if (health.isEmpty()) "Aucune donnée trouvée" else ""
        }
    }
    val askHealth = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        if (it.containsAll(HealthCompare.PERMISSIONS)) load() else status = "Permission refusée"
    }
    LaunchedEffect(Unit) {
        if (HealthCompare.hasPermission(ctx)) load()
    }

    Screen {
        Header("Comparer", "Mes Pas et Fitbit / Health Connect")
        Spacer(Modifier.height(14.dp))
        GlassCard {
            Column {
                Text("Health Connect est l'endroit du téléphone où Fitbit et Android gardent leurs pas.",
                    color = C.Sub, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                GradientButton("Lire les pas de Health Connect", listOf(C.Violet, C.Pink)) {
                    if (!HealthCompare.isAvailable(ctx)) {
                        toast(ctx, "Health Connect n'est pas disponible")
                    } else scope.launch {
                        if (HealthCompare.hasPermission(ctx)) load()
                        else askHealth.launch(HealthCompare.PERMISSIONS)
                    }
                }
                if (status.isNotEmpty()) Text(status, color = C.Yellow, fontSize = 13.sp)
            }
        }
        if (health.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Legend(C.Mint, "Mes Pas"); Legend(C.Violet, "Health Connect")
            }
            Spacer(Modifier.height(10.dp))
            val today = LocalDate.now()
            for (i in 0 until 14) {
                val date = today.minusDays(i.toLong())
                val hc = health[date] ?: continue
                val mine = store.total(date)
                val max = maxOf(mine.toLong(), hc, 1L).toFloat()
                GlassCard {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(date.format(SHORT).replaceFirstChar { it.uppercase() },
                                color = C.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            val diff = mine - hc
                            Box(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background((if (diff >= 0) C.Mint else C.Pink).copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text((if (diff >= 0) "+" else "") + fmt(diff),
                                    color = if (diff >= 0) C.Mint else C.Pink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressLine(mine / max, listOf(C.Mint, C.Cyan), Modifier.weight(1f))
                            Text("  " + fmt(mine), color = C.Text, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressLine(hc / max, listOf(C.Violet, C.Pink), Modifier.weight(1f))
                            Text("  " + fmt(hc), color = C.Text, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            Text("Avant l'installation de Mes Pas, sa barre est vide : c'est normal.",
                color = C.Sub, fontSize = 12.sp)
        }
    }
}

// ===================== RÉGLAGES =====================
@SuppressLint("BatteryLife")
@Composable
fun SettingsScreen(store: StepStore, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    var goal by remember { mutableStateOf(store.goal.toFloat()) }
    var height by remember { mutableStateOf(store.heightCm.toString()) }
    var weight by remember { mutableStateOf(store.weightKg.toString()) }

    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(store.toCsv().toByteArray()) }
            toast(ctx, "Sauvegarde faite ✔")
        } catch (e: Exception) { toast(ctx, "Erreur : ${e.message}") }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) try {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            toast(ctx, "${store.importCsv(text)} jours remis ✔")
            onSaved()
        } catch (e: Exception) { toast(ctx, "Erreur : ${e.message}") }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = C.Mint, unfocusedBorderColor = C.Sub.copy(alpha = 0.4f),
        focusedTextColor = C.Text, unfocusedTextColor = C.Text,
        focusedLabelColor = C.Mint, unfocusedLabelColor = C.Sub
    )

    Screen {
        Header("Réglages", "Votre profil")

        SectionTitle("🎯 Objectif par jour")
        GlassCard {
            Column {
                Text("${fmt(goal.toInt())} pas", color = C.Mint, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Slider(
                    value = goal, onValueChange = { goal = (it / 500).toInt() * 500f },
                    valueRange = 2000f..30000f,
                    colors = SliderDefaults.colors(thumbColor = C.Mint, activeTrackColor = C.Mint,
                        inactiveTrackColor = Color.White.copy(alpha = 0.1f))
                )
            }
        }

        SectionTitle("🧍 Taille et poids")
        GlassCard {
            Column {
                Text("Pour calculer les kilomètres et les calories.", color = C.Sub, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                RowGap {
                    OutlinedTextField(height, { height = it.filter(Char::isDigit).take(3) },
                        label = { Text("Taille (cm)") }, singleLine = true, colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f))
                    OutlinedTextField(weight, { weight = it.filter(Char::isDigit).take(3) },
                        label = { Text("Poids (kg)") }, singleLine = true, colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GradientButton("Enregistrer") {
            store.goal = goal.toInt()
            height.toIntOrNull()?.takeIf { it in 80..250 }?.let { store.heightCm = it }
            weight.toIntOrNull()?.takeIf { it in 20..300 }?.let { store.weightKg = it }
            toast(ctx, "Réglages enregistrés ✔")
            onSaved()
        }

        SectionTitle("☁️ Sauvegarde Google Drive")
        GlassCard {
            Column {
                Text("Touchez « Sauvegarder », puis choisissez Drive dans la liste.", color = C.Sub, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                GradientButton("Sauvegarder dans Drive", listOf(C.Cyan, C.Violet)) {
                    saveFile.launch("mes-pas-${LocalDate.now()}.csv")
                }
                GradientButton("Remettre une sauvegarde", listOf(C.Violet, C.Pink)) {
                    openFile.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
                }
            }
        }

        SectionTitle("🔋 Batterie")
        GlassCard {
            Column {
                Text("Pour que le compteur ne s'arrête jamais, ne limitez pas la batterie de Mes Pas.",
                    color = C.Sub, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                GradientButton("Ne pas limiter la batterie", listOf(C.Orange, C.Yellow)) {
                    val pm = ctx.getSystemService(PowerManager::class.java)
                    if (pm.isIgnoringBatteryOptimizations(ctx.packageName)) toast(ctx, "C'est déjà fait ✔")
                    else try {
                        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${ctx.packageName}")))
                    } catch (_: Exception) {
                        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Kilomètres, calories et temps actif sont des estimations.",
            color = C.Sub, fontSize = 12.sp, modifier = Modifier.navigationBarsPadding())
    }
}
