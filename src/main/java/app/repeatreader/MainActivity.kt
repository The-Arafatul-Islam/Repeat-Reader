package app.repeatreader

import android.app.*
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.*
import android.widget.*
import java.util.Locale

open class Base : Activity() {
    protected val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }
    protected var dark = false
    private var mode = 0
    protected fun c(light: String, night: String) = Color.parseColor(if (dark) night else light)
    protected val teal get() = c("#00796B", "#4DB6AC")
    protected val onTeal get() = c("#FFFFFF", "#003731")
    protected val bg get() = c("#F5FAF9", "#0E1514")
    protected val surface get() = c("#E6F2F0", "#1A2422")
    protected val ink get() = c("#171D1C", "#DDE4E2")

    override fun onCreate(state: Bundle?) {
        mode = prefs.getInt("theme", 0)
        val system = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        dark = if (mode == 0) system else mode == 2
        setTheme(if (dark) android.R.style.Theme_DeviceDefault else android.R.style.Theme_DeviceDefault_Light)
        super.onCreate(state)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
    }

    protected fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    protected fun shape(color: Int, r: Int = 20) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    protected fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    protected fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    protected fun label(s: String, size: Float = 15f, color: Int = ink) =
        TextView(this).apply { text = s; textSize = size; setTextColor(color); setPadding(0, dp(4), 0, dp(4)) }
    protected fun button(s: String, run: () -> Unit) = Button(this).apply {
        text = s
        isAllCaps = false
        textSize = 15f
        stateListAnimator = null
        minWidth = 0
        minimumWidth = 0
        setPadding(dp(8), 0, dp(8), 0)
        background = shape(teal, 28)
        setTextColor(onTeal)
        setOnClickListener { run() }
    }
    protected fun card(page: LinearLayout, name: String) = column().also {
        it.background = shape(surface)
        it.setPadding(dp(16), dp(14), dp(16), dp(14))
        it.addView(label(name, 14f, teal))
        page.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    }
    protected fun show(root: View) {
        root.setBackgroundColor(bg)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(root)
        val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
    }
}

class AboutActivity : Base() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val box = column().apply { setPadding(dp(20), dp(16), dp(20), dp(20)) }
        fun open(url: String) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(this, "No browser found", Toast.LENGTH_LONG).show() }
        }
        box.addView(button("← Back") { finish() }, -2, dp(44))
        box.addView(ImageView(this).apply { setImageResource(applicationInfo.icon) }, LinearLayout.LayoutParams(-1, dp(96)).apply { topMargin = dp(16) })
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        listOf(label("Repeat Reader", 24f), label("Version $version", 14f, teal)).forEach { it.gravity = Gravity.CENTER; box.addView(it) }
        card(box, "About").addView(label("Repeat Reader helps you memorize study material. Type a word or sentence, turn it into audio, and listen to it on a loop as many times as you need."))
        val credits = card(box, "Credits")
        credits.addView(label("Arafatul Islam", 18f))
        credits.addView(label("Vibe Coder · App Idea · Bug Hunter"))
        credits.addView(label("https://github.com/The-Arafatul-Islam", 14f, teal).apply { setOnClickListener { open(text.toString()) } })
        credits.addView(label("Claude (Anthropic)", 18f))
        credits.addView(label("Code Writer"))
        box.addView(button("Updates & Source Code on GitHub") { open("https://github.com/The-Arafatul-Islam/Repeat-Reader") }, -1, dp(52))
        show(ScrollView(this).apply { addView(box) })
    }
}

class MainActivity : Base() {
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
    private lateinit var voiceBox: Spinner
    private lateinit var clear: Button

