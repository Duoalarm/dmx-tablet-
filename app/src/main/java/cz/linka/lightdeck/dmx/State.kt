package cz.linka.lightdeck.dmx

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONObject
import kotlin.coroutines.coroutineContext

enum class ColorFx(val label: String) {
    STATIC("Barva"),
    RAINBOW("Duha"),
    JUMP("Skoky"),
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

data class PaletteColor(val name: String, val r: Int, val g: Int, val b: Int, val w: Int, val display: Long)

/** Index i also selects slot i on the Thunder colour wheel (0 = white, 1..7 = colours 1..7). */
val PALETTE = listOf(
    PaletteColor("Bílá", 0, 0, 0, 255, 0xFFFFFFFF),
    PaletteColor("Červená", 255, 0, 0, 0, 0xFFFF2020),
    PaletteColor("Oranžová", 255, 80, 0, 0, 0xFFFF7A00),
    PaletteColor("Žlutá", 255, 190, 0, 0, 0xFFFFD000),
    PaletteColor("Zelená", 0, 255, 0, 0, 0xFF20E020),
    PaletteColor("Tyrkys", 0, 255, 180, 0, 0xFF00E0C0),
    PaletteColor("Modrá", 0, 0, 255, 0, 0xFF2050FF),
    PaletteColor("Fialová", 170, 0, 255, 0, 0xFFB020FF),
)

val GOBO_NAMES = listOf("Bez gobo", "Gobo 1", "Gobo 2", "Gobo 3", "Gobo 4", "Gobo 5", "Gobo 6", "Gobo 7", "Gobo 8")

data class GroupState(
    val on: Boolean = true,
    val dimmer: Float = 1f,
    val color: Int = 0,
    val color2: Int = 6,
    val colorFx: ColorFx = ColorFx.STATIC,
    val colorSpeed: Float = 0.4f,
    val colorFan: Float = 0.5f,
    val moveFx: MoveFx = MoveFx.NONE,
    val moveSpeed: Float = 0.3f,
    val moveSize: Float = 0.5f,
    val moveFan: Float = 0.25f,
    val pan: Float = 0.5f,
    val tilt: Float = 0.5f,
    val strobe: Float = 0f,
    val gobo: Int = 0,
    val prism: Boolean = false,
    val frost: Float = 0f,
    val focus: Float = 0.5f,
    val zoom: Float = 1f,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("on", on)
        put("dimmer", dimmer.toDouble())
        put("color", color)
        put("color2", color2)
        put("colorFx", colorFx.name)
        put("colorSpeed", colorSpeed.toDouble())
        put("colorFan", colorFan.toDouble())
        put("moveFx", moveFx.name)
        put("moveSpeed", moveSpeed.toDouble())
        put("moveSize", moveSize.toDouble())
        put("moveFan", moveFan.toDouble())
        put("pan", pan.toDouble())
        put("tilt", tilt.toDouble())
        put("strobe", strobe.toDouble())
        put("gobo", gobo)
        put("prism", prism)
        put("frost", frost.toDouble())
        put("focus", focus.toDouble())
        put("zoom", zoom.toDouble())
    }

