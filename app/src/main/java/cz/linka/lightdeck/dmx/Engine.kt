package cz.linka.lightdeck.dmx

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.cos

/** Computes one 512-channel DMX frame from the current Controller state. */
object Engine {
    private val startNanos = System.nanoTime()

    /** Thunder colour wheel centre values: white, colour 1..7. */
    private val THUNDER_WHEEL = intArrayOf(7, 23, 39, 55, 71, 87, 103, 119)

    /** Thunder static gobo wheel: open, gobo 1..8. */
    private val THUNDER_GOBO = intArrayOf(3, 10, 17, 24, 31, 38, 45, 52, 59)

    private class ColorOut(var index: Int, var r: Float, var g: Float, var b: Float, var w: Float, var intensity: Float)

    fun render(out: ByteArray) {
        java.util.Arrays.fill(out, 0.toByte())
        val c = Controller
        val t = (System.nanoTime() - startNanos) / 1e9
        val master = if (c.blackout) 0f else c.master

        for (group in Group.entries) {
            val fixtures = fixturesIn(group)
            val st = c.state(group)
            fixtures.forEachIndexed { k, f -> renderFixture(f, st, k, fixtures.size, t, master, out) }
        }

        for (f in RIG) {
            when (f.kind) {
                FixtureKind.FOG -> {
                    val on = (c.fogHeld || c.fogLatched) && !c.blackout
                    set(out, f.address, if (on) (c.fogLevel * 255).toInt() else 0)
                    set(out, f.address + 1, 0)
                }
                FixtureKind.FIRE -> {
                    val unit = if (f.id == "fire2") 1 else 0
                    val firing = c.fireArmed && !c.blackout && c.fireHeld.getOrElse(unit) { false }
                    set(out, f.address, if (firing) 255 else 0)
                    set(out, f.address + 1, (c.fireDuration * 255).toInt())
                }
                FixtureKind.RELAY -> {
                    for (i in 0 until 8) set(out, f.address + i, if (c.relays[i]) 255 else 0)
                }
                else -> Unit
            }
        }

        // Channel test overrides the selected fixture's channels.
        c.testFixture?.let { idx ->
            val f = RIG.getOrNull(idx) ?: return@let
            if (f.kind == FixtureKind.FIRE && !c.fireArmed) {
                // Never fire from the test screen unless armed.
                for (i in 0 until f.channelCount) set(out, f.address + i, if (i == 0) 0 else c.testValues[i])
            } else {
                for (i in 0 until f.channelCount) set(out, f.address + i, c.testValues[i])
            }
        }
    }

    private fun set(out: ByteArray, address: Int, value: Int) {
        val i = address - 1
        if (i in 0..511) out[i] = value.coerceIn(0, 255).toByte()
    }

    private fun set16(out: ByteArray, coarseAddr: Int, fineAddr: Int, v: Float) {
        val x = (v.coerceIn(0f, 1f) * 65535f).toInt()
        set(out, coarseAddr, x shr 8)
        set(out, fineAddr, x and 0xFF)
    }

    /** Slider 0..1 -> 0.05..2 cycles per second (exponential feel). */
    private fun rate(speed: Float): Double = 0.05 * 40.0.pow(speed.toDouble())

    private fun frac(x: Double): Double = x - floor(x)

