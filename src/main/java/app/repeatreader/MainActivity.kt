package app.repeatreader

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import java.util.Locale
import android.speech.tts.TextToSpeech
import android.view.*
import android.widget.*

class MainActivity : Activity() {
    private var tts: TextToSpeech? = null
    private var engines = listOf<String>()
    private var voices = listOf("")
    private var engine = ""
    private var voice = ""
    private lateinit var text: EditText
    private lateinit var count: EditText
    private lateinit var gap: Param
    private lateinit var speed: Param
    private lateinit var pitch: Param
    private val teal = Color.parseColor("#2E9E92")
    private lateinit var voiceBox: Spinner
    private lateinit var clear: Button
    private val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }

    private class Param(var value: Double)

    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun shape(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun title(s: String) = TextView(this).apply { text = s; textSize = 15f; setTextColor(teal); setPadding(0, 0, 0, dp(6)) }
    private fun button(s: String, run: () -> Unit) = Button(this).apply {
        text = s
        isAllCaps = false
        textSize = 16f
        stateListAnimator = null
        background = shape(teal)
        setTextColor(Color.WHITE)
        setOnClickListener { run() }
    }
    private fun card(page: LinearLayout, name: String) = column().also {
        it.background = shape(0x18888888)
        it.setPadding(dp(16), dp(14), dp(16), dp(14))
        it.addView(title(name))
        page.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    }

    private fun param(page: LinearLayout, name: String, min: Double, max: Double, step: Double, start: Double): Param {
        val box = card(page, name)
        val p = Param(start.coerceIn(min, max))
        fun show(v: Double) = String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            gravity = Gravity.CENTER
            textSize = 22f
            setText(show(p.value))
        }
        val bar = SeekBar(this).apply {
            this.max = Math.round((max - min) / step).toInt()
            progress = Math.round((p.value - min) / step).toInt()
            progressTintList = ColorStateList.valueOf(teal)
            thumbTintList = ColorStateList.valueOf(teal)
        }
        fun move(d: Double) {
            input.setText(show((p.value + d).coerceIn(min, max)))
        }
        val line = row()
        line.addView(button("−") { move(-step) }, dp(56), dp(48))
        line.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        line.addView(button("+") { move(step) }, dp(56), dp(48))
        box.addView(line)
        box.addView(bar, LinearLayout.LayoutParams(-1, dp(44)))
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val v = s.toString().toDoubleOrNull() ?: return
                p.value = v.coerceIn(min, max)
                bar.progress = Math.round((p.value - min) / step).toInt()
            }
        })
        input.setOnFocusChangeListener { _, focus -> if (!focus) input.setText(show(p.value)) }
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, n: Int, user: Boolean) {
                if (user) input.setText(show(min + n * step))
            }
            override fun onStartTrackingTouch(s: SeekBar?) { input.clearFocus() }
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        return p
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val root = column().apply { setBackgroundColor(if (dark) Color.parseColor("#121212") else Color.WHITE) }
        root.addView(TextView(this).apply {
            this.text = "Repeat Reader"
            textSize = 22f
            setTextColor(Color.WHITE)
            setBackgroundColor(teal)
            setPadding(dp(20), dp(16), dp(20), dp(16))
        })
        val tabs = row()
        root.addView(tabs)
        val pages = List(3) { column().apply { setPadding(dp(16), dp(12), dp(16), dp(12)) } }
        val holder = column()
        pages.forEach { holder.addView(it) }
        root.addView(ScrollView(this).apply { addView(holder) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val tabViews = mutableListOf<TextView>()
        fun select(n: Int) {
            currentFocus?.clearFocus()
            pages.forEachIndexed { i, v -> v.visibility = if (i == n) View.VISIBLE else View.GONE }
            tabViews.forEachIndexed { i, v -> v.setTextColor(if (i == n) teal else Color.GRAY) }
        }
        listOf("TEXT", "PLAYBACK", "VOICE").forEachIndexed { i, name ->
            val v = TextView(this).apply {
                this.text = name
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(14))
                setOnClickListener { select(i) }
            }
            tabViews.add(v)
            tabs.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
        }
        select(0)

        text = EditText(this).apply { minLines = 10; gravity = Gravity.TOP; hint = "বাংলা / English text likhun" }
        text.setText(prefs.getString("text", ""))
        card(pages[0], "Text").addView(text)

        count = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; textSize = 22f }
        count.setText(prefs.getString("count", "20"))
        card(pages[1], "Loop count (0 = infinite)").addView(count)
        gap = param(pages[1], "Interval (seconds)", 0.0, 60.0, 0.1, prefs.getFloat("gapS", 2f).toDouble())

        val engineBox = Spinner(this)
        card(pages[2], "TTS engine").addView(engineBox)
        voiceBox = Spinner(this)
        card(pages[2], "Language / Voice").addView(voiceBox)
        speed = param(pages[2], "Speed", 0.25, 3.0, 0.05, prefs.getFloat("speed", 1f).toDouble())
        pitch = param(pages[2], "Pitch", 0.5, 2.0, 0.05, prefs.getFloat("pitch", 1f).toDouble())
        clear = button("") {
            send("stop")
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            showCache()
        }
        pages[2].addView(clear)

        val bottom = column().apply { setPadding(dp(16), dp(6), dp(16), dp(10)) }
        val status = TextView(this).apply { this.text = PlayerService.status; textSize = 18f; setPadding(0, 0, 0, dp(6)) }
        bottom.addView(status)
        val controls = row()
        lateinit var pause: Button
        fun pauseLabel() { pause.text = if (PlayerService.status == "Paused") "⏯ Resume" else "⏸ Pause" }
        pause = button("") { send(if (PlayerService.status == "Paused") "resume" else "pause") }
        pauseLabel()
        listOf(button("▶ Play") { play() }, pause, button("⏹ Stop") { send("stop") }).forEach {
            controls.addView(it, LinearLayout.LayoutParams(0, dp(56), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        bottom.addView(controls)
        root.addView(bottom)

        root.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(root)
        PlayerService.listener = { status.text = PlayerService.status; pauseLabel(); showCache() }

        engine = prefs.getString("engine", "").orEmpty()
        voice = prefs.getString("voice", "").orEmpty()
        tts = TextToSpeech(this) {
            val list = tts?.engines.orEmpty()
            engines = list.map { it.name }
            if (engine !in engines) engine = tts?.defaultEngine.orEmpty()
            fill(engineBox, list.map { it.label }, engines.indexOf(engine)) { i ->
                if (engines[i] != engine) voice = ""
                engine = engines[i]
                loadVoices()
            }
        }
        if (android.os.Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    private fun fill(s: Spinner, items: List<String>, selected: Int, onPick: (Int) -> Unit) {
        s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
        s.setSelection(selected.coerceAtLeast(0))
        s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) = onPick(i)
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    private fun loadVoices() {
        tts?.shutdown()
        val wanted = engine
        voices = listOf("")
        tts = TextToSpeech(this, { result ->
            window.decorView.post {
                if (wanted != engine) return@post
                if (result != TextToSpeech.SUCCESS) toast("Engine start holo na")
                val found = runCatching { tts?.voices?.map { it.name to it.locale.toLanguageTag() } }
                    .getOrNull().orEmpty().sortedBy { it.second }
                voices = listOf("", "lang:bn-BD", "lang:en-US") + found.map { it.first }
                val names = listOf("Engine default", "Bangla (bn-BD)", "English (en-US)") +
                    found.map { "${it.second} · ${it.first}" }
                fill(voiceBox, names, voices.indexOf(voice)) { voice = voices[it] }
            }
        }, wanted)
    }

    private fun play() {
        val s = text.text.toString().trim()
        if (s.isEmpty()) return toast("Age text likhun")
        if (s.length > TextToSpeech.getMaxSpeechInputLength()) return toast("Text onek boro, choto korun")
        if (engine.isEmpty()) return toast("Kono TTS engine pawa jay ni")
        save()
        startForegroundService(Intent(this, PlayerService::class.java).setAction("play")
            .putExtra("text", s).putExtra("engine", engine).putExtra("voice", voice)
            .putExtra("count", count.text.toString().toIntOrNull() ?: 0)
            .putExtra("gap", Math.round(gap.value * 1000))
            .putExtra("speed", speed.value.toFloat()).putExtra("pitch", pitch.value.toFloat()))
    }

    private fun send(a: String) { startService(Intent(this, PlayerService::class.java).setAction(a)) }
    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_LONG).show() }
    private fun showCache() {
        val bytes = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        clear.text = "Clear cache (${bytes / 1024} KB)"
    }
    private fun save() = prefs.edit().putString("text", text.text.toString()).putString("engine", engine)
        .putString("voice", voice).putString("count", count.text.toString()).putFloat("gapS", gap.value.toFloat())
        .putFloat("speed", speed.value.toFloat()).putFloat("pitch", pitch.value.toFloat()).apply()

    override fun onResume() { super.onResume(); showCache() }
    override fun onPause() { save(); super.onPause() }
    override fun onDestroy() {
        PlayerService.listener = null
        tts?.shutdown()
        super.onDestroy()
    }
}
