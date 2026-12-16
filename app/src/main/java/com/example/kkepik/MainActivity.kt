package com.example.kkepik

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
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
    private lateinit var editGroup: EditText
    private lateinit var textStatus: TextView
    private lateinit var textResult: TextView
    private lateinit var tvDate: TextView
    private lateinit var btnAddDuty: Button

    private var entity: String? = null
    private var date: String = ""
    private var mode = "schedule"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        editGroup = findViewById(R.id.editGroup)
        textStatus = findViewById(R.id.textStatus)
        textResult = findViewById(R.id.textResult)
        tvDate = findViewById(R.id.tvDate)
        btnAddDuty = findViewById(R.id.btnAddDuty)

        val prefs = getSharedPreferences("kkepik", MODE_PRIVATE)
        entity = prefs.getString("entity", null)
        date = prefs.getString("last_date", null) ?: today()
        if (entity != null) editGroup.setText(entity)
        tvDate.text = human(date)

        findViewById<Button>(R.id.btnFind).setOnClickListener {
            val q = editGroup.text.toString().trim()
            if (q.isEmpty()) {
                Toast.makeText(this, "Введите группу, кабинет или фамилию", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            textStatus.text = "Ищу…"
            textResult.text = ""
            Thread { resolve(q) }.start()
        }
        findViewById<Button>(R.id.btnPrev).setOnClickListener { shift(-1) }
        findViewById<Button>(R.id.btnNext).setOnClickListener { shift(1) }
        findViewById<Button>(R.id.btnToday).setOnClickListener { date = today(); refresh() }
        findViewById<Button>(R.id.btnTomorrow).setOnClickListener { date = shiftDate(today(), 1); refresh() }
        findViewById<Button>(R.id.btnPickDate).setOnClickListener { pickDate() }

        findViewById<Button>(R.id.btnModeSchedule).setOnClickListener { mode = "schedule"; refresh() }
        findViewById<Button>(R.id.btnModeDuty).setOnClickListener { mode = "duty"; refresh() }
        btnAddDuty.setOnClickListener { addDutyDialog() }

        refresh()
    }

    private fun prefs() = getSharedPreferences("kkepik", MODE_PRIVATE)

    private fun refresh() {
        prefs().edit().putString("last_date", date).apply()
        tvDate.text = human(date)
        btnAddDuty.visibility = if (mode == "duty") Button.VISIBLE else Button.GONE
        val ent = entity ?: run {
            textStatus.text = "Сначала найдите группу"
            return
        }
        if (mode == "duty") {
            textStatus.text = "Дежурства — $ent"
            textResult.text = dutiesText(ent)
            return
        }
        textStatus.text = "Загружаю расписание…"
        textResult.text = ""
        Thread {
            try {
                val url = "$base/schedule?entity_type=group&entity=${URLEncoder.encode(ent, "UTF-8")}&date=$date"
                val (code, resp) = httpGet(url)
                if (code != 200) { ui("Ошибка сервера (HTTP $code)"); return@Thread }
                val text = render(JSONObject(resp), date)
                runOnUiThread { textStatus.text = "$ent — ${human(date)}"; textResult.text = text }
            } catch (e: Exception) { ui("Сеть недоступна: ${e.message}") }
        }.start()
    }

    private fun resolve(query: String) {
        try {
            val (code, resp) = httpGet("$base/resolve?entity_type=group&query=${URLEncoder.encode(query, "UTF-8")}")
            if (code != 200) { ui("Ошибка поиска (HTTP $code)"); return }
            val names = extractNames(JSONObject(resp))
            when {
                names.isEmpty() -> ui("Ничего не найдено")
                names.size == 1 -> select(names[0])
                else -> runOnUiThread {
                    AlertDialog.Builder(this)
                        .setTitle("Выберите группу")
                        .setItems(names.toTypedArray()) { _, which -> select(names[which]) }
                        .show()
                }
            }
        } catch (e: Exception) { ui("Сеть недоступна: ${e.message}") }
    }

    private fun select(name: String) {
        entity = name
        prefs().edit().putString("entity", name).apply()
        runOnUiThread { editGroup.setText(name) }
        refresh()
    }

    private fun ui(msg: String) = runOnUiThread { textStatus.text = msg }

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

    private fun pickDate() {
        val c = Calendar.getInstance()
        try { c.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date)!! } catch (e: Exception) {}
        DatePickerDialog(this, { _, y, m, dd ->
            val cal = Calendar.getInstance(); cal.set(y, m, dd)
            date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            refresh()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun dutyFile(group: String): File {
        val safe = group.replace(Regex("[^A-Za-z0-9А-Яа-яЁё_-]"), "_")
        return File(filesDir, "duty_$safe.json")
    }

    private fun dutiesText(group: String): String {
        val f = dutyFile(group)
        if (!f.exists()) return "Дежурств пока нет.\n\nВыберите дату стрелками и нажмите «+ Дежурный»."
        val sb = StringBuilder()
        try {
            val arr = JSONObject(f.readText()).optJSONArray("duties") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                sb.append("${o.optString("date", "?")} — ${o.optString("name", "?")}")
                val note = o.optString("note", "")
                if (note.isNotBlank()) sb.append(" ($note)")
                sb.append("\n")
            }
        } catch (e: Exception) { return "Ошибка чтения дежурств: ${e.message}" }
        return if (sb.trim().isEmpty()) "Дежурств пока нет.\n\nВыберите дату стрелками и нажмите «+ Дежурный»." else "Дежурства:\n\n$sb"
    }

    private fun addDutyDialog() {
        if (entity == null) { Toast.makeText(this, "Сначала найдите группу", Toast.LENGTH_SHORT).show(); return }
        val input = EditText(this)
        input.hint = "Фамилия дежурного"
        AlertDialog.Builder(this)
            .setTitle("Дежурный на ${human(date)}")
            .setView(input)
            .setPositiveButton("Добавить") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    addDuty(name)
                    Toast.makeText(this, "Добавлено", Toast.LENGTH_SHORT).show()
                    refresh()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun addDuty(name: String) {
        val f = dutyFile(entity!!)
        val json = if (f.exists()) try { JSONObject(f.readText()) } catch (e: Exception) { JSONObject() } else JSONObject()
        val arr = json.optJSONArray("duties") ?: JSONArray()
        val item = JSONObject()
        item.put("date", date)
        item.put("name", name)
        arr.put(item)
        json.put("duties", arr)
        f.writeText(json.toString())
    }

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

    private fun render(json: JSONObject, d: String): String {
        val cov = json.optJSONObject("coverage")
        if (cov != null) {
            when {
                cov.optInt("entity_not_found", 0) == 1 -> return "Группа не найдена в расписании"
                cov.optInt("invalid_source", 0) == 1 -> return "Источник расписания не обработан — попробуйте позже"
                cov.optInt("missing", 0) == 1 -> return "Расписание на эту дату ещё не пришло"
                cov.optInt("no_lessons", 0) == 1 -> return "Занятий нет (выходной или нет пар)"
            }
        }
        val pairs = findDay(json, d)?.optJSONArray("lessons") ?: findPairs(json)
        if (pairs == null || pairs.length() == 0) return "На эту дату пар нет или расписание ещё не пришло"
        val sb = StringBuilder()
        for (i in 0 until pairs.length()) {
            val p = pairs.optJSONObject(i) ?: continue
            val s = p.optString("start_time", p.optString("time_start", ""))
            val e = p.optString("end_time", p.optString("time_end", ""))
            val time = if (s.isNotBlank() || e.isNotBlank()) "$s – $e" else "?"
            val subj = pick(p, listOf("subject", "name", "title", "discipline", "lesson", "course")) ?: "?"
            val room = pick(p, listOf("room", "audience", "cabinet", "classroom", "place"))
            val teacher = joinList(p, listOf("teacher", "teachers", "teacher_name", "tutor"))
            val sub = joinList(p, listOf("subgroup", "subgroups", "group_part"))
            sb.append("№${i + 1}  $time\n$subj")
            if (room != null) sb.append("\nкаб. $room")
            if (teacher != null) sb.append("\n$teacher")
            if (sub != null) sb.append("\n($sub)")
            sb.append("\n\n")
        }
        return sb.toString().trimEnd()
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
            if (v != null && v.toString().isNotBlank()) return v.toString()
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
                else -> if (v.toString().isNotBlank() && v.toString() != "[]") return v.toString()
            }
        }
        return null
    }
}
