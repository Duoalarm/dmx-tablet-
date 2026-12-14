package cz.linka.lightdeck.dmx

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Groups that the live screen controls together. */
enum class Group(val label: String) {
    SPOT("Thunder 150"),
    WASH("LED Beam"),
    PAR("LED PAR"),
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
    val kind: FixtureKind,
    val group: Group?,
    val defaultAddress: Int,
) {
    var address by mutableIntStateOf(defaultAddress)
    val channelCount: Int get() = kind.channels.size
}

/** The user's rig with proposed default addresses (editable in Settings). */
val RIG: List<Fixture> = buildList {
    listOf(1, 17, 33, 49).forEachIndexed { i, a ->
        add(Fixture("spot${i + 1}", "Thunder ${i + 1}", FixtureKind.THUNDER, Group.SPOT, a))
    }
    listOf(101, 121, 141, 161).forEachIndexed { i, a ->
        add(Fixture("wash${i + 1}", "LED Beam ${i + 1}", FixtureKind.WASH, Group.WASH, a))
    }
    listOf(201, 211, 221, 231).forEachIndexed { i, a ->
        add(Fixture("par${i + 1}", "LED PAR ${i + 1}", FixtureKind.PAR, Group.PAR, a))
    }
    add(Fixture("fog1", "Mlha", FixtureKind.FOG, null, 301))
    add(Fixture("fire1", "Oheň 1", FixtureKind.FIRE, null, 311))
    add(Fixture("fire2", "Oheň 2", FixtureKind.FIRE, null, 321))
    add(Fixture("relay1", "Spínač 8ch", FixtureKind.RELAY, null, 401))
}

fun fixturesIn(group: Group): List<Fixture> = RIG.filter { it.group == group }
