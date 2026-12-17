package com.example.kkepik

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.Notification
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {

    private val base = "https://kkepik.rub1kub.ru/api/v2"
    private val dutyUrl = "https://script.google.com/macros/s/AKfycbxgoXmILJZnQtoUkwSfuYk9wqukZWYDq7OaDx9gW9OGYucE3IA0kNv_6Gefq-RG_Y0eFw/exec"

    // Слоты звонков. Если пары в слоте нет — карточка с прочерком.
    private val bells = listOf(
        "08:45", "10:25", "12:05", "13:35", "15:15", "16:55"
    )

    private lateinit var rootLayout: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var navBar: LinearLayout
    private lateinit var navHome: TextView
    private lateinit var navSearch: TextView
    private lateinit var navDuty: TextView
    private lateinit var navSettings: TextView
    private lateinit var screenHome: View
    private lateinit var screenSearch: View
    private lateinit var screenDuty: View
    private lateinit var screenSettings: View
    private lateinit var tvGroupTitle: TextView
    private lateinit var bannerQuote: TextView
    private lateinit var tvDateLabel: TextView
    private lateinit var tvDate: TextView
    private lateinit var textStatus: TextView
    private lateinit var lessonContainer: LinearLayout
    private lateinit var editSearch: EditText
    private lateinit var textSearchStatus: TextView
    private lateinit var favContainer: LinearLayout
    private lateinit var chipGroups: TextView
    private lateinit var chipTeachers: TextView
    private lateinit var chipRooms: TextView
    private lateinit var dutyGroup: TextView
    private lateinit var dutyContainer: LinearLayout
    private lateinit var editSettingsGroup: EditText
    private lateinit var btnThemeLight: TextView
    private lateinit var btnThemeDark: TextView
    private lateinit var btnNotifOn: TextView
    private lateinit var btnNotifOff: TextView

    private var entity: String? = null
    private var date: String = ""
    private var searchType = "group"
    private var isDark = true
    private var currentScreen = "home"
    private val notifChannel = "schedule_updates"

    private val winter = listOf(
        "Зима — время усердия: знание, как снежный ком, растёт с каждой парой",
        "Пусть за окном метель, а в голове — порядок",
        "Зимой темнеет рано, а светит знание"
    )
    private val spring = listOf(
        "Весной оживает всё — и желание учиться тоже",
        "Каждый день весны — шаг к экзаменам. Иди спокойно",
        "Рост начинается с малых побегов — с одной выученной темы"
    )
    private val summer = listOf(
        "Лето — время отдыха. Пусть голова отдохнёт, а знания останутся",
        "Отдыхай с толком: наберись сил для нового учебного года",
        "Лучшие истории лета — те, что можно рассказать одногруппникам"
    )
    private val autumn = listOf(
        "Осень — пора возвращаться за парту",
        "Новый семестр — новая возможность",
        "Листья опадают, а знания — накапливаются"
    )

    // ---------- тема ----------

    private fun col(light: String, dark: String): Int =
        Color.parseColor(if (isDark) dark else light)

    private fun cardBgRes() = if (isDark) R.drawable.card_bg else R.drawable.card_bg_light
    private fun chipBgRes() = if (isDark) R.drawable.chip_bg else R.drawable.chip_bg_light
    private fun chipActiveRes() = if (isDark) R.drawable.chip_active_bg else R.drawable.chip_active_bg_light

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        isDark = prefs().getString("theme", "dark") == "dark"
        ensureChannel()

        rootLayout = findViewById(R.id.rootLayout)
        headerTitle = findViewById(R.id.headerTitle)
        navBar = findViewById(R.id.navBar)
        navHome = findViewById(R.id.navHome)
        navSearch = findViewById(R.id.navSearch)
        navDuty = findViewById(R.id.navDuty)
        navSettings = findViewById(R.id.navSettings)
        screenHome = findViewById(R.id.screenHome)
        screenSearch = findViewById(R.id.screenSearch)
        screenDuty = findViewById(R.id.screenDuty)
        screenSettings = findViewById(R.id.screenSettings)
        tvGroupTitle = findViewById(R.id.tvGroupTitle)
        bannerQuote = findViewById(R.id.bannerQuote)
        tvDateLabel = findViewById(R.id.tvDateLabel)
        tvDate = findViewById(R.id.tvDate)
        textStatus = findViewById(R.id.textStatus)
        lessonContainer = findViewById(R.id.lessonContainer)
        editSearch = findViewById(R.id.editSearch)
        textSearchStatus = findViewById(R.id.textSearchStatus)
        favContainer = findViewById(R.id.favContainer)
        chipGroups = findViewById(R.id.chipGroups)
        chipTeachers = findViewById(R.id.chipTeachers)
        chipRooms = findViewById(R.id.chipRooms)
        dutyGroup = findViewById(R.id.dutyGroup)
        dutyContainer = findViewById(R.id.dutyContainer)
        editSettingsGroup = findViewById(R.id.editSettingsGroup)
        btnThemeLight = findViewById(R.id.btnThemeLight)
        btnThemeDark = findViewById(R.id.btnThemeDark)
        btnNotifOn = findViewById(R.id.btnNotifOn)
        btnNotifOff = findViewById(R.id.btnNotifOff)

        entity = prefs().getString("entity", null)
        date = prefs().getString("last_date", null) ?: today()
        editSettingsGroup.setText(entity ?: "")

        navHome.setOnClickListener { showScreen("home") }
        navSearch.setOnClickListener { showScreen("search") }
        navDuty.setOnClickListener { showScreen("duty") }
        navSettings.setOnClickListener { showScreen("settings") }

        chipGroups.setOnClickListener { setSearchType("group") }
        chipTeachers.setOnClickListener { setSearchType("teacher") }
        chipRooms.setOnClickListener { setSearchType("room") }

        findViewById<TextView>(R.id.btnFind2).setOnClickListener {
            val q = editSearch.text.toString().trim()
            if (q.isEmpty()) {
                Toast.makeText(this, "Введите запрос", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            textSearchStatus.text = "Ищу…"
            Thread { resolve(q) }.start()
        }

        findViewById<TextView>(R.id.btnPrev).setOnClickListener { shift(-1) }
        findViewById<TextView>(R.id.btnNext).setOnClickListener { shift(1) }
        findViewById<TextView>(R.id.btnToday).setOnClickListener { date = today(); refresh() }

        findViewById<TextView>(R.id.btnGenDuty).setOnClickListener { genDuties() }
        findViewById<TextView>(R.id.btnStudents).setOnClickListener { showStudentsDialog() }
        findViewById<TextView>(R.id.btnAddDuty).setOnClickListener { addDutyDialog() }

        findViewById<TextView>(R.id.btnSaveGroup).setOnClickListener {
            val g = editSettingsGroup.text.toString().trim()
            if (g.isEmpty()) {
                Toast.makeText(this, "Введите номер группы", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            entity = g
            prefs().edit().putString("entity", g).apply()
            Toast.makeText(this, "Группа сохранена", Toast.LENGTH_SHORT).show()
            refresh()
            showScreen("home")
        }

        btnThemeLight.setOnClickListener { setTheme(false) }
        btnThemeDark.setOnClickListener { setTheme(true) }

        btnNotifOn.setOnClickListener {
            prefs().edit().putString("notif", "on").apply()
            updateNotifButtons()
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
            Toast.makeText(this, "Уведомления включены", Toast.LENGTH_SHORT).show()
        }
        btnNotifOff.setOnClickListener {
            prefs().edit().putString("notif", "off").apply()
            updateNotifButtons()
            Toast.makeText(this, "Уведомления отключены", Toast.LENGTH_SHORT).show()
        }

        findViewById<TextView>(R.id.btnClearCache).setOnClickListener {
            filesDir.listFiles()?.filter { it.name.startsWith("sched_") }?.forEach { it.delete() }
            Toast.makeText(this, "Сохранённое расписание удалено", Toast.LENGTH_SHORT).show()
            refresh()
        }

        findViewById<TextView>(R.id.btnClearFavs).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Очистить избранное?")
                .setPositiveButton("Да") { _, _ ->
                    prefs().edit().putString("favs", "[]").apply()
                    renderFavs()
                    Toast.makeText(this, "Очищено", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }

        applyTheme()
        refresh()
    }

    private fun setTheme(dark: Boolean) {
        if (dark == isDark) return
        prefs().edit().putString("theme", if (dark) "dark" else "light").apply()
        recreate()
    }

    private fun applyTheme() {
        rootLayout.setBackgroundColor(col("#F2F5F9", "#0D141C"))
        navBar.setBackgroundColor(col("#FFFFFF", "#16212C"))
        headerTitle.setTextColor(col("#16212C", "#FFFFFF"))
        tvGroupTitle.setTextColor(col("#16212C", "#FFFFFF"))
        tvDateLabel.setTextColor(col("#16212C", "#FFFFFF"))
        tvDate.setTextColor(col("#5A6B7A", "#8FA3B5"))
        textStatus.setTextColor(col("#5A6B7A", "#8FA3B5"))
        textSearchStatus.setTextColor(col("#5A6B7A", "#8FA3B5"))
        dutyGroup.setTextColor(col("#16212C", "#FFFFFF"))
        bannerQuote.setTextColor(Color.WHITE)
        editSearch.setBackgroundResource(cardBgRes())
        editSearch.setTextColor(col("#16212C", "#FFFFFF"))
        editSearch.setHintTextColor(col("#5A6B7A", "#8FA3B5"))
        editSettingsGroup.setBackgroundResource(chipBgRes())
        editSettingsGroup.setTextColor(col("#16212C", "#FFFFFF"))
        editSettingsGroup.setHintTextColor(col("#5A6B7A", "#8FA3B5"))
        updateNav(currentScreen)
        setSearchType(searchType)
        updateThemeButtons()
        updateNotifButtons()
    }

    private fun updateThemeButtons() {
        btnThemeLight.setBackgroundResource(if (!isDark) chipActiveRes() else chipBgRes())
        btnThemeLight.setTextColor(col("#16212C", "#8FA3B5"))
        btnThemeDark.setBackgroundResource(if (isDark) chipActiveRes() else chipBgRes())
        btnThemeDark.setTextColor(col("#16212C", "#FFFFFF"))
    }

    private fun updateNotifButtons() {
        val on = prefs().getString("notif", "on") == "on"
        btnNotifOn.setBackgroundResource(if (on) chipActiveRes() else chipBgRes())
        btnNotifOn.setTextColor(col("#16212C", if (on) "#FFFFFF" else "#8FA3B5"))
        btnNotifOff.setBackgroundResource(if (!on) chipActiveRes() else chipBgRes())
        btnNotifOff.setTextColor(col("#16212C", if (!on) "#FFFFFF" else "#8FA3B5"))
    }

    private fun prefs() = getSharedPreferences("kkepik", MODE_PRIVATE)

    private fun showScreen(name: String) {
        currentScreen = name
        screenHome.visibility = if (name == "home") View.VISIBLE else View.GONE
        screenSearch.visibility = if (name == "search") View.VISIBLE else View.GONE
        screenDuty.visibility = if (name == "duty") View.VISIBLE else View.GONE
        screenSettings.visibility = if (name == "settings") View.VISIBLE else View.GONE
        updateNav(name)
        if (name == "duty") renderDuties()
        if (name == "search") renderFavs()
        if (name == "settings") editSettingsGroup.setText(entity ?: "")
    }

    private fun updateNav(active: String) {
        navHome.setTextColor(if (active == "home") col("#C2185B", "#F06292") else col("#5A6B7A", "#8FA3B5"))
        navSearch.setTextColor(if (active == "search") col("#0288D1", "#4FC3F7") else col("#5A6B7A", "#8FA3B5"))
        navDuty.setTextColor(if (active == "duty") col("#2E7D32", "#7BD88F") else col("#5A6B7A", "#8FA3B5"))
        navSettings.setTextColor(if (active == "settings") col("#0288D1", "#4FC3F7") else col("#5A6B7A", "#8FA3B5"))
    }

    private fun setSearchType(t: String) {
        searchType = t
        chipGroups.setBackgroundResource(if (t == "group") chipActiveRes() else chipBgRes())
        chipGroups.setTextColor(col("#16212C", if (t == "group") "#FFFFFF" else "#8FA3B5"))
        chipTeachers.setBackgroundResource(if (t == "teacher") chipActiveRes() else chipBgRes())
        chipTeachers.setTextColor(col("#16212C", if (t == "teacher") "#FFFFFF" else "#8FA3B5"))
        chipRooms.setBackgroundResource(if (t == "room") chipActiveRes() else chipBgRes())
        chipRooms.setTextColor(col("#16212C", if (t == "room") "#FFFFFF" else "#8FA3B5"))
        editSearch.hint = when (t) {
            "group" -> "Номер группы"
            "teacher" -> "Фамилия преподавателя"
            else -> "Номер аудитории"
        }
    }

    // ---------- уведомления ----------

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                Notification.Channel(notifChannel, "Обновления расписания", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    private fun canNotify(): Boolean {
        if (prefs().getString("notif", "on") != "on") return false
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return true
    }

    private fun notifySchedule(text: String) {
        if (!canNotify()) return
        try {
            val n = Notification.Builder(this, notifChannel)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("ККЭПик")
                .setContentText(text)
                .setAutoCancel(true)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(date.hashCode(), n.build())
        } catch (e: Exception) { }
    }

    // ---------- кэш (офлайн) ----------

    private fun cacheFile(ent: String, d: String): File {
        val safe = ent.replace(Regex("[^A-Za-z0-9А-Яа-яЁё_-]"), "_")
        return File(filesDir, "sched_${safe}_$d.json")
    }

    private fun saveCache(ent: String, d: String, json: String) {
        try { cacheFile(ent, d).writeText(json) } catch (e: Exception) { }
    }

    private fun readCache(ent: String, d: String): String? {
        val f = cacheFile(ent, d)
        return if (f.exists()) try { f.readText() } catch (e: Exception) { null } else null
    }

    // ---------- загрузка расписания ----------

    private fun refresh() {
        prefs().edit().putString("last_date", date).apply()
        val ent = entity
        if (ent == null) {
            tvGroupTitle.text = "Выберите группу"
            textStatus.text = "Откройте «Поиск» или «Настройки» и укажите свою группу"
            lessonContainer.removeAllViews()
            return
        }
        tvGroupTitle.text = ent
        tvDateLabel.text = relativeDay()
        tvDate.text = human(date)
        bannerQuote.text = seasonQuote()
        textStatus.text = "Загружаю расписание…"
        textStatus.setTextColor(col("#5A6B7A", "#8FA3B5"))
        lessonContainer.removeAllViews()

        val cached = readCache(ent, date)
        if (cached != null) {
            try {
                renderLessons(extractPairs(JSONObject(cached), date))
                textStatus.text = "Сохранённая копия (обновляю…)"
            } catch (e: Exception) { }
        }

        Thread {
            try {
                val url = "$base/schedule?entity_type=group&entity=${URLEncoder.encode(ent, "UTF-8")}&date=$date"
                val (code, resp) = httpGet(url)
                if (code != 200) {
                    runOnUiThread {
                        if (cached == null) textStatus.text = "Ошибка сервера (HTTP $code)"
                        else textStatus.text = "Нет сети — показано сохранённое расписание"
                    }
                    return@Thread
                }
                saveCache(ent, date, resp)
                val pairs = extractPairs(JSONObject(resp), date)

                val sig = pairs.toString()
                val old = prefs().getString("sig_${date}_${ent}", null)
                if (sig != old && pairs.length() > 0) {
                    prefs().edit().putString("sig_${date}_${ent}", sig).apply()
                    notifySchedule("Обновлено расписание на ${human(date)} — ${pairs.length()} пар(ы)")
                }

                runOnUiThread {
                    renderLessons(pairs)
                    textStatus.text = "Обновлено"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (cached == null) textStatus.text = "Сеть недоступна: ${e.message}"
                    else textStatus.text = "Нет сети — показано сохранённое расписание"
                }
            }
        }.start()
    }

    // ---------- слоты пар ----------

    private fun timeToMinutes(t: String): Int? {
        val parts = t.trim().split(":")
        if (parts.size != 2) return null
        return try { parts[0].trim().toInt() * 60 + parts[1].trim().toInt() } catch (e: Exception) { null }
    }

    private fun slotOf(start: String): Int {
        val m = timeToMinutes(start) ?: return -1
        var best = -1
        var bestDiff = Int.MAX_VALUE
        for (i in bells.indices) {
            val b = timeToMinutes(bells[i]) ?: continue
            val diff = Math.abs(b - m)
            if (diff < bestDiff) { bestDiff = diff; best = i }
        }
        if (best >= 0 && bestDiff <= 10) return best + 1
        return bells.count { (timeToMinutes(it) ?: Int.MAX_VALUE) < m } + 1
    }

    private fun renderLessons(pairs: JSONArray) {
        lessonContainer.removeAllViews()
        if (pairs.length() == 0) {
            val b = cardView()
            val t = TextView(this)
            t.text = "Приятного\nотдыха!"
            t.setTextColor(col("#16212C", "#FFFFFF"))
            t.gravity = Gravity.CENTER
            t.textSize = 22f
            t.typeface = android.graphics.Typeface.DEFAULT_BOLD
            t.setPadding(24, 40, 24, 40)
            b.addView(t)
            lessonContainer.addView(b)
            textStatus.text = "Занятий нет"
            return
        }

        val bySlot = HashMap<Int, MutableList<JSONObject>>()
        for (i in 0 until pairs.length()) {
            val p = pairs.optJSONObject(i) ?: continue
            val s = slotOf(p.optString("start", ""))
            if (s > 0) bySlot.getOrPut(s) { ArrayList() }.add(p)
        }
        if (bySlot.isEmpty()) {
            textStatus.text = "Занятий нет"
            return
        }
        textStatus.text = "${pairs.length()} пар(ы)"
        val maxSlot = bySlot.keys.max()

        for (slot in 1..maxSlot) {
            val items = bySlot[slot]
            if (items == null) {
                val card = cardView()
                val lbl = TextView(this)
                lbl.text = "$slot-я пара"
                lbl.setTextColor(col("#0288D1", "#4FC3F7"))
                lbl.textSize = 12f
                lbl.gravity = Gravity.CENTER
                card.addView(lbl)
                val dash = TextView(this)
                dash.text = "—"
                dash.setTextColor(col("#5A6B7A", "#8FA3B5"))
                dash.textSize = 26f
                dash.gravity = Gravity.CENTER
                dash.setPadding(0, 8, 0, 8)
                card.addView(dash)
                lessonContainer.addView(card, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 20 })
                continue
            }
            if (items.size == 1) {
                addLessonCard(slot, items[0], null)
            } else {
                addSubgroupCard(slot, items)
            }
        }
    }

    private fun lessonColumn(p: JSONObject, label: String?): View {
        val colLay = LinearLayout(this)
        colLay.orientation = LinearLayout.VERTICAL
        colLay.gravity = Gravity.CENTER
        if (label != null) {
            val tSub = TextView(this)
            tSub.text = label
            tSub.setTextColor(col("#0288D1", "#4FC3F7"))
            tSub.textSize = 12f
            tSub.gravity = Gravity.CENTER
            colLay.addView(tSub)
        }
        val tName = TextView(this)
        tName.text = p.optString("subject", "?")
        tName.setTextColor(col("#16212C", "#FFFFFF"))
        tName.textSize = 16f
        tName.typeface = android.graphics.Typeface.DEFAULT_BOLD
        tName.gravity = Gravity.CENTER
        colLay.addView(tName)
        val teacher = p.optString("teacher", "")
        if (teacher.isNotBlank() && teacher != "null") {
            val tT = TextView(this)
            tT.text = teacher
            tT.setTextColor(col("#3D4F60", "#B0C4D4"))
            tT.textSize = 14f
            tT.gravity = Gravity.CENTER
            colLay.addView(tT)
        }
        val room = p.optString("room", "")
        if (room.isNotBlank() && room != "null") {
            val tR = TextView(this)
            tR.text = "ауд. $room"
            tR.setTextColor(col("#0288D1", "#4FC3F7"))
            tR.textSize = 12f
            tR.setPadding(16, 6, 16, 6)
            tR.setBackgroundResource(chipBgRes())
            colLay.addView(tR, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        }
        return colLay
    }

    private fun addLessonCard(slot: Int, p: JSONObject, subgroupLabel: String?) {
        val lbl = TextView(this)
        lbl.text = "$slot-я пара"
        lbl.setTextColor(col("#0288D1", "#4FC3F7"))
        lbl.textSize = 12f
        lbl.gravity = Gravity.CENTER

        val tStart = TextView(this)
        tStart.text = p.optString("start", "")
        tStart.setTextColor(col("#5A6B7A", "#8FA3B5"))
        tStart.textSize = 14f
        val tEnd = TextView(this)
        tEnd.text = p.optString("end", "")
        tEnd.setTextColor(col("#5A6B7A", "#8FA3B5"))
        tEnd.textSize = 14f

        val body = LinearLayout(this)
        body.orientation = LinearLayout.HORIZONTAL
        body.gravity = Gravity.CENTER_VERTICAL
        body.addView(tStart)
        body.addView(lessonColumn(p, subgroupLabel),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        body.addView(tEnd)

        val card = cardView()
        card.addView(lbl, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 4 })
        card.addView(body)
        lessonContainer.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 20 })
    }

    // Две подгруппы в одной карточке: первая справа, вторая слева.
    // Время общее, у каждой половины — свой преподаватель и аудитория.
    private fun addSubgroupCard(slot: Int, items: List<JSONObject>) {
        val lbl = TextView(this)
        lbl.text = "$slot-я пара"
        lbl.setTextColor(col("#0288D1", "#4FC3F7"))
        lbl.textSize = 12f
        lbl.gravity = Gravity.CENTER

        val tStart = TextView(this)
        tStart.text = items[0].optString("start", "")
        tStart.setTextColor(col("#5A6B7A", "#8FA3B5"))
        tStart.textSize = 14f
        val tEnd = TextView(this)
        tEnd.text = items[0].optString("end", "")
        tEnd.setTextColor(col("#5A6B7A", "#8FA3B5"))
        tEnd.textSize = 14f

        val body = LinearLayout(this)
        body.orientation = LinearLayout.HORIZONTAL
        body.gravity = Gravity.CENTER_VERTICAL
        body.addView(tStart)

        val cols = LinearLayout(this)
        cols.orientation = LinearLayout.HORIZONTAL
        cols.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)

        val ordered = items.asReversed()
        for (i in ordered.indices) {
            if (i > 0) {
                val divider = View(this)
                divider.layoutParams = LinearLayout.LayoutParams(2, ViewGroup.LayoutParams.MATCH_PARENT)
                divider.setBackgroundColor(col("#E4EBF2", "#2A3A48"))
                cols.addView(divider)
            }
            val originalIndex = items.size - 1 - i
            val label = items[originalIndex].optString("subgroup", "")
                .ifBlank { "Группа ${originalIndex + 1}" }
            cols.addView(lessonColumn(ordered[i], label),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        body.addView(cols)
        body.addView(tEnd)

        val card = cardView()
        card.addView(lbl, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 4 })
        card.addView(body)
        lessonContainer.addView(card, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 20 })
    }

    private fun cardView(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setBackgroundResource(cardBgRes())
        c.setPadding(28, 26, 28, 26)
        return c
    }

    // ---------- дежурства (общие, через Google Таблицу) ----------

    private fun renderDuties() {
        dutyGroup.text = "Дежурство" + (entity?.let { " · $it" } ?: "")
        dutyContainer.removeAllViews()
        val group = entity
        if (group == null) {
            showDutyMessage("Сначала укажите группу в «Настройках»")
            return
        }
        showDutyMessage("Загружаю дежурства…")
        Thread {
            try {
                val (code, resp) = httpGet("$dutyUrl?action=list&group=${URLEncoder.encode(group, "UTF-8")}")
                if (code == 200) {
                    val json = JSONObject(resp)
                    val arr = json.optJSONArray("results") ?: JSONArray()
                    val reactions = json.optJSONArray("reactions") ?: JSONArray()
                    try { dutyFile(group).writeText(JSONObject().put("duties", arr).toString()) } catch (e: Exception) { }
                    runOnUiThread { drawDuties(arr, reactions, false) }
                } else {
                    runOnUiThread { drawDuties(cachedDuties(group), JSONArray(), true) }
                }
            } catch (e: Exception) {
                runOnUiThread { drawDuties(cachedDuties(group), JSONArray(), true) }
            }
        }.start()
    }

    private fun showDutyMessage(text: String) {
        dutyContainer.removeAllViews()
        val info = cardView()
        val t = TextView(this)
        t.text = text
        t.setTextColor(col("#16212C", "#FFFFFF"))
        t.textSize = 16f
        t.setPadding(0, 10, 0, 10)
        info.addView(t)
        dutyContainer.addView(info, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 16 })
    }

    private fun cachedDuties(group: String): JSONArray {
        val f = dutyFile(group)
        if (!f.exists()) return JSONArray()
        return try { JSONObject(f.readText()).optJSONArray("duties") ?: JSONArray() } catch (e: Exception) { JSONArray() }
    }

    private fun drawDuties(arr: JSONArray, reactions: JSONArray, offline: Boolean) {
        dutyContainer.removeAllViews()
        if (offline) {
            val w = TextView(this)
            w.text = "Нет сети — показана сохранённая копия"
            w.setTextColor(col("#B26A00", "#FFA000"))
            w.textSize = 13f
            w.setPadding(0, 0, 0, 10)
            dutyContainer.addView(w)
        }
        if (arr.length() == 0) {
            showDutyMessage(if (offline) "Сохранённых дежурств нет.\n\nПодключите интернет — список подтянется из общей таблицы."
                            else "Дежурств пока нет.\n\nВпишите группу в «Списке группы» и нажмите «Составить».")
            return
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val d = o.optString("date", "?")
            val n = o.optString("name", "?")
            val card = cardView()
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            val tDate = TextView(this)
            tDate.text = human(d)
            tDate.setTextColor(col("#0288D1", "#4FC3F7"))
            tDate.textSize = 14f
            val tName = TextView(this)
            tName.text = n
            tName.setTextColor(col("#16212C", "#FFFFFF"))
            tName.textSize = 17f
            tName.typeface = android.graphics.Typeface.DEFAULT_BOLD
            tName.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            tName.setPadding(16, 0, 0, 0)
            val skip = TextView(this)
            skip.text = "🚫"
            skip.textSize = 16f
            skip.setPadding(10, 0, 10, 0)
            skip.setOnClickListener { markSkip(entity ?: return@setOnClickListener, d, n) }
            val del = TextView(this)
            del.text = "🗑"
            del.textSize = 16f
            del.setPadding(10, 0, 0, 0)
            del.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Убрать дежурство?")
                    .setMessage("$n — ${human(d)}")
                    .setPositiveButton("Убрать") { _, _ ->
                        Thread {
                            try {
                                httpGet("$dutyUrl?action=delete&group=${URLEncoder.encode(entity ?: "", "UTF-8")}&date=${URLEncoder.encode(d, "UTF-8")}&name=${URLEncoder.encode(n, "UTF-8")}")
                            } catch (e: Exception) { }
                            runOnUiThread { renderDuties() }
                        }.start()
                    }
                    .setNegativeButton("Отмена", null)
                    .show()
            }
            row.addView(tDate)
            row.addView(tName)
            row.addView(skip)
            row.addView(del)
            card.addView(row)

            // реакции: видно всем, ставит любой из группы
            val emojiRow = TextView(this)
            emojiRow.text = reactionString(d, n, reactions)
            emojiRow.setTextColor(col("#5A6B7A", "#8FA3B5"))
            emojiRow.textSize = 14f
            emojiRow.setPadding(0, 10, 0, 0)
            emojiRow.setOnClickListener { chooseEmoji(d, n) }
            card.addView(emojiRow)

            dutyContainer.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 14 })
        }
    }

    private fun reactionString(d: String, n: String, reactions: JSONArray): String {
        val parts = ArrayList<String>()
        for (i in 0 until reactions.length()) {
            val o = reactions.optJSONObject(i) ?: continue
            if (o.optString("date") == d && o.optString("name") == n) {
                parts.add(o.optString("emoji") + " " + o.optInt("count"))
            }
        }
        return if (parts.isEmpty()) "＋ реакция" else parts.joinToString("   ")
    }

    private fun chooseEmoji(d: String, n: String) {
        val group = entity ?: return
        val emojis = listOf("🔥", "👍", "😂", "😮", "❤️", "👀")
        AlertDialog.Builder(this)
            .setTitle("Реакция на: $n")
            .setItems(emojis.toTypedArray()) { _, which ->
                reactToDuty(group, d, n, emojis[which])
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun reactToDuty(group: String, d: String, n: String, emoji: String) {
        Thread {
            try {
                httpGet("$dutyUrl?action=react&group=${URLEncoder.encode(group, "UTF-8")}&date=${URLEncoder.encode(d, "UTF-8")}&name=${URLEncoder.encode(n, "UTF-8")}&emoji=${URLEncoder.encode(emoji, "UTF-8")}")
            } catch (e: Exception) { }
            runOnUiThread { renderDuties() }
        }.start()
    }

    // «Человек не придёт» — отметка в таблице и перестройка расписания
    private fun markSkip(group: String, d: String, n: String) {
        AlertDialog.Builder(this)
            .setTitle("$n не придёт ${human(d)}?")
            .setMessage("Расписание дежурств будет перестроено без него.")
            .setPositiveButton("Да") { _, _ ->
                Thread {
                    try {
                        httpGet("$dutyUrl?action=skip&group=${URLEncoder.encode(group, "UTF-8")}&date=${URLEncoder.encode(d, "UTF-8")}&name=${URLEncoder.encode(n, "UTF-8")}")
                    } catch (e: Exception) { }
                    runOnUiThread {
                        Toast.makeText(this, "Расписание перестроено", Toast.LENGTH_SHORT).show()
                        renderDuties()
                    }
                }.start()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // Автосоставление расписания на месяц
    private fun genDuties() {
        val group = entity
        if (group == null) { Toast.makeText(this, "Сначала укажите группу", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this)
            .setTitle("Составить расписание?")
            .setMessage("На ближайший месяц будет создано по 2 дежурных в день, кроме воскресенья. Будущие записи группы заменятся новыми.")
            .setPositiveButton("Составить") { _, _ ->
                Thread {
                    try {
                        httpGet("$dutyUrl?action=gen&group=${URLEncoder.encode(group, "UTF-8")}")
                        runOnUiThread {
                            Toast.makeText(this, "Расписание составлено", Toast.LENGTH_SHORT).show()
                            renderDuties()
                        }
                    } catch (e: Exception) {
                        runOnUiThread { Toast.makeText(this, "Нет сети — не получилось", Toast.LENGTH_SHORT).show() }
                    }
                }.start()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    // Список группы: добавить/убрать студентов
    private fun showStudentsDialog() {
        val group = entity
        if (group == null) { Toast.makeText(this, "Сначала укажите группу", Toast.LENGTH_SHORT).show(); return }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(40, 20, 40, 10)
        AlertDialog.Builder(this)
            .setTitle("Список группы")
            .setView(box)
            .setPositiveButton("Готово", null)
            .show()
        fillStudentsBox(box, group)
    }

    private fun fillStudentsBox(box: LinearLayout, group: String) {
        box.removeAllViews()
        val status = TextView(this)
        status.text = "Загружаю…"
        status.setTextColor(col("#5A6B7A", "#8FA3B5"))
        box.addView(status)

        Thread {
            var names: List<String> = emptyList()
            var error: String? = null
            try {
                val (code, resp) = httpGet("$dutyUrl?action=students&group=${URLEncoder.encode(group, "UTF-8")}")
                if (code == 200) {
                    val arr = JSONObject(resp).optJSONArray("results") ?: JSONArray()
                    names = (0 until arr.length()).map { arr.optString(it) }
                } else error = "Ошибка сервера (HTTP $code)"
            } catch (e: Exception) { error = "Нет сети" }
            runOnUiThread {
                box.removeAllViews()
                if (error != null) {
                    val t = TextView(this)
                    t.text = error
                    t.setTextColor(col("#C62828", "#FF8A80"))
                    box.addView(t)
                    return@runOnUiThread
                }
                if (names.isEmpty()) {
                    val t = TextView(this)
                    t.text = "Пока никого нет — добавьте первого."
                    t.setTextColor(col("#5A6B7A", "#8FA3B5"))
                    box.addView(t)
                }
                for (name in names) {
                    val row = LinearLayout(this)
                    row.orientation = LinearLayout.HORIZONTAL
                    row.gravity = Gravity.CENTER_VERTICAL
                    val tv = TextView(this)
                    tv.text = name
                    tv.setTextColor(col("#16212C", "#FFFFFF"))
                    tv.textSize = 16f
                    tv.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    val del = TextView(this)
                    del.text = "🗑"
                    del.textSize = 16f
                    del.setPadding(20, 8, 0, 8)
                    del.setOnClickListener {
                        Thread {
                            try {
                                httpGet("$dutyUrl?action=delstudent&group=${URLEncoder.encode(group, "UTF-8")}&name=${URLEncoder.encode(name, "UTF-8")}")
                            } catch (e: Exception) { }
                            runOnUiThread { fillStudentsBox(box, group) }
                        }.start()
                    }
                    row.addView(tv)
                    row.addView(del)
                    box.addView(row)
                }
                val input = EditText(this)
                input.hint = "Фамилия студента"
                box.addView(input, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 16 })
                val add = Button(this)
                add.text = "Добавить в группу"
                add.setOnClickListener {
                    val nm = input.text.toString().trim()
                    if (nm.isEmpty()) { Toast.makeText(this, "Введите фамилию", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                    Thread {
                        try {
                            httpGet("$dutyUrl?action=addstudent&group=${URLEncoder.encode(group, "UTF-8")}&name=${URLEncoder.encode(nm, "UTF-8")}")
                        } catch (e: Exception) { }
                        runOnUiThread { fillStudentsBox(box, group) }
                    }.start()
                }
                box.addView(add, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 })
            }
        }.start()
    }

    // Ручное назначение на дату
    private fun addDutyDialog() {
        val group = entity
        if (group == null) { Toast.makeText(this, "Сначала укажите группу", Toast.LENGTH_SHORT).show(); return }
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            val dateStr = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)
            val input = EditText(this)
            input.hint = "Фамилия дежурного"
            AlertDialog.Builder(this)
                .setTitle("Дежурный на ${human(dateStr)}")
                .setView(input)
                .setPositiveButton("Добавить") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Введите фамилию", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }
                    Thread {
                        try {
                            val (code, _) = httpGet("$dutyUrl?action=add&group=${URLEncoder.encode(group, "UTF-8")}&date=${URLEncoder.encode(dateStr, "UTF-8")}&name=${URLEncoder.encode(name, "UTF-8")}")
                            runOnUiThread {
                                if (code == 200) {
                                    Toast.makeText(this, "Дежурный добавлен в общую таблицу", Toast.LENGTH_SHORT).show()
                                    renderDuties()
                                } else Toast.makeText(this, "Ошибка сервера (HTTP $code)", Toast.LENGTH_SHORT).show()
                            }
                        } catch (e: Exception) {
                            runOnUiThread { Toast.makeText(this, "Нет сети — дежурный не добавлен", Toast.LENGTH_SHORT).show() }
                        }
                    }.start()
                }
                .setNegativeButton("Отмена", null)
                .show()
        },
        cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
            datePicker.minDate = System.currentTimeMillis() - 86400000L
            datePicker.maxDate = System.currentTimeMillis() + 31L * 86400000L
        }.show()
    }

    private fun dutyFile(group: String): File {
        val safe = group.replace(Regex("[^A-Za-z0-9А-Яа-яЁё_-]"), "_")
        return File(filesDir, "duty_$safe.json")
    }

    // ---------- избранное и поиск ----------

    private fun renderFavs() {
        favContainer.removeAllViews()
        val favs = favs()
        if (favs.length() == 0) {
            val t = TextView(this)
            t.text = "Пока пусто. Найдите группу — и она появится здесь."
            t.setTextColor(col("#5A6B7A", "#8FA3B5"))
            favContainer.addView(t)
            return
        }
        for (i in 0 until favs.length()) {
            val name = favs.optString(i)
            val card = cardView()
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            val star = TextView(this)
            star.text = "★"
            star.setTextColor(col("#0288D1", "#4FC3F7"))
            star.textSize = 18f
            star.setPadding(0, 0, 20, 0)
            val nameView = TextView(this)
            nameView.text = name
            nameView.setTextColor(col("#16212C", "#FFFFFF"))
            nameView.textSize = 17f
            nameView.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            val del = TextView(this)
            del.text = "🗑"
            del.textSize = 16f
            del.setPadding(20, 0, 0, 0)
            del.setOnClickListener {
                val arr = favs()
                val newArr = JSONArray()
                for (j in 0 until arr.length()) if (arr.optString(j) != name) newArr.put(arr.optString(j))
                prefs().edit().putString("favs", newArr.toString()).apply()
                renderFavs()
            }
            card.setOnClickListener { select(name) }
            row.addView(star)
            row.addView(nameView)
            row.addView(del)
            card.addView(row)
            favContainer.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 14 })
        }
    }

    private fun favs(): JSONArray {
        return try { JSONArray(prefs().getString("favs", "[]")) } catch (e: Exception) { JSONArray() }
    }

    private fun resolve(query: String) {
        try {
            val (code, resp) = httpGet("$base/resolve?entity_type=$searchType&query=${URLEncoder.encode(query, "UTF-8")}")
            if (code != 200) { runOnUiThread { textSearchStatus.text = "Ошибка поиска (HTTP $code)" }; return }
            val names = extractNames(JSONObject(resp))
            when {
                names.isEmpty() -> runOnUiThread { textSearchStatus.text = "Ничего не найдено" }
                names.size == 1 -> select(names[0])
                else -> runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("Выберите")
                        .setItems(names.toTypedArray()) { _, which -> select(names[which]) }
                        .show()
                }
            }
        } catch (e: Exception) { runOnUiThread { textSearchStatus.text = "Сеть недоступна: ${e.message}" } }
    }

    private fun select(name: String) {
        entity = name
        val arr = favs()
        val already = (0 until arr.length()).any { arr.optString(it) == name }
        if (!already) arr.put(name)
        prefs().edit().putString("entity", name).putString("favs", arr.toString()).apply()
        editSettingsGroup.setText(name)
        refresh()
        showScreen("home")
    }

    // ---------- сезонные фразы ----------

    private fun seasonQuote(): String {
        val month = Calendar.getInstance().get(Calendar.MONTH) + 1
        val list = when (month) {
            12, 1, 2 -> winter
            3, 4, 5 -> spring
            6, 7, 8 -> summer
            else -> autumn
        }
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        return list[day % list.size]
    }

    // ---------- разбор ответа сервера ----------

    private fun extractNames(json: JSONObject): List<String> {
        val out = ArrayList<String>()
        val arr = json.optJSONArray("results") ?: json.optJSONArray("matches") ?: json.optJSONArray("items")
        val list = arr ?: run {
            val keys = json.keys()
            while (keys.hasNext()) {
                val v = json.opt(keys.next())
                if (v is JSONArray && v.length() > 0) return@run v
            }
            null
        } ?: return out
        for (i in 0 until list.length()) {
            val item = list.get(i)
            val name = when (item) {
                is String -> item
                is JSONObject -> pick(item, listOf("name", "entity", "title", "group", "value", "full_name", "label"))
                else -> null
            }
            if (!name.isNullOrBlank() && !out.contains(name)) out.add(name)
        }
        return out
    }

    private fun extractPairs(json: JSONObject, d: String): JSONArray {
        val result = JSONArray()
        val pairs = findDay(json, d)?.optJSONArray("lessons") ?: findPairs(json) ?: return result
        for (i in 0 until pairs.length()) {
            val p = pairs.optJSONObject(i) ?: continue
            val item = JSONObject()
            item.put("start", p.optString("start_time", p.optString("time_start", "")))
            item.put("end", p.optString("end_time", p.optString("time_end", "")))
            item.put("subject", pick(p, listOf("subject", "name", "title", "discipline", "lesson", "course")) ?: "?")
            item.put("room", pick(p, listOf("room", "audience", "cabinet", "classroom", "place")) ?: "")
            item.put("teacher", joinList(p, listOf("teacher", "teachers", "teacher_name", "tutor")) ?: "")
            item.put("subgroup", pick(p, listOf("subgroup", "sub_group", "podgroup", "group_name")) ?: "")
            result.put(item)
        }
        return result
    }

    private fun findDay(json: JSONObject, d: String): JSONObject? {
        val days = json.optJSONArray("days") ?: return null
        for (i in 0 until days.length()) {
            val o = days.optJSONObject(i) ?: continue
            if (o.optString("date") == d) return o
        }
        return days.optJSONObject(0)
    }

    private fun findPairs(json: JSONObject): JSONArray? {
        for (key in listOf("pairs", "lessons", "items", "classes", "schedule")) {
            val v = json.opt(key) ?: continue
            if (v is JSONArray) return v
            if (v is JSONObject) findPairs(v)?.let { return it }
        }
        for (key in json.keys()) {
            val v = json.opt(key)
            if (v is JSONObject) findPairs(v)?.let { return it }
        }
        return null
    }

    private fun pick(obj: JSONObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.opt(k)
            if (v != null && v.toString().isNotBlank() && v.toString() != "null") return v.toString()
        }
        return null
    }

    private fun joinList(p: JSONObject, keys: List<String>): String? {
        for (k in keys) {
            when (val v = p.opt(k)) {
                null -> continue
                is JSONArray -> {
                    if (v.length() == 0) continue
                    val parts = ArrayList<String>()
                    for (i in 0 until v.length()) {
                        when (val item = v.get(i)) {
                            is JSONObject -> parts.add(pick(item, listOf("name", "full_name", "title", "short_name", "value")) ?: item.toString())
                            else -> parts.add(item.toString())
                        }
                    }
                    val joined = parts.filter { it.isNotBlank() }.joinToString(", ")
                    if (joined.isNotBlank()) return joined
                }
                else -> if (v.toString().isNotBlank() && v.toString() != "null" && v.toString() != "[]") return v.toString()
            }
        }
        return null
    }

    // ---------- даты ----------

    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    private fun shiftDate(d: String, days: Int): String {
        val c = Calendar.getInstance()
        c.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d)!!
        c.add(Calendar.DAY_OF_YEAR, days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
    }

    private fun shift(days: Int) { date = shiftDate(date, days); refresh() }

    private fun human(d: String): String = try {
        SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(d)!!
        )
    } catch (e: Exception) { d }

    private fun relativeDay(): String {
        val diff = try {
            val a = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(today())!!
            val b = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)!!
            ((b.time - a.time) / 86400000L).toInt()
        } catch (e: Exception) { 0 }
        return when (diff) {
            0 -> "Сегодня"
            1 -> "Завтра"
            -1 -> "Вчера"
            else -> human(date)
        }
    }

    // ---------- сеть ----------

    private fun httpGet(url: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally { conn.disconnect() }
    }
}
