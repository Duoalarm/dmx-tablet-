package cz.linka.lightdeck.dmx

/** Ready-made scenes filled into bank A on first start. Colour numbers refer to DEFAULT_PALETTE. */
object FactoryPresets {
    private val base = FxState()

    private fun all(s: FxState) = mapOf(Group.SPOT to s, Group.WASH to s, Group.PAR to s)

    val list: List<Pair<String, Map<Group, FxState>>> = listOf(
        "Bílá" to all(base.copy(colors = listOf(0))),
        "Klidná modrá" to mapOf(
            Group.SPOT to base.copy(colors = listOf(11), colorFx = ColorFx.PULSE, cSpeed = 0.15f, moveFx = MoveFx.CIRCLE, mSpeed = 0.15f, mSize = 0.3f),
            Group.WASH to base.copy(colors = listOf(11, 12), colorFx = ColorFx.PULSE, cSpeed = 0.15f, moveFx = MoveFx.PAN_WAVE, mSpeed = 0.15f, mSize = 0.4f),
            Group.PAR to base.copy(colors = listOf(11, 12), colorFx = ColorFx.PULSE, cSpeed = 0.15f),
        ),
        "Duha" to mapOf(
            Group.SPOT to base.copy(colorFx = ColorFx.RAINBOW, cSpeed = 0.35f, cPhase = 1f, moveFx = MoveFx.CIRCLE, mSpeed = 0.25f),
            Group.WASH to base.copy(colorFx = ColorFx.RAINBOW, cSpeed = 0.35f, cPhase = 1f, moveFx = MoveFx.CIRCLE, mSpeed = 0.25f, mPhase = 0.5f),
            Group.PAR to base.copy(colorFx = ColorFx.RAINBOW, cSpeed = 0.35f, cPhase = 1f),
        ),
        "Party" to mapOf(
            Group.SPOT to base.copy(colors = listOf(2, 11, 7, 14), colorFx = ColorFx.JUMP, cSpeed = 0.55f, cFade = 0f, moveFx = MoveFx.EIGHT, mSpeed = 0.5f, mSize = 0.7f, prism = true, gobo = 3),
            Group.WASH to base.copy(colors = listOf(2, 11, 7, 14), colorFx = ColorFx.JUMP, cSpeed = 0.55f, cPhase = 1f, moveFx = MoveFx.CIRCLE, mSpeed = 0.5f, mSize = 0.7f, mPhase = 0.5f),
            Group.PAR to base.copy(colors = listOf(2, 11, 7, 14), colorFx = ColorFx.JUMP, cSpeed = 0.55f, cPhase = 1f),
        ),
        "Běžící světlo" to all(base.copy(colors = listOf(9, 13), colorFx = ColorFx.CHASE, cSpeed = 0.5f, cSize = 0.3f)),
        "Červená / modrá" to mapOf(
            Group.SPOT to base.copy(colors = listOf(2, 11), colorFx = ColorFx.ALTERNATE, cSpeed = 0.45f, moveFx = MoveFx.PAN_WAVE, mSpeed = 0.3f, mPhase = 0.5f),
            Group.WASH to base.copy(colors = listOf(2, 11), colorFx = ColorFx.ALTERNATE, cSpeed = 0.45f, moveFx = MoveFx.PAN_WAVE, mSpeed = 0.3f, mPhase = 0.5f),
            Group.PAR to base.copy(colors = listOf(2, 11), colorFx = ColorFx.ALTERNATE, cSpeed = 0.45f),
        ),
        "Ballyhoo" to mapOf(
            Group.SPOT to base.copy(colors = listOf(0), gobo = 4, moveFx = MoveFx.BALLYHOO, mSpeed = 0.6f, mSize = 0.9f, mPhase = 0.5f),
            Group.WASH to base.copy(colorFx = ColorFx.RAINBOW, cSpeed = 0.5f, cPhase = 1f, moveFx = MoveFx.BALLYHOO, mSpeed = 0.6f, mSize = 0.9f, mPhase = 0.5f),
            Group.PAR to base.copy(colorFx = ColorFx.RAINBOW, cSpeed = 0.5f, cPhase = 1f),
        ),
        "Pomalý pohyb" to mapOf(
            Group.SPOT to base.copy(colors = listOf(9), gobo = 1, moveFx = MoveFx.DIAMOND, mSpeed = 0.15f, mSize = 0.6f, mPhase = 0.25f),
            Group.WASH to base.copy(colors = listOf(9, 13), colorFx = ColorFx.JUMP, cSpeed = 0.15f, cFade = 1f, moveFx = MoveFx.DIAMOND, mSpeed = 0.15f, mSize = 0.6f, mPhase = 0.25f),
            Group.PAR to base.copy(colors = listOf(9, 13), colorFx = ColorFx.JUMP, cSpeed = 0.15f, cFade = 1f),
        ),
        "Záblesky" to all(base.copy(colors = listOf(0), colorFx = ColorFx.FLASH, cSpeed = 0.55f, cPhase = 1f, cSize = 0.2f)),
        "Tma" to all(base.copy(on = false)),
    )
}
