package com.chifahi.mespas

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var store: StepStore
    private val fr = Locale.FRENCH
    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)

    // Zones de l'écran mises à jour
    private lateinit var tvToday: TextView
    private lateinit var tvTodayInfo: TextView
    private lateinit var progress: ProgressBar
    private lateinit var chartHours: BarChartView
    private lateinit var chartWeek: BarChartView
    private lateinit var tvStats: TextView
    private lateinit var historyBox: LinearLayout
    private lateinit var compareBox: LinearLayout
    private lateinit var tvStatus: TextView

    private var healthSteps: Map<LocalDate, Long> = emptyMap()

    private val updateReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = refresh()
    }

    // ---------- Permissions ----------
    private val askPerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { startCounting() }

    private val askHealth = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (granted.containsAll(HealthCompare.PERMISSIONS)) loadHealth()
        else toast("Permission Health Connect refusée")
    }

    // ---------- Sauvegarde Google Drive ----------
    private val saveFile = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(store.toCsv().toByteArray()) }
            toast("Sauvegarde faite ✔")
        } catch (e: Exception) {
            toast("Erreur de sauvegarde : ${e.message}")
        }
    }

    private val openFile = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            val n = store.importCsv(text)
            toast("$n jours remis ✔")
            refresh()
        } catch (e: Exception) {
            toast("Erreur : ${e.message}")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = StepStore(this)
        buildUi()
        val need = mutableListOf(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = need.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startCounting() else askPerms.launch(missing.toTypedArray())
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this, updateReceiver, IntentFilter(StepService.ACTION_UPDATE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        refresh()
        lifecycleScope.launch {
            if (HealthCompare.hasPermission(this@MainActivity)) loadHealth()
        }
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(updateReceiver) } catch (_: Exception) {}
    }

    private fun startCounting() {
        val ok = ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED
        if (ok) {
            StepService.start(this)
            tvStatus.text = "✔ Le compteur tourne jour et nuit"
            tvStatus.setTextColor(Color.parseColor("#2E7D32"))
        } else {
            tvStatus.text = "⚠ Autorisez « Activité physique » pour compter les pas"
            tvStatus.setTextColor(Color.parseColor("#C62828"))
        }
    }

    // ---------- Construction de l'écran ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun title(parent: LinearLayout, s: String) {
        val t = TextView(this)
        t.text = s
        t.textSize = 18f
        t.setTypeface(null, Typeface.BOLD)
        t.setTextColor(Color.parseColor("#1B5E20"))
        t.setPadding(0, dp(20), 0, dp(6))
        parent.addView(t)
    }

    private fun text(parent: LinearLayout, size: Float = 15f): TextView {
        val t = TextView(this)
        t.textSize = size
        t.setTextColor(Color.parseColor("#212121"))
        parent.addView(t)
        return t
    }

    private fun button(parent: LinearLayout, s: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = s
        b.isAllCaps = false
        b.setOnClickListener { onClick() }
        parent.addView(b, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        return b
    }

    private fun numberField(parent: LinearLayout, label: String, value: Int): EditText {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        val l = TextView(this)
        l.text = label
        l.textSize = 15f
        row.addView(l, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val e = EditText(this)
        e.inputType = InputType.TYPE_CLASS_NUMBER
        e.setText(value.toString())
        e.gravity = Gravity.END
        row.addView(e, LinearLayout.LayoutParams(dp(110), LinearLayout.LayoutParams.WRAP_CONTENT))
        parent.addView(row)
        return e
    }

    @SuppressLint("BatteryLife")
    private fun buildUi() {
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.parseColor("#F5F7F5"))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(36), dp(18), dp(48))
        scroll.addView(root)

        // Aujourd'hui
        tvStatus = text(root, 14f)
        tvToday = text(root, 46f)
        tvToday.setTypeface(null, Typeface.BOLD)
        tvToday.setTextColor(Color.parseColor("#1B5E20"))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        root.addView(progress, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(16)
        ))
        tvTodayInfo = text(root, 15f)

        title(root, "Aujourd'hui, heure par heure")
        val leg = text(root, 12f)
        leg.text = "Vert = jour · Bleu = nuit (22 h – 6 h)"
        chartHours = BarChartView(this)
        chartHours.nightColors = true
        root.addView(chartHours)

        title(root, "Les 7 derniers jours")
        chartWeek = BarChartView(this)
        root.addView(chartWeek)

        title(root, "Statistiques")
        tvStats = text(root)

        title(root, "Comparer avec Fitbit / Health Connect")
        val info = text(root, 13f)
        info.text = "Health Connect est l'endroit du téléphone où Fitbit et Android gardent leurs pas."
        button(root, "Lire les pas de Health Connect") { connectHealth() }
        compareBox = LinearLayout(this)
        compareBox.orientation = LinearLayout.VERTICAL
        root.addView(compareBox)

        title(root, "Historique (30 jours)")
        historyBox = LinearLayout(this)
        historyBox.orientation = LinearLayout.VERTICAL
        root.addView(historyBox)

        title(root, "Réglages")
        val eGoal = numberField(root, "Objectif (pas par jour)", store.goal)
        val eHeight = numberField(root, "Taille (cm)", store.heightCm)
        val eWeight = numberField(root, "Poids (kg)", store.weightKg)
        button(root, "Enregistrer les réglages") {
            eGoal.text.toString().toIntOrNull()?.takeIf { it > 0 }?.let { store.goal = it }
            eHeight.text.toString().toIntOrNull()?.takeIf { it in 80..250 }?.let { store.heightCm = it }
            eWeight.text.toString().toIntOrNull()?.takeIf { it in 20..300 }?.let { store.weightKg = it }
            toast("Réglages enregistrés")
            refresh()
        }

        title(root, "Sauvegarde")
        val sv = text(root, 13f)
        sv.text = "Les pas sont gardés dans le téléphone. Pour une copie dans Google Drive : " +
            "touchez le bouton, puis choisissez « Drive » dans la liste."
        button(root, "Sauvegarder dans Google Drive") {
            saveFile.launch("mes-pas-${LocalDate.now()}.csv")
        }
        button(root, "Remettre une sauvegarde") {
            openFile.launch(arrayOf("text/*", "text/csv", "application/octet-stream"))
        }

        title(root, "Batterie")
        val bt = text(root, 13f)
        bt.text = "Pour que le compteur ne soit jamais arrêté, laissez Mes Pas sans limite de batterie."
        button(root, "Ne pas limiter la batterie") {
            val pm = getSystemService(PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                toast("C'est déjà fait ✔")
            } else {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")))
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        }

        val foot = text(root, 12f)
        foot.setPadding(0, dp(24), 0, 0)
        foot.text = "Distance, calories et minutes actives sont des estimations " +
            "calculées avec la taille et le poids."

        setContentView(scroll)
    }

    // ---------- Mise à jour de l'écran ----------
    private fun refresh() {
        val today = LocalDate.now()
        val steps = store.total(today)
        val goal = store.goal
        tvToday.text = "%,d pas".format(fr, steps)
        progress.max = goal
        progress.progress = minOf(steps, goal)
        val pct = if (goal > 0) steps * 100 / goal else 0
        tvTodayInfo.text = "Objectif $goal pas : $pct %" + (if (steps >= goal) " 🎉" else "") +
            "\n%.2f km · %d kcal · %d min actives".format(fr, store.km(steps), store.kcal(steps), store.minutes(steps)) +
            "\nPas de nuit : %,d".format(fr, store.night(today))

        val nowHour = java.time.LocalTime.now().hour
        chartHours.setData(store.hours(today),
            List(24) { if (it % 6 == 0) "${it}h" else "" }, nowHour)

        val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
        chartWeek.setData(week.map { store.total(it) }.toIntArray(),
            week.map { it.dayOfWeek.getDisplayName(TextStyle.SHORT, fr).take(3) }, 6)

        val best = store.best()
        tvStats.text = buildString {
            append("Cette semaine : %,d pas\n".format(fr, store.weekTotal()))
            append("Moyenne 7 jours : %,d pas\n".format(fr, store.average(7)))
            append("Moyenne 30 jours : %,d pas\n".format(fr, store.average(30)))
            if (best != null) append("Meilleur jour : %,d pas (%s)\n".format(fr, best.second, best.first.format(dayFmt)))
            append("Objectif atteint de suite : ${store.streak()} jour(s)\n")
            append("Longueur d'un pas : %.2f m".format(fr, store.strideM))
        }

        historyBox.removeAllViews()
        for (i in 0 until 30) {
            val d = today.minusDays(i.toLong())
            val s = store.total(d)
            if (s == 0 && d.isBefore(store.allDates().firstOrNull() ?: today)) break
            val t = TextView(this)
            t.textSize = 14f
            t.setPadding(0, dp(4), 0, dp(4))
            val mark = if (s >= goal) "✔" else "  "
            t.text = "$mark ${d.format(dayFmt)} — %,d pas · %.1f km · nuit %,d".format(
                fr, s, store.km(s), store.night(d))
            historyBox.addView(t)
        }
        showCompare()
    }

    // ---------- Health Connect ----------
    private fun connectHealth() {
        if (!HealthCompare.isAvailable(this)) {
            toast("Health Connect n'est pas disponible sur ce téléphone")
            try {
                startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=com.google.android.apps.healthdata")))
            } catch (_: Exception) {}
            return
        }
        lifecycleScope.launch {
            if (HealthCompare.hasPermission(this@MainActivity)) loadHealth()
            else askHealth.launch(HealthCompare.PERMISSIONS)
        }
    }

    private fun loadHealth() {
        lifecycleScope.launch {
            healthSteps = withContext(Dispatchers.IO) {
                HealthCompare.stepsByDay(this@MainActivity, 14)
            }
            showCompare()
        }
    }

    private fun showCompare() {
        compareBox.removeAllViews()
        if (healthSteps.isEmpty()) return
        val head = TextView(this)
        head.textSize = 13f
        head.setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        head.text = "%-10s %8s %8s %7s".format(fr, "Jour", "Mes Pas", "Health", "Écart")
        compareBox.addView(head)
        val today = LocalDate.now()
        for (i in 0 until 14) {
            val d = today.minusDays(i.toLong())
            val mine = store.total(d)
            val hc = healthSteps[d] ?: continue
            val diff = mine - hc
            val t = TextView(this)
            t.textSize = 13f
            t.typeface = Typeface.MONOSPACE
            t.text = "%-10s %8d %8d %+7d".format(fr, d.format(DateTimeFormatter.ofPattern("dd/MM EEE", fr)), mine, hc, diff)
            compareBox.addView(t)
        }
        val note = TextView(this)
        note.textSize = 12f
        note.text = "Écart = Mes Pas moins Health Connect. Avant l'installation de Mes Pas, la colonne Mes Pas est à 0."
        note.visibility = View.VISIBLE
        compareBox.addView(note)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
