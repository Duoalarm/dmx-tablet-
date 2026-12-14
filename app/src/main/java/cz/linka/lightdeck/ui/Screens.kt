package cz.linka.lightdeck.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import cz.linka.lightdeck.dmx.AudioPulse
import cz.linka.lightdeck.dmx.Controller
import cz.linka.lightdeck.dmx.FixtureKind
import cz.linka.lightdeck.dmx.GROUP_MEMBERS
import cz.linka.lightdeck.dmx.LIGHT_INDICES
import cz.linka.lightdeck.dmx.RIG
import cz.linka.lightdeck.dmx.SyncMode

private val TABS = listOf("Živě" to "💡", "Speciály" to "🔥", "Fadery" to "🎚", "Nastavení" to "⚙")

@Composable
fun LightDeckApp() {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Amber,
            secondary = Amber,
            background = Color(0xFF121212),
            surface = Color(0xFF121212),
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF121212)) {
            var tab by remember { mutableIntStateOf(0) }
            Column(Modifier.fillMaxSize()) {
                TopBar()
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(containerColor = Color(0xFF181818)) {
                        TABS.forEachIndexed { i, (name, icon) ->
                            NavigationRailItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Text(icon, fontSize = 22.sp) },
                                label = { Text(name, fontSize = 12.sp) },
                                colors = NavigationRailItemDefaults.colors(indicatorColor = Color(0xFF3A3A3A)),
                            )
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().padding(2.dp)) {
                        when (tab) {
                            0 -> LiveScreen()
                            1 -> SpecialScreen()
                            2 -> FaderScreen()
                            else -> SettingsScreen()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar() {
    val c = Controller
    val context = LocalContext.current
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            c.syncMode = SyncMode.PULSE
            AudioPulse.start()
        }
    }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF1A1A1A)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("LightDeck", color = Amber, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Box(
            Modifier.size(12.dp).background(
                when {
                    !c.outputEnabled -> Color.Gray
                    c.lastSendOk -> Color(0xFF2ECC40)
                    else -> DangerRed
                },
                CircleShape,
            ),
        )
        Spacer(Modifier.width(8.dp))
        SyncMode.entries.forEach { m ->
            ToggleButton(m.label, c.syncMode == m, {
                if (m == SyncMode.PULSE) {
                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (ok) {
                        c.syncMode = m
                        AudioPulse.start()
                    } else {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                } else {
                    c.syncMode = m
                    AudioPulse.stop()
                }
            }, Modifier.width(72.dp), height = 40.dp)
        }
        if (c.syncMode == SyncMode.PULSE) {
            LinearProgressIndicator(
                progress = { c.audioLevel },
                modifier = Modifier.width(60.dp).height(8.dp),
                color = Amber,
            )
        }
        Text("${c.bpm.toInt()} BPM", color = Color.White, fontSize = 14.sp, modifier = Modifier.width(70.dp), textAlign = TextAlign.End)
        Button(
            onClick = { c.tap() },
            colors = ButtonDefaults.buttonColors(containerColor = ButtonOff, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
        ) { Text("TAP", fontWeight = FontWeight.Bold) }
        if (c.testFixtureActive()) {
            Text("RUČNÍ FADERY", color = DangerRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Spacer(Modifier.weight(1f))
        Text("Master", color = Color.White, fontSize = 13.sp)
        Slider(
            value = c.master,
            onValueChange = { c.master = it },
            modifier = Modifier.width(200.dp),
            colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
        )
        Text("${(c.master * 100).toInt()} %", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(40.dp))
        Button(
            onClick = { c.blackout = !c.blackout },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (c.blackout) DangerRed else ButtonOff,
                contentColor = Color.White,
            ),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(if (c.blackout) "BLACKOUT ZAP" else "BLACKOUT", fontWeight = FontWeight.Bold)
        }
    }
}

private fun Controller.testFixtureActive(): Boolean = RIG.any { it.hasOverrides }

// ---------------------------------------------------------------- Specials

@Composable
private fun SpecialScreen() {
    val c = Controller
    Row(Modifier.fillMaxSize()) {
        Panel("Oheň – Spray the Fire", 1.2f) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ODJIŠTĚNO", color = if (c.fireArmed) DangerRed else TextDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = c.fireArmed,
                    onCheckedChange = { c.fireArmed = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = DangerRed),
                )
            }
            Text(
                "Oheň jde spustit jen po odjištění a jen po dobu držení tlačítka. Blackout ho vždy vypne.",
                color = TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HoldButton("OHEŇ 1", c.fireArmed, DangerRed, { c.fireHeld[0] = it }, Modifier.weight(1f).height(110.dp))
                HoldButton("OHEŇ 2", c.fireArmed, DangerRed, { c.fireHeld[1] = it }, Modifier.weight(1f).height(110.dp))
            }
            Spacer(Modifier.height(8.dp))
            HoldButton(
                "OBA NAJEDNOU",
                c.fireArmed,
                DangerRed,
                { c.fireHeld[0] = it; c.fireHeld[1] = it },
                Modifier.fillMaxWidth().height(90.dp),
            )
            SectionLabel("Délka plamene (kanál Duration)")
            LabeledSlider("Délka", c.fireDuration, {
                c.fireDuration = it
                c.saveSettings()
            })
        }
        Panel("Mlha", 0.9f) {
            LabeledSlider("Výkon", c.fogLevel, {
                c.fogLevel = it
                c.saveSettings()
            })
            Spacer(Modifier.height(10.dp))
            HoldButton("MLHA (držet)", true, Color(0xFF607D8B), { c.fogHeld = it }, Modifier.fillMaxWidth().height(110.dp))
            Spacer(Modifier.height(8.dp))
            ToggleButton(
                if (c.fogLatched) "Mlha trvale: ZAP" else "Mlha trvale: VYP",
                c.fogLatched,
                { c.fogLatched = !c.fogLatched },
                Modifier.fillMaxWidth(),
                height = 56.dp,
            )
        }
        Panel("Reléový spínač", 0.9f) {
            FixtureKind.RELAY.channels.forEachIndexed { i, name ->
                ToggleButton(
                    "$name: ${if (c.relays[i]) "ZAP" else "VYP"}",
                    c.relays[i],
                    { c.relays[i] = !c.relays[i] },
                    Modifier.fillMaxWidth(),
                    height = 50.dp,
                )
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Manual faders

@Composable
private fun FaderScreen() {
    var selected by remember { mutableIntStateOf(0) }
    val faderFixtures = LIGHT_INDICES + RIG.indices.filter { RIG[it].kind == FixtureKind.RELAY }
    Row(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.width(220.dp).fillMaxHeight().padding(4.dp).background(PanelBg, RoundedCornerShape(12.dp)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(faderFixtures) { i ->
                val f = RIG[i]
                ToggleButton(
                    "${f.name}${if (f.hasOverrides) " •" else ""}",
                    selected == i,
                    { selected = i },
                    Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }
        }
        val f = RIG[selected]
        Panel("${f.name} – ${f.kind.label} (adresa ${f.address})", 1f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleButton("Vše automaticky", false, { for (i in f.overrides.indices) f.overrides[i] = -1 }, Modifier.width(170.dp))
                ToggleButton("Všechna světla automaticky", false, {
                    RIG.forEach { fx -> for (i in fx.overrides.indices) fx.overrides[i] = -1 }
                }, Modifier.width(240.dp))
            }
            Text(
                "Pohybem faderu převezmeš kanál ručně (A = vrátit na automatiku). Ruční hodnoty se ukládají i do presetů.",
                color = TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            f.kind.channels.forEachIndexed { i, name ->
                val v = f.overrides[i]
                val manual = v >= 0
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${i + 1}. $name",
                        fontSize = 13.sp,
                        color = if (manual) Amber else Color.White,
                        modifier = Modifier.width(180.dp),
                    )
                    Slider(
                        value = if (manual) v / 255f else 0f,
                        onValueChange = { f.overrides[i] = (it * 255).toInt() },
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = if (manual) Amber else Color.Gray, activeTrackColor = if (manual) Amber else Color.Gray),
                    )
                    Text(if (manual) "$v" else "auto", color = TextDim, fontSize = 13.sp, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                    ToggleButton("A", !manual, { f.overrides[i] = -1 }, Modifier.width(48.dp).padding(start = 6.dp), height = 36.dp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen() {
    val c = Controller
    var calIndex by remember { mutableIntStateOf(GROUP_MEMBERS.values.first().first()) }
    var wheelSlot by remember { mutableStateOf<Int?>(null) }
    Row(Modifier.fillMaxSize()) {
        Panel("Výstup a adresy", 1f) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Odesílat DMX", color = Color.White)
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = c.outputEnabled,
                    onCheckedChange = { c.outputEnabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Amber),
                )
            }
            OutlinedTextField(
                value = c.nodeIp,
                onValueChange = {
                    c.nodeIp = it.trim()
                    c.saveSettings()
                },
                label = { Text("IP adresa převodníku") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("255.255.255.255 = odeslat všem v síti (broadcast).", color = TextDim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            NumberField("Universe (0 = první)", c.universe) {
                c.universe = it.coerceIn(0, 32767)
                c.saveSettings()
            }
            SectionLabel("DMX adresy (stejné jako na displejích světel)")
            RIG.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(f.name, color = Color.White, fontSize = 13.sp, modifier = Modifier.width(100.dp))
                    NumberField("Adresa", f.address, Modifier.width(110.dp)) {
                        f.address = it.coerceIn(1, 512)
                        c.saveSettings()
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("až ${f.address + f.channelCount - 1}", color = TextDim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            ToggleButton("Obnovit výchozí adresy", false, { c.resetAddresses() }, Modifier.fillMaxWidth())
        }

        Panel("Kalibrace pozic", 1f) {
            val movers = RIG.indices.filter { RIG[it].hasPanTilt }
            movers.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { i ->
                        ToggleButton(RIG[i].shortName, calIndex == i, { calIndex = i }, Modifier.weight(1f), height = 40.dp)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            val f = RIG[calIndex]
            Text(f.name, color = Amber, fontWeight = FontWeight.Bold)
            Text("Pan (vodorovně): ${(f.panMin * 100).toInt()}–${(f.panMax * 100).toInt()} %", fontSize = 13.sp)
            RangeSlider(
                value = f.panMin..f.panMax,
                onValueChange = { r ->
                    f.panMin = r.start
                    f.panMax = r.endInclusive
                },
                onValueChangeFinished = { c.saveSettings() },
            )
            Text("Tilt (svisle): ${(f.tiltMin * 100).toInt()}–${(f.tiltMax * 100).toInt()} %", fontSize = 13.sp)
            RangeSlider(
                value = f.tiltMin..f.tiltMax,
                onValueChange = { r ->
                    f.tiltMin = r.start
                    f.tiltMax = r.endInclusive
                },
                onValueChangeFinished = { c.saveSettings() },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabeledCheckbox("Otočit pan", f.invertPan) {
                    f.invertPan = it
                    c.saveSettings()
                }
                Spacer(Modifier.width(12.dp))
                LabeledCheckbox("Otočit tilt", f.invertTilt) {
                    f.invertTilt = it
                    c.saveSettings()
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToggleButton(
                    if (c.identify == calIndex) "Zhasnout" else "Rozsvítit toto světlo",
                    c.identify == calIndex,
                    { c.identify = if (c.identify == calIndex) -1 else calIndex },
                    Modifier.weight(1f),
                )
                ToggleButton("Použít na celou skupinu", false, {
                    val g = f.group
                    if (g != null) {
                        GROUP_MEMBERS.getValue(g).forEach { j ->
                            val o = RIG[j]
                            o.panMin = f.panMin
                            o.panMax = f.panMax
                            o.tiltMin = f.tiltMin
                            o.tiltMax = f.tiltMax
                            o.invertPan = f.invertPan
                            o.invertTilt = f.invertTilt
                        }
                        c.saveSettings()
                    }
                }, Modifier.weight(1f))
            }
            Text(
                "Omez rozsah, aby hlavy nesvítily do publika. Hlavy zavěšené vzhůru nohama mají často otočený tilt.",
                color = TextDim,
                fontSize = 12.sp,
            )
        }

        Panel("Barevné kolo Thunderu", 0.8f) {
            Text(
                "Které barvě z palety odpovídá každý filtr v kole. Aplikace pak vybere nejbližší filtr. Ověř v záložce Fadery (kanál Barevné kolo).",
                color = TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pozice 0", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                Text("bílá (pevně)", color = TextDim, fontSize = 13.sp)
            }
            for (slot in 0 until c.wheelMap.size) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Text("Pozice ${slot + 1}", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                    PaletteSwatch(c.palette[c.wheelMap[slot]], null, { wheelSlot = slot }, { wheelSlot = slot }, size = 40.dp)
                }
            }
        }
    }

    wheelSlot?.let { slot ->
        PalettePickDialog("Barva na pozici ${slot + 1}", { wheelSlot = null }) { pick ->
            c.wheelMap[slot] = pick
            c.saveSettings()
            wheelSlot = null
        }
    }
}

@Composable
private fun NumberField(label: String, value: Int, modifier: Modifier = Modifier, onValue: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { s ->
            text = s.filter { it.isDigit() }.take(5)
            text.toIntOrNull()?.let(onValue)
        },
        label = { Text(label, fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
