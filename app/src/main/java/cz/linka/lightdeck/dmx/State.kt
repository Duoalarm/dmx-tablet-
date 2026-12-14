package cz.linka.lightdeck.dmx

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

enum class ColorFx(val label: String) {
    STATIC("Barvy"),
    JUMP("Skoky"),
    RAINBOW("Duha"),
    CHASE("Běžící"),
    PULSE("Pulz"),
    ALTERNATE("Střídání"),
    RANDOM("Náhodně"),
    FLASH("Záblesky"),
}

enum class MoveFx(val label: String) {
    NONE("Stop"),
    CIRCLE("Kruh"),
    EIGHT("Osmička"),
    PAN_WAVE("Vlna ↔"),
    TILT_WAVE("Vlna ↕"),
    DIAMOND("Kosočtverec"),
    BALLYHOO("Ballyhoo"),
    RANDOM("Náhodně"),
}

enum class SyncMode(val label: String) {
    TIME("Čas"),
    BPM("BPM"),
    PULSE("Hudba"),
}

/** A palette colour: red, green, blue and white component, 0..255. */
data class Rgbw(val r: Int, val g: Int, val b: Int, val w: Int = 0) {
    /** Opaque ARGB colour for drawing on screen. */
    fun display(): Long {
        val rr = (r + w).coerceAtMost(255)
        val gg = (g + w).coerceAtMost(255)
        val bb = (b + w).coerceAtMost(255)
        return (0xFF000000L) or (rr.toLong() shl 16) or (gg.toLong() shl 8) or bb.toLong()
    }

    fun toJson(): JSONArray = JSONArray().put(r).put(g).put(b).put(w)

    companion object {
        fun fromJson(a: JSONArray): Rgbw = Rgbw(a.optInt(0), a.optInt(1), a.optInt(2), a.optInt(3))
    }
}

const val PALETTE_SIZE = 20
const val MAX_FX_COLORS = 6

val DEFAULT_PALETTE = listOf(
    Rgbw(0, 0, 0, 255), // 0 bílá
    Rgbw(255, 140, 40, 120), // 1 teplá bílá
    Rgbw(255, 0, 0), // 2 červená
    Rgbw(255, 70, 0), // 3 oranžová
    Rgbw(255, 140, 0), // 4 jantarová
    Rgbw(255, 210, 0), // 5 žlutá
    Rgbw(140, 255, 0), // 6 limetková
    Rgbw(0, 255, 0), // 7 zelená
    Rgbw(0, 255, 110), // 8 mátová
    Rgbw(0, 255, 255), // 9 tyrkysová
    Rgbw(0, 140, 255), // 10 nebeská
    Rgbw(0, 0, 255), // 11 modrá
    Rgbw(50, 0, 255), // 12 tmavě modrá
    Rgbw(130, 0, 255), // 13 fialová
    Rgbw(255, 0, 255), // 14 purpurová
    Rgbw(255, 0, 110), // 15 růžová
    Rgbw(255, 50, 70), // 16 korálová
    Rgbw(170, 110, 255), // 17 levandulová
    Rgbw(120, 200, 255, 60), // 18 ledová
    Rgbw(80, 0, 190), // 19 UV
)

/** Default guess which palette colour sits on Thunder wheel slots 1..7 (slot 0 is white). */
val DEFAULT_WHEEL_MAP = listOf(2, 3, 5, 7, 9, 11, 14)

val STATIC_GOBO_NAMES = listOf("Bez gobo", "1", "2", "3", "4", "5", "6", "7", "8")
val ROT_GOBO_NAMES = listOf("Bez gobo", "1", "2", "3", "4", "5", "6")