    private fun hash(a: Int, b: Int): Int {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    private fun computeColor(st: GroupState, k: Int, n: Int, t: Double): ColorOut {
        val beat = t * rate(st.colorSpeed)
        val phase = if (n > 0) st.colorFan.toDouble() * k / n else 0.0
        var idx = st.color
        var intensity = 1f
        var hue: Double? = null

        when (st.colorFx) {
            ColorFx.STATIC -> Unit
            ColorFx.RAINBOW -> {
                val h = frac(beat * 0.5 + phase)
                hue = h
                idx = 1 + (floor(h * 7).toInt() % 7)
            }
            ColorFx.JUMP -> idx = ((floor(beat * 2 + phase * 8).toInt() % PALETTE.size) + PALETTE.size) % PALETTE.size
            ColorFx.CHASE -> intensity = if (n > 0 && floor(beat * 4).toInt() % n == k) 1f else 0f
            ColorFx.PULSE -> intensity = (0.5 + 0.5 * sin(2 * PI * (beat + phase))).toFloat()
            ColorFx.ALTERNATE -> idx = if ((k + floor(beat * 2).toInt()) % 2 == 0) st.color else st.color2
            ColorFx.RANDOM -> idx = abs(hash(floor(beat * 2).toInt(), k)) % PALETTE.size
            ColorFx.FLASH -> intensity = if (frac(beat * 2 + phase) < 0.15) 1f else 0f
        }

        val out = ColorOut(idx, 0f, 0f, 0f, 0f, intensity)
        if (hue != null) {
            val (r, g, b) = hueToRgb(hue)
            out.r = r; out.g = g; out.b = b
        } else {
            val p = PALETTE[idx.coerceIn(0, PALETTE.size - 1)]
            out.r = p.r / 255f; out.g = p.g / 255f; out.b = p.b / 255f; out.w = p.w / 255f
        }
        return out
    }

    private fun hueToRgb(h: Double): Triple<Float, Float, Float> {
        val x = h * 6.0
        val i = floor(x).toInt() % 6
        val f = (x - floor(x)).toFloat()
        return when (i) {
            0 -> Triple(1f, f, 0f)
            1 -> Triple(1f - f, 1f, 0f)
            2 -> Triple(0f, 1f, f)
            3 -> Triple(0f, 1f - f, 1f)
            4 -> Triple(f, 0f, 1f)
            else -> Triple(1f, 0f, 1f - f)
        }
    }

    private fun tri(x: Double): Double {
        val f = frac(x)
        return if (f < 0.5) 4 * f - 1 else 3 - 4 * f // -1..1
    }

    /** Returns pan, tilt in 0..1. */
    private fun computePosition(st: GroupState, k: Int, n: Int, t: Double): Pair<Float, Float> {
        val a = 2 * PI * (t * rate(st.moveSpeed) + if (n > 0) st.moveFan.toDouble() * k / n else 0.0)
        val s = st.moveSize * 0.3
        val (dp, dt) = when (st.moveFx) {
            MoveFx.NONE -> 0.0 to 0.0
            MoveFx.CIRCLE -> cos(a) to sin(a)
            MoveFx.EIGHT -> sin(a) to sin(2 * a) * 0.6
            MoveFx.PAN_WAVE -> sin(a) to 0.0
            MoveFx.TILT_WAVE -> 0.0 to sin(a)
            MoveFx.DIAMOND -> tri(a / (2 * PI)) to tri(a / (2 * PI) + 0.25)
            MoveFx.BALLYHOO -> sin(a) to sin(3 * a) * 0.5
            MoveFx.RANDOM -> (sin(a) * 0.6 + sin(a * 2.3 + 1.0) * 0.4) to (sin(a * 1.7 + 2.0) * 0.6 + sin(a * 3.1) * 0.4)
        }
        return (st.pan + s * dp).toFloat().coerceIn(0f, 1f) to (st.tilt + s * dt).toFloat().coerceIn(0f, 1f)
    }

    /** Software strobe for fixtures without a strobe channel. */
    private fun softStrobe(strobe: Float, t: Double): Float {
        if (strobe < 0.02f) return 1f
        val hz = 1.0 + strobe * 19.0
        return if (frac(t * hz) < 0.2) 1f else 0f
    }

    private fun renderFixture(f: Fixture, st: GroupState, k: Int, n: Int, t: Double, master: Float, out: ByteArray) {
        val color = computeColor(st, k, n, t)
        val dim = if (st.on) st.dimmer * master * color.intensity else 0f
        val a = f.address
        when (f.kind) {
            FixtureKind.THUNDER -> {
                val (pan, tilt) = computePosition(st, k, n, t)
                set(out, a, (dim * 255).toInt())
                set(out, a + 1, if (st.strobe > 0.02f) 8 + (st.strobe * 242).toInt() else 255)
                set16(out, a + 2, a + 13, pan)
                set16(out, a + 3, a + 14, tilt)
                set(out, a + 4, 0)
                set(out, a + 5, THUNDER_WHEEL[color.index.coerceIn(0, THUNDER_WHEEL.size - 1)])
                set(out, a + 6, THUNDER_GOBO[st.gobo.coerceIn(0, THUNDER_GOBO.size - 1)])
                set(out, a + 7, 7)
                set(out, a + 8, 7)
                set(out, a + 9, if (st.prism) 159 else 31)
                set(out, a + 10, (st.frost * 255).toInt())
                set(out, a + 11, (st.focus * 255).toInt())
                set(out, a + 12, (st.zoom * 255).toInt())
                set(out, a + 15, 0)
            }
            FixtureKind.WASH -> {
                val (pan, tilt) = computePosition(st, k, n, t)
                set(out, a, (dim * softStrobe(st.strobe, t) * 255).toInt())
                set(out, a + 1, (color.r * 255).toInt())
                set(out, a + 2, (color.g * 255).toInt())
                set(out, a + 3, (color.b * 255).toInt())
                set(out, a + 4, (color.w * 255).toInt())
                set(out, a + 5, 0)
                set16(out, a + 6, a + 8, pan)
                set16(out, a + 7, a + 9, tilt)
                set(out, a + 10, 0)
            }
            FixtureKind.PAR -> {
                // No dimmer channel: scale RGB. White = all three.
                val w = color.w
                set(out, a, ((color.r + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 1, ((color.g + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 2, ((color.b + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 3, if (st.strobe > 0.02f) (st.strobe * 255).toInt() else 0)
                set(out, a + 4, 0)
                set(out, a + 5, 0)
            }
            else -> Unit
        }
    }
}
