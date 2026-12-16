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
    private var entity: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        editGroup = findViewById(R.id.editGroup)
        textStatus = findViewById(R.id.textStatus)
        textResult = findViewById(R.id.textResult)

        val prefs = getSharedPreferences("kkepik", MODE_PRIVATE)
        val saved = prefs.getString("entity", null)
        if (saved != null) {
            entity = saved
            editGroup.setText(saved)
            textStatus.text = "Группа: $saved"
            load(dateString(0))
        }

        findViewById<Button>(R.id.btnFind).setOnClickListener {
            val q = editGroup.text.toString().trim()
            if (q.isEmpty()) { Toast.makeText(this, "Введите номер группы", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
            textStatus.text = "Ищу группу…"; textResult.text = ""
            Thread { resolve(q) }.start()
        }
        findViewById<Button>(R.id.btnToday).setOnClickListener { load(dateString(0)) }
        findViewById<Button>(R.id.btnTomorrow).setOnClickListener { load(dateString(1)) }
        findViewById<Button>(R.id.btnPickDate).setOnClickListener { pickDate() }
    }

    private fun dateString(daysFromToday: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, daysFromToday)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun pickDate() {
        val cal = Calendar.getInstance()
        DatePickerDialog(this, { _, y, m, d ->
            val c = Calendar.getInstance(); c.set(y, m, d)
            val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            load(df.format(c.time))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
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

    private fun resolve(query: String) {
        try {
            val (code, body) = httpGet("$base/resolve?entity_type=group&query=${URLEncoder.encode(query, "UTF-8")}")
            if (code != 200) { ui("Ошибка поиска (HTTP $code)"); return }
            val names = extractNames(JSONObject(body))
            when {
                names.isEmpty() -> ui("Группа не найдена")
                names.size == 1 -> select(names[0])
                else -> runOnUiThread {
                    textStatus.text = "Найдено несколько групп — выберите"
                    AlertDialog.Builder(this)
                        .setTitle("Выберите группу")
                        .setItems(names.toTypedArray()) { _, which -> select(names[which]) }
                        .show()
                }
            }
        } catch (e: Exception) { ui("Сеть недоступна: ${e.message}") }
    }

    // Вытаскиваем названия групп из ответа resolve, независимо от точной схемы
    private fun extractNames(json: JSONObject): List<String> {
        val out = ArrayList<String>()
        val arr = json.optJSONArray("results") ?: json.optJSONArray("matches") ?: json.optJSONArray("items")
        val list = arr ?: run {
            // возможно, ответ — просто массив в объекте-обёртке, ищем любой массив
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

    private fun pick(obj: JSONObject, keys: List<String>): String? {
        for (k in keys) {
            val v = obj.opt(k)
            if (v != null && v.toString().isNotBlank()) return v.toString()
        }
        return null
    }

    private fun select(name: String) {
        entity = name
        getSharedPreferences("kkepik", MODE_PRIVATE).edit().putString("entity", name).apply()
        ui("Группа выбрана: $name")
        load(dateString(0))
    }

    private fun ui(msg: String) = runOnUiThread { textStatus.text = msg }

    private fun load(date: String) {
        val ent = entity
        if (ent == null) { ui("Сначала выберите группу"); return }
        textStatus.text = "Загружаю расписание на $date…"
        textResult.text = ""
        Thread {
            try {
                val url = "$base/schedule?entity_type=group&entity=${URLEncoder.encode(ent, "UTF-8")}&date=$date"
                val (code, body) = httpGet(url)
                if (code != 200) { ui("Ошибка сервера (HTTP $code)"); return@Thread }
                val json = JSONObject(body)
                val text = render(json, date)
                runOnUiThread { textStatus.text = "Группа $ent — $date"; textResult.text = text }
            } catch (e: Exception) { ui("Ошибка загрузки: ${e.message}") }
        }.start()
    }

    private fun render(json: JSONObject, date: String): String {
        val sb = StringBuilder()
        val status = json.optString("status", "")
        when (status) {
            "no_lessons" -> return "Занятий нет (выходной или нет пар)"
            "missing" -> return "Данных на эту дату пока нет"
            "entity_not_found" -> return "Группа не найдена в расписании на эту дату"
            "invalid_source" -> return "Источник расписания не обработан — попробуйте позже"
        }
        val pairs = findPairs(json)
        if (pairs == null || pairs.length() == 0) {
            return "Пары не найдены.\n\n(сырой ответ:\n${body(json)})" // запасной вариант
        }
        for (i in 0 until pairs.length()) {
            when (val p = pairs.get(i)) {
                is JSONObject -> {
                    val time = pick(p, listOf("time", "time_range", "period")) ?: run {
                        val s = pick(p, listOf("time_start", "start", "time_from", "from"))
                        val e = pick(p, listOf("time_end", "end", "time_to", "to"))
                        if (s != null || e != null) "$s – $e" else null
                    } ?: "?"
                    val subj = pick(p, listOf("subject", "name", "discipline", "lesson", "pair", "course")) ?: "?"
                    val room = pick(p, listOf("room", "audience", "cabinet", "classroom", "place"))
                    val teacher = pick(p, listOf("teacher", "teachers", "teacher_name", "tutor"))
                    val sub = pick(p, listOf("subgroup", "subgroups", "group_part"))
                    sb.append("№${i + 1}  $time\n$subj")
                    if (room != null) sb.append("\nкаб. $room")
                    if (teacher != null) sb.append("\n$teacher")
                    if (sub != null) sb.append("\n($sub)")
                    sb.append("\n\n")
                }
                else -> sb.append(p.toString()).append("\n\n")
            }
        }
        val note = json.optString("note", "")
        if (note.isNotBlank()) sb.append("Примечание: $note")
        return sb.toString().trimEnd()
    }

    // ищем массив пар в разных возможных местах ответа
    private fun findPairs(json: JSONObject): JSONArray? {
        for (key in listOf("pairs", "lessons", "items", "classes", "schedule", "day")) {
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

    private fun body(json: JSONObject) = json.toString(1).take(600)
}