    private class Param(var value: Double) { var set: (Double) -> Unit = {} }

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
        p.set = { input.setText(show(it)) }
        return p
    }

    private fun spell(input: String) = input.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString("  ") { word ->
        val core = word.trimEnd { !it.isLetterOrDigit() }
        val tail = word.substring(core.length)
        val letters = core.filter { it.isLetterOrDigit() }.toList().joinToString(", ")
        if (letters.isEmpty()) word
        else letters + tail.ifEmpty { "," } + " " + word + (if (word.endsWith(".")) "" else ".")
    }.let { if (it.isEmpty()) it else ",$it" }

    private fun spellDialog() {
        val input = EditText(this).apply { hint = "Example: Hello World"; minLines = 3; gravity = Gravity.TOP }
        val box = column().apply { setPadding(dp(20), dp(8), dp(20), 0) }
        box.addView(label("Note: this works well only with Latin script.", 14f, c("#B3261E", "#F2B8B5")))
        box.addView(input)
        AlertDialog.Builder(this).setTitle("Spell words").setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Done") { _, _ ->
                val result = spell(input.text.toString())
                if (result.isNotEmpty()) {
                    val old = text.text.toString()
                    val gap = if (old.isEmpty() || old.last().isWhitespace()) "" else " "
                    text.setText(old + gap + result)
                    text.setSelection(text.length())
                }
            }.show()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = column()
        val top = row().apply { setPadding(dp(20), dp(8), dp(12), dp(4)) }
        top.addView(label("Repeat Reader", 22f), LinearLayout.LayoutParams(0, -2, 1f))
        val themes = listOf("Auto", "Light", "Dark")
        val theme = prefs.getInt("theme", 0)
        top.addView(button("◐ ${themes[theme]}") {
            prefs.edit().putInt("theme", (theme + 1) % 3).apply()
            recreate()
        }, -2, dp(44))
        top.addView(button("ⓘ") { startActivity(Intent(this, AboutActivity::class.java)) },
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { leftMargin = dp(8) })
        root.addView(top)

        val tabs = row().apply { setPadding(dp(12), dp(4), dp(12), dp(4)) }
        root.addView(tabs)
        val pages = List(3) { column().apply { setPadding(dp(16), dp(8), dp(16), dp(8)) } }
        val holder = column()
        pages.forEach { holder.addView(it) }
        root.addView(ScrollView(this).apply { addView(holder) }, LinearLayout.LayoutParams(-1, 0, 1f))
        val tabViews = mutableListOf<TextView>()
        fun select(n: Int) {
            currentFocus?.clearFocus()
            prefs.edit().putInt("tab", n).apply()
            pages.forEachIndexed { i, v -> v.visibility = if (i == n) View.VISIBLE else View.GONE }
            tabViews.forEachIndexed { i, v ->
                v.background = shape(if (i == n) surface else Color.TRANSPARENT, 28)
                v.setTextColor(if (i == n) teal else ink)
            }
        }
        listOf("Text", "Playback", "Voice").forEachIndexed { i, name ->
            val v = label(name).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10)); setOnClickListener { select(i) } }
            tabViews.add(v)
            tabs.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
        }
        select(prefs.getInt("tab", 0))

        text = EditText(this).apply { minLines = 9; gravity = Gravity.TOP; hint = "Type or paste your text" }
        text.setText(prefs.getString("text", ""))
        val textCard = card(pages[0], "Text")
        textCard.addView(text)
        textCard.addView(button("Add spelled words") { spellDialog() }, -1, dp(48))

        count = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; textSize = 22f }
        count.setText(prefs.getString("count", "20"))
        card(pages[1], "Loop count (0 = infinite)").addView(count)
        gap = param(pages[1], "Interval (seconds)", 0.0, 60.0, 0.1, prefs.getFloat("gapS", 2f).toDouble())

        val engineBox = Spinner(this)
        card(pages[2], "TTS engine").addView(engineBox)
        voiceBox = Spinner(this)
        card(pages[2], "Voice").addView(voiceBox)
        speed = param(pages[2], "Voice speed", 0.25, 3.0, 0.05, prefs.getFloat("speed", 1f).toDouble())
        pitch = param(pages[2], "Pitch", 0.5, 2.0, 0.05, prefs.getFloat("pitch", 1f).toDouble())
        pages[2].addView(button("Reset speed and pitch") { speed.set(1.0); pitch.set(1.0) }, -1, dp(48))
        clear = button("") {
            send("stop")
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            showCache()
        }
        pages[2].addView(clear, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(8) })

        val bottom = column().apply { setPadding(dp(16), dp(6), dp(16), dp(10)) }
        val status = label(PlayerService.status, 17f)
        bottom.addView(status)

        PlayerService.rate = prefs.getFloat("rate", 1f)
        val rateRow = row()
        val rateText = label("")
        fun setRate(v: Float) {
            PlayerService.rate = (Math.round(v * 20) / 20f).coerceIn(0.5f, 2f)
            rateText.text = String.format(Locale.US, "Playback speed %.2f×", PlayerService.rate)
            PlayerService.applyRate?.invoke()
        }
        setRate(PlayerService.rate)
        rateRow.addView(rateText, LinearLayout.LayoutParams(0, -2, 1f))
        rateRow.addView(button("−") { setRate(PlayerService.rate - 0.05f) }, dp(48), dp(40))
        rateRow.addView(button("+") { setRate(PlayerService.rate + 0.05f) },
            LinearLayout.LayoutParams(dp(48), dp(40)).apply { leftMargin = dp(6); rightMargin = dp(6) })
        rateRow.addView(button("Reset") { setRate(1f) }, -2, dp(40))
        bottom.addView(rateRow)

        val controls = row().apply { setPadding(0, dp(8), 0, 0) }
        lateinit var pause: Button
        fun pauseLabel() { pause.text = if (PlayerService.status == "Paused") "Resume" else "Pause" }
        pause = button("") { send(if (PlayerService.status == "Paused") "resume" else "pause") }
        pauseLabel()
        listOf(button("Play") { play() }, pause, button("Stop") { send("stop") }).forEach {
            controls.addView(it, LinearLayout.LayoutParams(0, dp(56), 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        bottom.addView(controls)
        root.addView(bottom)
        show(root)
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
                if (result != TextToSpeech.SUCCESS) toast("The TTS engine failed to start")
                val found = runCatching { tts?.voices?.map { it.name to it.locale.toLanguageTag() } }
                    .getOrNull().orEmpty().sortedBy { it.second }
                voices = listOf("") + found.map { it.first }
                val names = listOf("Engine default") +
                    found.map { "${it.second} · ${it.first}" }
                fill(voiceBox, names, voices.indexOf(voice)) { voice = voices[it] }
            }
        }, wanted)
    }

    private fun play() {
        val s = text.text.toString().trim()
        if (s.isEmpty()) return toast("Please enter some text")
        if (s.length > TextToSpeech.getMaxSpeechInputLength()) return toast("The text is too long. Please shorten it")
        if (engine.isEmpty()) return toast("No TTS engine was found")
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
        .putFloat("speed", speed.value.toFloat()).putFloat("pitch", pitch.value.toFloat()).putFloat("rate", PlayerService.rate).apply()

    override fun onResume() { super.onResume(); showCache() }
    override fun onPause() { save(); super.onPause() }
    override fun onDestroy() {
        PlayerService.listener = null
        tts?.shutdown()
        super.onDestroy()
    }
}
