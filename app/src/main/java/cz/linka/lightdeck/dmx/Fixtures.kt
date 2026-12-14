package cz.linka.lightdeck.dmx

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Groups of fixtures of the same type. */
enum class Group(val label: String, val short: String) {
    SPOT("Thundery", "T"),
    WASH("LED Beamy", "B"),
    PAR("LED PARy", "P"),
}

/**
 * Fixture types with their channel layout, taken from the user's own
 * Nicolaudie profiles (Skystar, Wash, LED PAR 64 RGB, Mlha, Spray the Fire, Spínač kanálů).
 */
enum class FixtureKind(val label: String, val channels: List<String>) {
    THUNDER(
        "Skystar Thunder 150",
        listOf(
            "Dimmer", "Shutter / strobo", "Pan", "Tilt", "Rychlost P/T", "Barevné kolo",
            "Gobo statické", "Gobo rotační", "Rotace gobo", "Hranol", "Frost", "Focus",
            "Zoom", "Pan jemně", "Tilt jemně", "Reset (250–253)",
        ),
    ),
    WASH(
        "LED Beam (Wash)",
        listOf(
            "Dimmer", "Červená", "Zelená", "Modrá", "Bílá", "Color Mix",
            "Pan", "Tilt", "Pan jemně", "Tilt jemně", "Rychlost P/T",
        ),
    ),
    PAR(
        "BeamZ LED PAR 64 RGB",
        listOf("Červená", "Zelená", "Modrá", "Strobo", "Auto program", "Rychlost auto"),
    ),
    FOG("Mlha ADJ", listOf("Výkon mlhy", "Interval")),
    FIRE("Spray the Fire", listOf("Oheň (128+ = hoří)", "Délka plamene")),
    RELAY(
        "Reléový spínač 8ch",
        listOf(
            "1 Vertikal fog", "2 Eurolite fog / ohně", "Spínač 3", "Spínač 4",
            "Spínač 5", "Spínač 6", "Spínač 7", "Spínač 8",
        ),
    ),
}

class Fixture(
    val id: String,
    val name: String,
    val shortName: String,
    val kind: FixtureKind,
    val group: Group?,
    val defaultAddress: Int,
) {
    var address by mutableIntStateOf(defaultAddress)
    val channelCount: Int get() = kind.channels.size
    val hasPanTilt: Boolean get() = kind == FixtureKind.THUNDER || kind == FixtureKind.WASH

    // Position limits (0..1) and inversion, like the myDMX GO limitations grid.
    var panMin by mutableFloatStateOf(0f)
    var panMax by mutableFloatStateOf(1f)
    var tiltMin by mutableFloatStateOf(0f)
    var tiltMax by mutableFloatStateOf(1f)
    var invertPan by mutableStateOf(false)
    var invertTilt by mutableStateOf(false)

    /** Manual channel overrides: -1 = automatic, 0..255 = fixed value. */
    val overrides = mutableStateListOf<Int>().apply { repeat(kind.channels.size) { add(-1) } }
    val hasOverrides: Boolean get() = overrides.any { it >= 0 }
}

/** The user's rig with proposed default addresses (editable in Settings). */
val RIG: List<Fixture> = buildList {
    listOf(1, 17, 33, 49).forEachIndexed { i, a ->
        add(Fixture("spot${i + 1}", "Thunder ${i + 1}", "T${i + 1}", FixtureKind.THUNDER, Group.SPOT, a))
    }
    listOf(101, 121, 141, 161).forEachIndexed { i, a ->
        add(Fixture("wash${i + 1}", "LED Beam ${i + 1}", "B${i + 1}", FixtureKind.WASH, Group.WASH, a))
    }
    listOf(201, 211, 221, 231).forEachIndexed { i, a ->
        add(Fixture("par${i + 1}", "LED PAR ${i + 1}", "P${i + 1}", FixtureKind.PAR, Group.PAR, a))
    }
    add(Fixture("fog1", "Mlha", "M", FixtureKind.FOG, null, 301))
    add(Fixture("fire1", "Oheň 1", "O1", FixtureKind.FIRE, null, 311))
    add(Fixture("fire2", "Oheň 2", "O2", FixtureKind.FIRE, null, 321))
    add(Fixture("relay1", "Spínač 8ch", "S", FixtureKind.RELAY, null, 401))
}

/** RIG indices of the fixtures in a group, in order. */
val GROUP_MEMBERS: Map<Group, List<Int>> = Group.entries.associateWith { g ->
    RIG.indices.filter { RIG[it].group == g }
}

/** RIG indices of all light fixtures (fixtures that belong to a group). */
val LIGHT_INDICES: List<Int> = RIG.indices.filter { RIG[it].group != null }
