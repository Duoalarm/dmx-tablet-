package cz.linka.lightdeck.dmx

/** Ready-made scenes filled into the first preset slots on first start. */
object FactoryPresets {
    private val base = GroupState()

    private fun all(s: GroupState) = mapOf(Group.SPOT to s, Group.WASH to s, Group.PAR to s)

    val list: List<Pair<String, Map<Group, GroupState>>> = listOf(
        "Bílá" to all(base.copy(color = 0)),
        "Klidná modrá" to mapOf(
            Group.SPOT to base.copy(color = 6, colorFx = ColorFx.PULSE, colorSpeed = 0.15f, moveFx = MoveFx.CIRCLE, moveSpeed = 0.1f, moveSize = 0.3f),
            Group.WASH to base.copy(color = 6, colorFx = ColorFx.PULSE, colorSpeed = 0.15f, moveFx = MoveFx.PAN_WAVE, moveSpeed = 0.1f, moveSize = 0.4f),
            Group.PAR to base.copy(color = 6, colorFx = ColorFx.PULSE, colorSpeed = 0.15f),
        ),
        "Červená" to mapOf(
            Group.SPOT to base.copy(color = 1, gobo = 2),
            Group.WASH to base.copy(color = 1),
            Group.PAR to base.copy(color = 1),
        ),
        "Duha" to mapOf(
            Group.SPOT to base.copy(colorFx = ColorFx.RAINBOW, colorSpeed = 0.35f, colorFan = 1f, moveFx = MoveFx.CIRCLE, moveSpeed = 0.2f),
            Group.WASH to base.copy(colorFx = ColorFx.RAINBOW, colorSpeed = 0.35f, colorFan = 1f, moveFx = MoveFx.CIRCLE, moveSpeed = 0.2f, moveFan = 0.5f),
            Group.PAR to base.copy(colorFx = ColorFx.RAINBOW, colorSpeed = 0.35f, colorFan = 1f),
        ),
        "Party" to mapOf(
            Group.SPOT to base.copy(colorFx = ColorFx.JUMP, colorSpeed = 0.6f, moveFx = MoveFx.EIGHT, moveSpeed = 0.5f, moveSize = 0.7f, prism = true, gobo = 3),
            Group.WASH to base.copy(colorFx = ColorFx.JUMP, colorSpeed = 0.6f, colorFan = 1f, moveFx = MoveFx.CIRCLE, moveSpeed = 0.5f, moveSize = 0.7f, moveFan = 0.5f),
            Group.PAR to base.copy(colorFx = ColorFx.JUMP, colorSpeed = 0.6f, colorFan = 1f),
        ),
        "Běžící světlo" to all(base.copy(color = 5, colorFx = ColorFx.CHASE, colorSpeed = 0.5f)),
        "Červená / modrá" to mapOf(
            Group.SPOT to base.copy(color = 1, color2 = 6, colorFx = ColorFx.ALTERNATE, colorSpeed = 0.45f, moveFx = MoveFx.PAN_WAVE, moveSpeed = 0.3f, moveFan = 0.5f),
            Group.WASH to base.copy(color = 1, color2 = 6, colorFx = ColorFx.ALTERNATE, colorSpeed = 0.45f, moveFx = MoveFx.PAN_WAVE, moveSpeed = 0.3f, moveFan = 0.5f),
            Group.PAR to base.copy(color = 1, color2 = 6, colorFx = ColorFx.ALTERNATE, colorSpeed = 0.45f),
        ),
        "Ballyhoo" to mapOf(
            Group.SPOT to base.copy(color = 0, gobo = 4, moveFx = MoveFx.BALLYHOO, moveSpeed = 0.6f, moveSize = 0.9f, moveFan = 0.5f),
            Group.WASH to base.copy(colorFx = ColorFx.RAINBOW, colorSpeed = 0.5f, colorFan = 1f, moveFx = MoveFx.BALLYHOO, moveSpeed = 0.6f, moveSize = 0.9f, moveFan = 0.5f),
            Group.PAR to base.copy(colorFx = ColorFx.RAINBOW, colorSpeed = 0.5f, colorFan = 1f),
        ),
        "Strobo" to all(base.copy(color = 0, strobe = 0.7f)),
        "Pomalý pohyb" to mapOf(
            Group.SPOT to base.copy(color = 5, gobo = 1, moveFx = MoveFx.DIAMOND, moveSpeed = 0.1f, moveSize = 0.6f, moveFan = 0.25f),
            Group.WASH to base.copy(color = 5, moveFx = MoveFx.DIAMOND, moveSpeed = 0.1f, moveSize = 0.6f, moveFan = 0.25f),
            Group.PAR to base.copy(color = 5),
        ),
        "Záblesky" to all(base.copy(colorFx = ColorFx.FLASH, colorSpeed = 0.55f, colorFan = 1f, color = 0)),
        "Zelená / žlutá" to all(base.copy(color = 4, color2 = 3, colorFx = ColorFx.ALTERNATE, colorSpeed = 0.4f)),
        "Tma" to all(base.copy(on = false)),
    )
}
