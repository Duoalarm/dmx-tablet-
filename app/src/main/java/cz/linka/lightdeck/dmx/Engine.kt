package cz.linka.lightdeck.dmx

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Computes one 512-channel DMX frame from the current Controller state. */
object Engine {
    private val startNanos = System.nanoTime()

    /** Thunder colour wheel centre values: white, colour 1..7. */
    private val THUNDER_WHEEL = intArrayOf(7, 23, 39, 55, 71, 87, 103, 119)

    /** Thunder static gobo wheel: open, gobo 1..8. */
    private val THUNDER_GOBO = intArrayOf(3, 10, 17, 24, 31, 38, 45, 52, 59)

    /** Thunder rotating gobo wheel: open, gobo 1..6. */
    private val THUNDER_ROT_GOBO = intArrayOf(7, 23, 39, 55, 71, 87, 111)

    /** Beat divisions for BPM sync, from slow (speed 0) to fast (speed 1): beats per step. */
    private val DIVISIONS = doubleArrayOf(8.0, 4.0, 2.0, 1.0, 0.5, 0.25)

    private val frozen = ByteArray(512)
    private var wasFrozen = false
    private var wowStartNanos = 0L

    private class Out(var r: Float, var g: Float, var b: Float, var w: Float, var intensity: Float)

    fun seconds(): Double = (System.nanoTime() - startNanos) / 1e9

    fun division(speed: Float): Double = DIVISIONS[(speed * (DIVISIONS.size - 1)).roundToInt().coerceIn(0, DIVISIONS.size - 1)]

    fun divisionLabel(speed: Float): String = when (val d = division(speed)) {
        0.5 -> "1/2"
        0.25 -> "1/4"
        else -> d.toInt().toString()
    }

    /** Colour effect position in steps. */
    private fun colorSteps(speed: Float, t: Double): Double {
        val c = Controller
        return when (c.syncMode) {
            SyncMode.TIME -> t * 0.1 * 80.0.pow(speed.toDouble())
            SyncMode.BPM -> t * c.bpm / 60.0 / division(speed)
            SyncMode.PULSE -> t * 0.1 * 80.0.pow(speed.toDouble()) * 0.2 + c.pulseCount
        }
    }

    /** Movement effect position in cycles. */
    private fun moveCycles(speed: Float, t: Double): Double {
        val c = Controller
        return when (c.syncMode) {
            SyncMode.TIME -> t * 0.02 * 50.0.pow(speed.toDouble())
            SyncMode.BPM -> t * c.bpm / 60.0 / division(speed) / 4.0
            SyncMode.PULSE -> t * 0.02 * 50.0.pow(speed.toDouble()) * 0.3 + c.pulseCount * 0.125
        }
    }