    companion object {
        private fun JSONObject.f(key: String, def: Float): Float = optDouble(key, def.toDouble()).toFloat()

        fun fromJson(o: JSONObject): GroupState {
            val d = GroupState()
            return GroupState(
                on = o.optBoolean("on", d.on),
                dimmer = o.f("dimmer", d.dimmer),
                color = o.optInt("color", d.color).coerceIn(0, PALETTE.size - 1),
                color2 = o.optInt("color2", d.color2).coerceIn(0, PALETTE.size - 1),
                colorFx = runCatching { ColorFx.valueOf(o.optString("colorFx")) }.getOrDefault(d.colorFx),
                colorSpeed = o.f("colorSpeed", d.colorSpeed),
                colorFan = o.f("colorFan", d.colorFan),
                moveFx = runCatching { MoveFx.valueOf(o.optString("moveFx")) }.getOrDefault(d.moveFx),
                moveSpeed = o.f("moveSpeed", d.moveSpeed),
                moveSize = o.f("moveSize", d.moveSize),
                moveFan = o.f("moveFan", d.moveFan),
                pan = o.f("pan", d.pan),
                tilt = o.f("tilt", d.tilt),
                strobe = o.f("strobe", d.strobe),
                gobo = o.optInt("gobo", d.gobo).coerceIn(0, GOBO_NAMES.size - 1),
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
    const val PRESET_COUNT = 50
    const val DEFAULT_IP = "255.255.255.255"

    private val groupStates = Group.entries.associateWith { mutableStateOf(GroupState()) }

    fun state(g: Group): GroupState = groupStates.getValue(g).value

    fun update(g: Group, f: (GroupState) -> GroupState) {
        val s = groupStates.getValue(g)
        s.value = f(s.value)
    }

    // Live
    var master by mutableFloatStateOf(1f)
    var blackout by mutableStateOf(false)

    // Specials (never stored in presets)
    var fogLevel by mutableFloatStateOf(0.7f)
    var fogHeld by mutableStateOf(false)
    var fogLatched by mutableStateOf(false)
    var fireArmed by mutableStateOf(false)
    val fireHeld = mutableStateListOf(false, false)
    var fireDuration by mutableFloatStateOf(0f)
    val relays = mutableStateListOf(false, false, false, false, false, false, false, false)

    // Settings
    var nodeIp by mutableStateOf(DEFAULT_IP)
    var universe by mutableIntStateOf(0)
    var outputEnabled by mutableStateOf(true)
    var lastSendOk by mutableStateOf(false)

    // Presets
    val presets = mutableStateListOf<String?>().apply { repeat(PRESET_COUNT) { add(null) } }
    val presetNames = mutableStateListOf<String?>().apply { repeat(PRESET_COUNT) { add(null) } }
    var lastPreset by mutableIntStateOf(-1)

    // Channel test (raw override of one fixture)
    var testFixture by mutableStateOf<Int?>(null)
    val testValues = mutableStateListOf<Int>().apply { repeat(16) { add(0) } }

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.getSharedPreferences("lightdeck", Context.MODE_PRIVATE)
        prefs = p
        nodeIp = p.getString("nodeIp", DEFAULT_IP) ?: DEFAULT_IP
        universe = p.getInt("universe", 0)
        fireDuration = p.getFloat("fireDuration", 0f)
        fogLevel = p.getFloat("fogLevel", 0.7f)
        RIG.forEach { it.address = p.getInt("addr_${it.id}", it.defaultAddress) }
        for (i in 0 until PRESET_COUNT) {
            presets[i] = p.getString("preset_$i", null)
            presetNames[i] = p.getString("presetName_$i", null)
        }
        if (!p.getBoolean("factory_v1", false)) {
            val e = p.edit()
            FactoryPresets.list.forEachIndexed { i, (name, scene) ->
                if (i < PRESET_COUNT && presets[i] == null) {
                    val o = JSONObject()
                    scene.forEach { (g, s) -> o.put(g.name, s.toJson()) }
                    presets[i] = o.toString()
                    presetNames[i] = name
                    e.putString("preset_$i", presets[i]).putString("presetName_$i", name)
                }
            }
            e.putBoolean("factory_v1", true).apply()
        }
        Group.entries.forEach { g ->
            p.getString("live_${g.name}", null)?.let { json ->
                runCatching { groupStates.getValue(g).value = GroupState.fromJson(JSONObject(json)) }
            }
        }
    }

    fun saveSettings() {
        prefs?.edit()?.apply {
            putString("nodeIp", nodeIp)
            putInt("universe", universe)
            putFloat("fireDuration", fireDuration)
            putFloat("fogLevel", fogLevel)
            RIG.forEach { putInt("addr_${it.id}", it.address) }
            apply()
        }
    }

    fun saveLiveState() {
        prefs?.edit()?.apply {
            Group.entries.forEach { putString("live_${it.name}", state(it).toJson().toString()) }
            apply()
        }
    }

    fun resetAddresses() {
        RIG.forEach { it.address = it.defaultAddress }
        saveSettings()
    }

    fun storePreset(index: Int) {
        val o = JSONObject()
        Group.entries.forEach { o.put(it.name, state(it).toJson()) }
        val json = o.toString()
        val name = "Vlastní ${index + 1}"
        presets[index] = json
        presetNames[index] = name
        lastPreset = index
        prefs?.edit()?.putString("preset_$index", json)?.putString("presetName_$index", name)?.apply()
    }

    fun recallPreset(index: Int) {
        val json = presets[index] ?: return
        runCatching {
            val o = JSONObject(json)
            Group.entries.forEach { g ->
                o.optJSONObject(g.name)?.let { groupStates.getValue(g).value = GroupState.fromJson(it) }
            }
            lastPreset = index
            blackout = false
        }
    }

    fun deletePreset(index: Int) {
        presets[index] = null
        presetNames[index] = null
        if (lastPreset == index) lastPreset = -1
        prefs?.edit()?.remove("preset_$index")?.remove("presetName_$index")?.apply()
    }

    fun startTest(index: Int) {
        val f = RIG[index]
        for (i in testValues.indices) testValues[i] = 0
        when (f.kind) {
            FixtureKind.THUNDER -> {
                testValues[1] = 255 // shutter open
                testValues[2] = 127
                testValues[3] = 127
                testValues[11] = 127
                testValues[12] = 255
            }
            FixtureKind.WASH -> {
                testValues[6] = 127
                testValues[7] = 127
            }
            else -> Unit
        }
        testFixture = index
    }

    fun stopTest() {
        testFixture = null
    }

    /** Runs until cancelled: renders and sends a DMX frame every 25 ms (40 Hz). */
    suspend fun runOutput() {
        val sender = ArtNetSender()
        val frame = ByteArray(512)
        try {
            while (coroutineContext.isActive) {
                Engine.render(frame)
                val ok = if (outputEnabled) sender.send(nodeIp, universe, frame) else false
                if (ok != lastSendOk) lastSendOk = ok
                delay(25)
            }
        } finally {
            sender.close()
        }
    }
}