/** Everything one light fixture is doing (stored in presets). */
data class FxState(
    val on: Boolean = true,
    val dimmer: Float = 1f,
    val colors: List<Int> = listOf(0),
    val colorFx: ColorFx = ColorFx.STATIC,
    val cSpeed: Float = 0.4f,
    val cPhase: Float = 0.5f,
    val cSize: Float = 0.5f,
    val cFade: Float = 0.3f,
    val moveFx: MoveFx = MoveFx.NONE,
    val mSpeed: Float = 0.3f,
    val mPhase: Float = 0.25f,
    val mSize: Float = 0.5f,
    val fanOn: Boolean = false,
    val fan: Float = 0f,
    val pan: Float = 0.5f,
    val tilt: Float = 0.5f,
    val strobe: Float = 0f,
    val gobo: Int = 0,
    val rotGobo: Int = 0,
    val goboRot: Float = 0f,
    val prism: Boolean = false,
    val frost: Float = 0f,
    val focus: Float = 0.5f,
    val zoom: Float = 1f,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("on", on)
        put("dimmer", dimmer.toDouble())
        put("colors", JSONArray().also { a -> colors.forEach { a.put(it) } })
        put("colorFx", colorFx.name)
        put("cSpeed", cSpeed.toDouble())
        put("cPhase", cPhase.toDouble())
        put("cSize", cSize.toDouble())
        put("cFade", cFade.toDouble())
        put("moveFx", moveFx.name)
        put("mSpeed", mSpeed.toDouble())
        put("mPhase", mPhase.toDouble())
        put("mSize", mSize.toDouble())
        put("fanOn", fanOn)
        put("fan", fan.toDouble())
        put("pan", pan.toDouble())
        put("tilt", tilt.toDouble())
        put("strobe", strobe.toDouble())
        put("gobo", gobo)
        put("rotGobo", rotGobo)
        put("goboRot", goboRot.toDouble())
        put("prism", prism)
        put("frost", frost.toDouble())
        put("focus", focus.toDouble())
        put("zoom", zoom.toDouble())
    }

    companion object {
        private fun JSONObject.f(key: String, def: Float): Float = optDouble(key, def.toDouble()).toFloat()

        fun fromJson(o: JSONObject): FxState {
            val d = FxState()
            val arr = o.optJSONArray("colors")
            val cols = if (arr == null) d.colors else (0 until arr.length()).map { arr.optInt(it).coerceIn(0, PALETTE_SIZE - 1) }
            return FxState(
                on = o.optBoolean("on", d.on),
                dimmer = o.f("dimmer", d.dimmer),
                colors = cols.ifEmpty { d.colors }.take(MAX_FX_COLORS),
                colorFx = runCatching { ColorFx.valueOf(o.optString("colorFx")) }.getOrDefault(d.colorFx),
                cSpeed = o.f("cSpeed", d.cSpeed),
                cPhase = o.f("cPhase", d.cPhase),
                cSize = o.f("cSize", d.cSize),
                cFade = o.f("cFade", d.cFade),
                moveFx = runCatching { MoveFx.valueOf(o.optString("moveFx")) }.getOrDefault(d.moveFx),
                mSpeed = o.f("mSpeed", d.mSpeed),
                mPhase = o.f("mPhase", d.mPhase),
                mSize = o.f("mSize", d.mSize),
                fanOn = o.optBoolean("fanOn", d.fanOn),
                fan = o.f("fan", d.fan),
                pan = o.f("pan", d.pan),
                tilt = o.f("tilt", d.tilt),
                strobe = o.f("strobe", d.strobe),
                gobo = o.optInt("gobo", d.gobo).coerceIn(0, STATIC_GOBO_NAMES.size - 1),
                rotGobo = o.optInt("rotGobo", d.rotGobo).coerceIn(0, ROT_GOBO_NAMES.size - 1),
                goboRot = o.f("goboRot", d.goboRot),
                prism = o.optBoolean("prism", d.prism),
                frost = o.f("frost", d.frost),
                focus = o.f("focus", d.focus),
                zoom = o.f("zoom", d.zoom),
            )
        }
    }
}

/** Global app state, persistence and the DMX output loop. */
object Controller {
    const val BANKS = 6
    const val SLOTS_PER_BANK = 10
    const val PRESET_COUNT = BANKS * SLOTS_PER_BANK
    const val DEFAULT_IP = "255.255.255.255"
    const val AUTO_SECONDS = 60

    // ---- Per-fixture state and selection
    private val fxStates: List<MutableState<FxState>> = RIG.map { mutableStateOf(FxState()) }

    fun fx(index: Int): FxState = fxStates[index].value

    fun setFx(index: Int, s: FxState) {
        fxStates[index].value = s
    }

    /** Selected RIG indices (light fixtures only). */
    val selected = mutableStateListOf<Int>().apply { addAll(GROUP_MEMBERS.getValue(Group.SPOT)) }

    /** State shown in the UI: the first selected fixture. */
    fun shown(): FxState = selected.firstOrNull()?.let { fx(it) } ?: FxState()