    fun render(out: ByteArray) {
        java.util.Arrays.fill(out, 0.toByte())
        val c = Controller
        val t = seconds()
        val anySolo = c.solo.any { it }
        val blinder = c.blinderHeld || c.blinderLatched
        val wow = c.wowHeld || c.wowLatched
        if (wow) {
            if (wowStartNanos == 0L) wowStartNanos = System.nanoTime()
        } else {
            wowStartNanos = 0L
        }
        val strobeButton = if (c.strobeHeld || c.strobeLatched) c.strobeSpeed else 0f

        for (g in Group.entries) {
            val members = GROUP_MEMBERS.getValue(g)
            val gi = g.ordinal
            members.forEachIndexed { k, idx ->
                val f = RIG[idx]
                val st = c.fx(idx)
                var col = computeColor(st, k, members.size, t)
                var dim = if (st.on) st.dimmer * col.intensity else 0f
                dim *= c.master * c.subDim[gi]
                if (anySolo && !c.solo[gi]) dim = 0f
                var strobe = maxOf(st.strobe, strobeButton)
                var white = false

                if (c.subFlash[gi] || blinder || c.identify == idx) {
                    white = true
                    dim = 1f
                }
                if (wow) {
                    val held = (System.nanoTime() - wowStartNanos) / 1e9
                    val hz = c.bpm / 60.0 * 2.0.pow(1.0 + minOf(held, 3.0))
                    white = true
                    dim = if (frac(t * hz) < 0.35) 1f else 0f
                    strobe = 0f
                }
                if (white) col = Out(0f, 0f, 0f, 1f, 1f)

                val (pan, tilt) = position(f, st, k, members.size, t)
                writeFixture(f, st, col, dim, strobe, pan, tilt, t, out)
            }
        }

        // Manual channel overrides (Fadery screen).
        for (f in RIG) {
            if (f.group == null) continue
            for (i in f.overrides.indices) {
                val v = f.overrides[i]
                if (v >= 0) set(out, f.address + i, v)
            }
        }

        // Freeze holds the light output.
        val freeze = c.freezeHeld || c.freezeLatched
        if (freeze) {
            if (!wasFrozen) System.arraycopy(out, 0, frozen, 0, 512)
            System.arraycopy(frozen, 0, out, 0, 512)
        }
        wasFrozen = freeze

        if (c.blackout) java.util.Arrays.fill(out, 0.toByte())

        // Specials are always live and are never frozen.
        for (f in RIG) {
            when (f.kind) {
                FixtureKind.FOG -> {
                    val on = (c.fogHeld || c.fogLatched || c.smokeHeld || c.smokeLatched) && !c.blackout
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
                    for (i in 0 until 8) {
                        val o = f.overrides[i]
                        set(out, f.address + i, if (o >= 0) o else if (c.relays[i]) 255 else 0)
                    }
                }
                else -> Unit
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

    private fun frac(x: Double): Double = x - floor(x)

    private fun hash(a: Int, b: Int): Int {
        var h = a * 374761393 + b * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    private fun paletteOut(colors: List<Int>, i: Int): Out {
        val pal = Controller.palette
        val idx = colors[((i % colors.size) + colors.size) % colors.size].coerceIn(0, pal.size - 1)
        val p = pal[idx]
        return Out(p.r / 255f, p.g / 255f, p.b / 255f, p.w / 255f, 1f)
    }

    private fun mix(a: Out, b: Out, x: Float): Out = Out(
        a.r + (b.r - a.r) * x,
        a.g + (b.g - a.g) * x,
        a.b + (b.b - a.b) * x,
        a.w + (b.w - a.w) * x,
        a.intensity + (b.intensity - a.intensity) * x,
    )

    /** Blend factor for the Fade parameter: 0 = hard cut, 1 = continuous blend. */
    private fun fadeAmount(f: Double, fade: Float): Float {
        if (fade <= 0.01f) return 0f
        val start = 1.0 - fade
        return if (f <= start) 0f else ((f - start) / fade).toFloat().coerceIn(0f, 1f)
    }

    private fun computeColor(st: FxState, k: Int, n: Int, t: Double): Out {
        val colors = st.colors.ifEmpty { listOf(0) }
        val m = colors.size
        val steps = colorSteps(st.cSpeed, t)
        val phase = st.cPhase.toDouble() * k * (if (n > 0) maxOf(1.0, m.toDouble()) / n else 0.0)

        return when (st.colorFx) {
            ColorFx.STATIC -> paletteOut(colors, k)
            ColorFx.JUMP -> {
                val p = steps + phase
                val i = floor(p).toInt()
                mix(paletteOut(colors, i), paletteOut(colors, i + 1), fadeAmount(frac(p), st.cFade))
            }
            ColorFx.RAINBOW -> {
                val h = frac(steps * 0.1 + st.cPhase.toDouble() * k / maxOf(n, 1))
                val (r, g, b) = hueToRgb(h)
                Out(r, g, b, 0f, 1f)
            }
            ColorFx.CHASE -> {
                val pos = frac(steps / maxOf(n, 1) - (if (n > 0) k.toDouble() / n else 0.0) * (0.25 + st.cPhase * 0.75))
                val width = 0.1 + st.cSize * 0.8
                val o = paletteOut(colors, floor(steps / maxOf(n, 1)).toInt())
                val edge = if (st.cFade > 0.01f) {
                    val d = pos / width
                    if (d > 1.0) 0f else (1.0 - d).pow(0.5 + (1 - st.cFade) * 3).toFloat()
                } else if (pos < width) 1f else 0f
                o.intensity = edge
                o
            }
            ColorFx.PULSE -> {
                val p = steps * 0.5 + phase / maxOf(m, 1)
                val o = paletteOut(colors, floor(p).toInt())
                val s = (0.5 - 0.5 * cos(2 * PI * frac(p))).toFloat()
                val depth = 0.3f + 0.7f * st.cSize
                o.intensity = 1f - depth + depth * s.coerceIn(0f, 1f)
                o
            }
            ColorFx.ALTERNATE -> {
                val i = floor(steps).toInt()
                val p = frac(steps)
                val a = paletteOut(colors, k + i)
                val b = if (m >= 2) paletteOut(colors, k + i + 1) else Out(0f, 0f, 0f, 0f, 0f)
                if (m < 2 && (k + i) % 2 != 0) Out(0f, 0f, 0f, 0f, 0f) else mix(a, b, fadeAmount(p, st.cFade))
            }
            ColorFx.RANDOM -> {
                val i = floor(steps).toInt()
                val cur = paletteOut(colors, abs(hash(i, k)) % maxOf(m, 1))
                val next = paletteOut(colors, abs(hash(i + 1, k)) % maxOf(m, 1))
                mix(cur, next, fadeAmount(frac(steps), st.cFade))
            }
            ColorFx.FLASH -> {
                val p = steps + st.cPhase.toDouble() * k / maxOf(n, 1)
                val o = paletteOut(colors, floor(p).toInt())
                val duty = 0.05 + st.cSize * 0.6
                o.intensity = if (frac(p) < duty) 1f else 0f
                o
            }
        }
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

    /** Returns pan, tilt in 0..1 after limits and inversion. */
    private fun position(f: Fixture, st: FxState, k: Int, n: Int, t: Double): Pair<Float, Float> {
        if (!f.hasPanTilt) return 0.5f to 0.5f
        val a = 2 * PI * (moveCycles(st.mSpeed, t) + if (n > 0) st.mPhase.toDouble() * k / n else 0.0)
        val s = st.mSize * 0.35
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
        val fanOffset = if (st.fanOn && n > 1) st.fan * (k.toFloat() / (n - 1) - 0.5f) * 0.5f else 0f
        var p = (st.pan + fanOffset + s * dp).toFloat().coerceIn(0f, 1f)
        var q = (st.tilt + s * dt).toFloat().coerceIn(0f, 1f)
        if (f.invertPan) p = 1f - p
        if (f.invertTilt) q = 1f - q
        p = f.panMin + p * (f.panMax - f.panMin)
        q = f.tiltMin + q * (f.tiltMax - f.tiltMin)
        return p to q
    }

    /** Nearest Thunder wheel slot to an RGBW colour. */
    private fun wheelSlot(o: Out): Int {
        if (o.w > 0.5f && o.w >= maxOf(o.r, o.g, o.b) * 0.8f) return 0
        if (o.r > 0.85f && o.g > 0.85f && o.b > 0.85f) return 0
        val pal = Controller.palette
        var best = 0
        var bestD = Float.MAX_VALUE
        val white = Rgbw(0, 0, 0, 255)
        for (slot in 0..7) {
            val p = if (slot == 0) white else pal[Controller.wheelMap[slot - 1].coerceIn(0, pal.size - 1)]
            val pr = ((p.r + p.w).coerceAtMost(255)) / 255f
            val pg = ((p.g + p.w).coerceAtMost(255)) / 255f
            val pb = ((p.b + p.w).coerceAtMost(255)) / 255f
            val r = (o.r + o.w).coerceAtMost(1f)
            val g = (o.g + o.w).coerceAtMost(1f)
            val b = (o.b + o.w).coerceAtMost(1f)
            val d = (pr - r) * (pr - r) + (pg - g) * (pg - g) + (pb - b) * (pb - b)
            if (d < bestD) {
                bestD = d
                best = slot
            }
        }
        return best
    }

    /** Software strobe for fixtures without a strobe channel. */
    private fun softStrobe(strobe: Float, t: Double): Float {
        if (strobe < 0.02f) return 1f
        val hz = 1.0 + strobe * 19.0
        return if (frac(t * hz) < 0.2) 1f else 0f
    }

    private fun writeFixture(
        f: Fixture,
        st: FxState,
        col: Out,
        dim: Float,
        strobe: Float,
        pan: Float,
        tilt: Float,
        t: Double,
        out: ByteArray,
    ) {
        val a = f.address
        when (f.kind) {
            FixtureKind.THUNDER -> {
                set(out, a, (dim * 255).toInt())
                set(out, a + 1, if (strobe > 0.02f) 8 + (strobe * 242).toInt() else 255)
                set16(out, a + 2, a + 13, pan)
                set16(out, a + 3, a + 14, tilt)
                set(out, a + 4, 0)
                set(out, a + 5, THUNDER_WHEEL[wheelSlot(col)])
                set(out, a + 6, THUNDER_GOBO[st.gobo.coerceIn(0, THUNDER_GOBO.size - 1)])
                set(out, a + 7, THUNDER_ROT_GOBO[st.rotGobo.coerceIn(0, THUNDER_ROT_GOBO.size - 1)])
                val rot = st.goboRot
                set(
                    out,
                    a + 8,
                    when {
                        rot > 0.02f -> 176 + (rot * 39).toInt()
                        rot < -0.02f -> 216 + (-rot * 39).toInt()
                        else -> 7
                    },
                )
                set(out, a + 9, if (st.prism) 159 else 31)
                set(out, a + 10, (st.frost * 255).toInt())
                set(out, a + 11, (st.focus * 255).toInt())
                set(out, a + 12, (st.zoom * 255).toInt())
                set(out, a + 15, 0)
            }
            FixtureKind.WASH -> {
                set(out, a, (dim * softStrobe(strobe, t) * 255).toInt())
                set(out, a + 1, (col.r * 255).toInt())
                set(out, a + 2, (col.g * 255).toInt())
                set(out, a + 3, (col.b * 255).toInt())
                set(out, a + 4, (col.w * 255).toInt())
                set(out, a + 5, 0)
                set16(out, a + 6, a + 8, pan)
                set16(out, a + 7, a + 9, tilt)
                set(out, a + 10, 0)
            }
            FixtureKind.PAR -> {
                val w = col.w
                set(out, a, ((col.r + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 1, ((col.g + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 2, ((col.b + w).coerceAtMost(1f) * dim * 255).toInt())
                set(out, a + 3, if (strobe > 0.02f) (strobe * 255).toInt() else 0)
                set(out, a + 4, 0)
                set(out, a + 5, 0)
            }
            else -> Unit
        }
    }
}
