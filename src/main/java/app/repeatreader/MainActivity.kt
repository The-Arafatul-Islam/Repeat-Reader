package app.repeatreader

import android.app.Activity
import android.content.Intent
import android.os.Bundle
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
    private lateinit var gap: SeekBar
    private lateinit var voiceBox: Spinner
    private lateinit var clear: Button
    private val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 30, 40, 40) }
        fun <T : View> add(v: T): T { box.addView(v); return v }
        fun label(s: String) = add(TextView(this).apply { this.text = s; textSize = 16f; setPadding(0, 24, 0, 8) })
        fun button(s: String, run: () -> Unit) = add(Button(this).apply { this.text = s; setOnClickListener { run() } })

        label("Text (বাংলা / English)")
        text = add(EditText(this).apply { minLines = 4; maxLines = 10; gravity = Gravity.TOP })
        text.setText(prefs.getString("text", ""))
        label("TTS engine")
        val engineBox = add(Spinner(this))
        label("Language / Voice")
        voiceBox = add(Spinner(this))
        label("Loop count (0 = infinite)")
        count = add(EditText(this).apply { inputType = android.text.InputType.TYPE_CLASS_NUMBER })
        count.setText(prefs.getString("count", "20"))
        val gapLabel = label("")
        gap = add(SeekBar(this).apply { max = 120 })
        gap.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { gapLabel.text = "Interval: ${p / 2.0} s" }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        gapLabel.text = "Interval: 0.0 s"
        gap.progress = prefs.getInt("gap", 4)
        val status = label(PlayerService.status).apply { textSize = 22f }
        button("▶ Play") { play() }
        button("⏸ Pause") { send("pause") }
        button("⏯ Resume") { send("resume") }
        button("⏹ Stop") { send("stop") }
        clear = button("") {
            send("stop")
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            showCache()
        }
        val scroll = ScrollView(this).apply { addView(box) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(scroll)
        PlayerService.listener = { status.text = PlayerService.status; showCache() }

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
            .putExtra("gap", gap.progress * 500L))
    }

    private fun send(a: String) { startService(Intent(this, PlayerService::class.java).setAction(a)) }
    private fun toast(s: String) { Toast.makeText(this, s, Toast.LENGTH_LONG).show() }
    private fun showCache() {
        val bytes = cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        clear.text = "Clear cache (${bytes / 1024} KB)"
    }
    private fun save() = prefs.edit().putString("text", text.text.toString()).putString("engine", engine)
        .putString("voice", voice).putString("count", count.text.toString()).putInt("gap", gap.progress).apply()

    override fun onResume() { super.onResume(); showCache() }
    override fun onPause() { save(); super.onPause() }
    override fun onDestroy() {
        PlayerService.listener = null
        tts?.shutdown()
        super.onDestroy()
    }
}