    /** Applies a change to all selected fixtures. */
    fun edit(f: (FxState) -> FxState) {
        selected.forEach { setFx(it, f(fx(it))) }
        modified = true
    }

    fun toggleSelect(index: Int) {
        if (index in selected) selected.remove(index) else selected.add(index)
        sortSelection()
    }

    fun selectGroup(g: Group, add: Boolean = false) {
        val members = GROUP_MEMBERS.getValue(g)
        if (!add) selected.clear()
        members.forEach { if (it !in selected) selected.add(it) }
        sortSelection()
    }

    private fun sortSelection() {
        val sorted = selected.sorted()
        selected.clear()
        selected.addAll(sorted)
    }

    fun selectAll() {
        selected.clear()
        selected.addAll(LIGHT_INDICES)
    }

    // ---- Palette
    val palette = mutableStateListOf<Rgbw>().apply { addAll(DEFAULT_PALETTE) }
    val wheelMap = mutableStateListOf<Int>().apply { addAll(DEFAULT_WHEEL_MAP) }

    // ---- Master, sub dimmers, flash FX
    var master by mutableFloatStateOf(1f)
    var blackout by mutableStateOf(false)
    val subDim = mutableStateListOf(1f, 1f, 1f)
    val subFlash = mutableStateListOf(false, false, false)
    val solo = mutableStateListOf(false, false, false)

    var blinderHeld by mutableStateOf(false)
    var blinderLatched by mutableStateOf(false)
    var wowHeld by mutableStateOf(false)
    var wowLatched by mutableStateOf(false)
    var freezeHeld by mutableStateOf(false)
    var freezeLatched by mutableStateOf(false)
    var smokeHeld by mutableStateOf(false)
    var smokeLatched by mutableStateOf(false)
    var strobeHeld by mutableStateOf(false)
    var strobeLatched by mutableStateOf(false)
    var strobeSpeed by mutableFloatStateOf(0.6f)

    /** Fixture lit full white for identification (Settings), or -1. */
    var identify by mutableIntStateOf(-1)

    // ---- Tempo and music
    var syncMode by mutableStateOf(SyncMode.TIME)
    var bpm by mutableFloatStateOf(120f)
    var audioLevel by mutableFloatStateOf(0f)

    @Volatile
    var pulseCount: Int = 0
    private val taps = ArrayList<Long>()

    fun tap() {
        val now = System.currentTimeMillis()
        if (taps.isNotEmpty() && now - taps.last() > 2000) taps.clear()
        taps.add(now)
        while (taps.size > 5) taps.removeAt(0)
        if (taps.size >= 2) {
            val avg = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
            if (avg > 0) bpm = (60000.0 / avg).toFloat().coerceIn(40f, 240f)
        }
        if (syncMode == SyncMode.TIME) syncMode = SyncMode.BPM
    }

    // ---- Specials (never stored in presets)
    var fogLevel by mutableFloatStateOf(0.7f)
    var fogHeld by mutableStateOf(false)
    var fogLatched by mutableStateOf(false)
    var fireArmed by mutableStateOf(false)
    val fireHeld = mutableStateListOf(false, false)
    var fireDuration by mutableFloatStateOf(0f)
    val relays = mutableStateListOf(false, false, false, false, false, false, false, false)

    // ---- Network
    var nodeIp by mutableStateOf(DEFAULT_IP)
    var universe by mutableIntStateOf(0)
    var outputEnabled by mutableStateOf(true)
    var lastSendOk by mutableStateOf(false)

    // ---- Presets: 6 banks x 10 slots
    val presets = mutableStateListOf<String?>().apply { repeat(PRESET_COUNT) { add(null) } }
    val presetNames = mutableStateListOf<String?>().apply { repeat(PRESET_COUNT) { add(null) } }
    val bankNames = mutableStateListOf("A", "B", "C", "D", "E", "F")
    var bank by mutableIntStateOf(0)
    var lastPreset by mutableIntStateOf(-1)
    var modified by mutableStateOf(false)
    var autoPresets by mutableStateOf(false)
    private var lastAutoMillis = 0L

    private var prefs: SharedPreferences? = null

    // ------------------------------------------------------------ persistence

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences("lightdeck", Context.MODE_PRIVATE)
        prefs = p
        nodeIp = p.getString("nodeIp", DEFAULT_IP) ?: DEFAULT_IP
        universe = p.getInt("universe", 0)
        fireDuration = p.getFloat("fireDuration", 0f)
        fogLevel = p.getFloat("fogLevel", 0.7f)
        bpm = p.getFloat("bpm", 120f)
        strobeSpeed = p.getFloat("strobeSpeed", 0.6f)
        RIG.forEach { f ->
            f.address = p.getInt("addr_${f.id}", f.defaultAddress)
            f.panMin = p.getFloat("panMin_${f.id}", 0f)
            f.panMax = p.getFloat("panMax_${f.id}", 1f)
            f.tiltMin = p.getFloat("tiltMin_${f.id}", 0f)
            f.tiltMax = p.getFloat("tiltMax_${f.id}", 1f)
            f.invertPan = p.getBoolean("invPan_${f.id}", false)
            f.invertTilt = p.getBoolean("invTilt_${f.id}", false)
        }
        p.getString("palette", null)?.let { json ->
            runCatching {
                val a = JSONArray(json)
                for (i in 0 until minOf(a.length(), PALETTE_SIZE)) palette[i] = Rgbw.fromJson(a.getJSONArray(i))
            }
        }
        p.getString("wheelMap", null)?.let { json ->
            runCatching {
                val a = JSONArray(json)
                for (i in 0 until minOf(a.length(), wheelMap.size)) wheelMap[i] = a.getInt(i).coerceIn(0, PALETTE_SIZE - 1)
            }
        }
        for (i in 0 until BANKS) p.getString("bankName_$i", null)?.let { bankNames[i] = it }
        for (i in 0 until PRESET_COUNT) {
            presets[i] = p.getString("p2_$i", null)
            presetNames[i] = p.getString("p2name_$i", null)
        }
        if (!p.getBoolean("factory_v2", false)) {
            val e = p.edit()
            FactoryPresets.list.forEachIndexed { i, (name, scene) ->
                if (i < PRESET_COUNT && presets[i] == null) {
                    val json = sceneJson(scene)
                    presets[i] = json
                    presetNames[i] = name
                    e.putString("p2_$i", json).putString("p2name_$i", name)
                }
            }
            e.putBoolean("factory_v2", true).apply()
        }
        p.getString("live2", null)?.let { json -> runCatching { applySnapshot(JSONObject(json), withDimmers = true) } }
        modified = false
    }

    fun saveSettings() {
        prefs?.edit()?.apply {
            putString("nodeIp", nodeIp)
            putInt("universe", universe)
            putFloat("fireDuration", fireDuration)
            putFloat("fogLevel", fogLevel)
            putFloat("bpm", bpm)
            putFloat("strobeSpeed", strobeSpeed)
            RIG.forEach { f ->
                putInt("addr_${f.id}", f.address)
                putFloat("panMin_${f.id}", f.panMin)
                putFloat("panMax_${f.id}", f.panMax)
                putFloat("tiltMin_${f.id}", f.tiltMin)
                putFloat("tiltMax_${f.id}", f.tiltMax)
                putBoolean("invPan_${f.id}", f.invertPan)
                putBoolean("invTilt_${f.id}", f.invertTilt)
            }
            putString("palette", JSONArray().also { a -> palette.forEach { a.put(it.toJson()) } }.toString())
            putString("wheelMap", JSONArray().also { a -> wheelMap.forEach { a.put(it) } }.toString())
            for (i in 0 until BANKS) putString("bankName_$i", bankNames[i])
            apply()
        }
    }

    fun saveLiveState() {
        prefs?.edit()?.putString("live2", snapshot(withDimmers = true).toString())?.apply()
        saveSettings()
    }

    fun resetAddresses() {
        RIG.forEach { it.address = it.defaultAddress }
        saveSettings()
    }

    private fun sceneJson(scene: Map<Group, FxState>): String {
        val o = JSONObject()
        val fx = JSONArray()
        RIG.forEach { f -> fx.put(f.group?.let { scene[it] }?.toJson() ?: JSONObject.NULL) }
        o.put("fx", fx)
        return o.toString()
    }

    /** Current look as JSON (per-fixture FX, manual overrides, tempo, optionally dimmers). */
    fun snapshot(withDimmers: Boolean): JSONObject {
        val o = JSONObject()
        val fx = JSONArray()
        val ovr = JSONArray()
        RIG.forEachIndexed { i, f ->
            fx.put(if (f.group != null) fx(i).toJson() else JSONObject.NULL)
            ovr.put(JSONArray().also { a -> f.overrides.forEach { a.put(it) } })
        }
        o.put("fx", fx)
        o.put("ovr", ovr)
        o.put("sync", syncMode.name)
        o.put("bpm", bpm.toDouble())
        if (withDimmers) {
            o.put("master", master.toDouble())
            o.put("subDim", JSONArray().also { a -> subDim.forEach { a.put(it.toDouble()) } })
        }
        return o
    }

    fun applySnapshot(o: JSONObject, withDimmers: Boolean) {
        o.optJSONArray("fx")?.let { fx ->
            for (i in 0 until minOf(fx.length(), RIG.size)) {
                fx.optJSONObject(i)?.let { setFx(i, FxState.fromJson(it)) }
            }
        }
        val ovr = o.optJSONArray("ovr")
        RIG.forEachIndexed { i, f ->
            val a = ovr?.optJSONArray(i)
            for (c in f.overrides.indices) f.overrides[c] = a?.optInt(c, -1) ?: -1
        }
        o.optString("sync").takeIf { it.isNotEmpty() }?.let { s ->
            runCatching { syncMode = SyncMode.valueOf(s) }
        }
        if (o.has("bpm")) bpm = o.optDouble("bpm", bpm.toDouble()).toFloat()
        if (withDimmers) {
            if (o.has("master")) master = o.optDouble("master", 1.0).toFloat()
            o.optJSONArray("subDim")?.let { a -> for (i in 0 until minOf(a.length(), subDim.size)) subDim[i] = a.optDouble(i, 1.0).toFloat() }
        }
    }

    // ------------------------------------------------------------ presets

    fun storePreset(index: Int, name: String, withDimmers: Boolean) {
        val json = snapshot(withDimmers).toString()
        presets[index] = json
        presetNames[index] = name.ifBlank { "Preset ${index % SLOTS_PER_BANK + 1}" }
        lastPreset = index
        modified = false
        prefs?.edit()?.putString("p2_$index", json)?.putString("p2name_$index", presetNames[index])?.apply()
    }

    fun recallPreset(index: Int) {
        val json = presets[index] ?: return
        runCatching {
            val o = JSONObject(json)
            applySnapshot(o, withDimmers = o.has("master"))
            lastPreset = index
            modified = false
            blackout = false
        }
    }

    fun renamePreset(index: Int, name: String) {
        presetNames[index] = name
        prefs?.edit()?.putString("p2name_$index", name)?.apply()
    }

    fun deletePreset(index: Int) {
        presets[index] = null
        presetNames[index] = null
        if (lastPreset == index) lastPreset = -1
        prefs?.edit()?.remove("p2_$index")?.remove("p2name_$index")?.apply()
    }

    fun renameBank(b: Int, name: String) {
        bankNames[b] = name
        saveSettings()
    }

    private fun autoStep() {
        if (!autoPresets) {
            lastAutoMillis = 0L
            return
        }
        val now = System.currentTimeMillis()
        if (lastAutoMillis == 0L) {
            lastAutoMillis = now
            return
        }
        if (now - lastAutoMillis < AUTO_SECONDS * 1000L) return
        lastAutoMillis = now
        val start = bank * SLOTS_PER_BANK
        val cur = if (lastPreset in start until start + SLOTS_PER_BANK) lastPreset - start else -1
        for (step in 1..SLOTS_PER_BANK) {
            val slot = start + (cur + step).mod(SLOTS_PER_BANK)
            if (presets[slot] != null) {
                recallPreset(slot)
                return
            }
        }
    }

    // ------------------------------------------------------------ output

    /** Runs until cancelled: renders and sends a DMX frame every 25 ms (40 Hz). */
    suspend fun runOutput() {
        val sender = ArtNetSender()
        val frame = ByteArray(512)
        var tick = 0
        try {
            while (coroutineContext.isActive) {
                Engine.render(frame)
                val ok = if (outputEnabled) sender.send(nodeIp, universe, frame) else false
                if (ok != lastSendOk) lastSendOk = ok
                if (++tick % 40 == 0) autoStep()
                delay(25)
            }
        } finally {
            sender.close()
        }
    }
}
