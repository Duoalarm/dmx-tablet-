package cz.linka.lightdeck.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.linka.lightdeck.dmx.ColorFx
import cz.linka.lightdeck.dmx.Controller
import cz.linka.lightdeck.dmx.FixtureKind
import cz.linka.lightdeck.dmx.GOBO_NAMES
import cz.linka.lightdeck.dmx.Group
import cz.linka.lightdeck.dmx.GroupState
import cz.linka.lightdeck.dmx.MoveFx
import cz.linka.lightdeck.dmx.PALETTE
import cz.linka.lightdeck.dmx.RIG

private val TABS = listOf("Živě" to "💡", "Presety" to "★", "Speciály" to "🔥", "Test" to "🎚", "Nastavení" to "⚙")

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
                    Box(Modifier.weight(1f).fillMaxHeight().padding(4.dp)) {
                        when (tab) {
                            0 -> LiveScreen()
                            1 -> PresetScreen()
                            2 -> SpecialScreen()
                            3 -> TestScreen()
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
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF1A1A1A)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("LightDeck", color = Amber, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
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
        Spacer(Modifier.width(6.dp))
        Text(
            when {
                !c.outputEnabled -> "Výstup vypnutý"
                c.lastSendOk -> "Art-Net → ${c.nodeIp}"
                else -> "Chyba sítě"
            },
            color = TextDim,
            fontSize = 12.sp,
        )
        if (c.testFixture != null) {
            Spacer(Modifier.width(12.dp))
            Text("TEST AKTIVNÍ", color = DangerRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        Spacer(Modifier.weight(1f))
        Text("Master", color = Color.White, fontSize = 13.sp)
        Slider(
            value = c.master,
            onValueChange = { c.master = it },
            modifier = Modifier.width(240.dp),
            colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
        )
        Text("${(c.master * 100).toInt()} %", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(44.dp))
        Spacer(Modifier.width(8.dp))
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

// ---------------------------------------------------------------- Live

@Composable
private fun LiveScreen() {
    var group by remember { mutableStateOf(Group.SPOT) }
    var linkAll by remember { mutableStateOf(false) }
    val st = Controller.state(group)

    fun upd(f: (GroupState) -> GroupState) {
        if (linkAll) Group.entries.forEach { Controller.update(it, f) } else Controller.update(group, f)
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Group.entries.forEach { g ->
                ToggleButton(g.label, group == g, { group = g }, Modifier.width(150.dp))
            }
            ToggleButton("Upravovat vše", linkAll, { linkAll = !linkAll }, Modifier.width(150.dp))
            Spacer(Modifier.width(12.dp))
            Text("Skupina svítí", color = Color.White, fontSize = 13.sp)
            Switch(
                checked = st.on,
                onCheckedChange = { v -> upd { it.copy(on = v) } },
                colors = SwitchDefaults.colors(checkedTrackColor = Amber),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxSize()) {
            Panel("Barvy", 1f) {
                SectionLabel("Barva 1")
                SwatchRow(st.color) { i -> upd { it.copy(color = i) } }
                SectionLabel("Barva 2 (pro střídání)")
                SwatchRow(st.color2) { i -> upd { it.copy(color2 = i) } }
                SectionLabel("Barevný efekt")
                ChoiceGrid(ColorFx.entries, st.colorFx, { it.label }, { fx -> upd { it.copy(colorFx = fx) } })
                SectionLabel("Nastavení efektu")
                LabeledSlider("Rychlost", st.colorSpeed, { v -> upd { it.copy(colorSpeed = v) } })
                LabeledSlider("Fan", st.colorFan, { v -> upd { it.copy(colorFan = v) } })
                if (group == Group.SPOT) {
                    Text(
                        "Thunder má barevné kolo: barvy se zobrazí podle skutečných filtrů v kole.",
                        color = TextDim,
                        fontSize = 11.sp,
                    )
                }
            }
            Panel("Pohyb", 1f) {
                if (group == Group.PAR) {
                    Text("LED PARy se nepohybují.", color = TextDim)
                } else {
                    ChoiceGrid(MoveFx.entries, st.moveFx, { it.label }, { fx -> upd { it.copy(moveFx = fx) } })
                    SectionLabel("Nastavení pohybu")
                    LabeledSlider("Rychlost", st.moveSpeed, { v -> upd { it.copy(moveSpeed = v) } })
                    LabeledSlider("Velikost", st.moveSize, { v -> upd { it.copy(moveSize = v) } })
                    LabeledSlider("Fan", st.moveFan, { v -> upd { it.copy(moveFan = v) } })
                    SectionLabel("Střed pozice")
                    PositionPad(st.pan, st.tilt) { p, t -> upd { it.copy(pan = p, tilt = t) } }
                    Spacer(Modifier.height(6.dp))
                    ToggleButton("Na střed", false, { upd { it.copy(pan = 0.5f, tilt = 0.5f) } }, Modifier.fillMaxWidth())
                }
            }
            Panel("Paprsek", 0.85f) {
                LabeledSlider("Stmívání", st.dimmer, { v -> upd { it.copy(dimmer = v) } })
                LabeledSlider("Strobo", st.strobe, { v -> upd { it.copy(strobe = v) } }, if (st.strobe < 0.02f) "vyp" else null)
                if (group == Group.SPOT) {
                    SectionLabel("Gobo")
                    ChoiceGrid((0 until GOBO_NAMES.size).toList(), st.gobo, { GOBO_NAMES[it] }, { g -> upd { it.copy(gobo = g) } }, columns = 3)
                    Spacer(Modifier.height(8.dp))
                    ToggleButton("Hranol", st.prism, { upd { it.copy(prism = !it.prism) } }, Modifier.fillMaxWidth())
                    SectionLabel("Optika")
                    LabeledSlider("Frost", st.frost, { v -> upd { it.copy(frost = v) } })
                    LabeledSlider("Focus", st.focus, { v -> upd { it.copy(focus = v) } })
                    LabeledSlider("Zoom", st.zoom, { v -> upd { it.copy(zoom = v) } })
                }
            }
        }
    }
}

@Composable
private fun SwatchRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PALETTE.forEachIndexed { i, p ->
            Swatch(Color(p.display), selected == i, { onSelect(i) })
        }
    }
}

// ---------------------------------------------------------------- Presets

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetScreen() {
    val c = Controller
    var editing by remember { mutableStateOf<Int?>(null) }
    var info by remember { mutableStateOf("Ťukni na preset a scéna se zapne. Podrž prst na políčku a můžeš do něj uložit, co právě svítí.") }
    Column(Modifier.fillMaxSize().padding(4.dp)) {
        Text(info, color = TextDim, fontSize = 14.sp)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(Controller.PRESET_COUNT) { i ->
                val stored = c.presets[i] != null
                val active = c.lastPreset == i
                Box(
                    Modifier
                        .height(84.dp)
                        .background(
                            when {
                                active -> Amber
                                stored -> Color(0xFF4A3A10)
                                else -> ButtonOff
                            },
                            RoundedCornerShape(10.dp),
                        )
                        .combinedClickable(
                            onClick = {
                                if (stored) {
                                    c.recallPreset(i)
                                    info = "Zapnuto: ${c.presetNames[i] ?: "Preset ${i + 1}"}"
                                } else {
                                    info = "Preset ${i + 1} je prázdný. Podrž na něm prst a ulož do něj aktuální scénu."
                                }
                            },
                            onLongClick = { editing = i },
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${i + 1}",
                            color = if (active) Color.Black else if (stored) Color.White else TextDim,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                        )
                        c.presetNames[i]?.let { name ->
                            Text(
                                name,
                                color = if (active) Color.Black else Color.White,
                                fontSize = 12.sp,
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }

    editing?.let { i ->
        val stored = c.presets[i] != null
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Preset ${i + 1}" + (c.presetNames[i]?.let { " – $it" } ?: "")) },
            text = {
                Text(
                    if (stored) "Chceš do tohoto presetu uložit to, co teď svítí? Původní obsah se přepíše."
                    else "Uložit sem to, co teď svítí?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    c.storePreset(i)
                    info = "Uloženo do presetu ${i + 1}."
                    editing = null
                }) { Text("Uložit sem") }
            },
            dismissButton = {
                Row {
                    if (stored) {
                        TextButton(onClick = {
                            c.deletePreset(i)
                            info = "Preset ${i + 1} smazán."
                            editing = null
                        }) { Text("Smazat", color = DangerRed) }
                    }
                    TextButton(onClick = { editing = null }) { Text("Zrušit") }
                }
            },
        )
    }
}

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

// ---------------------------------------------------------------- Channel test

@Composable
private fun TestScreen() {
    val c = Controller
    var selected by remember { mutableIntStateOf(0) }
    Row(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.width(240.dp).fillMaxHeight().padding(4.dp).background(PanelBg, RoundedCornerShape(12.dp)).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(RIG) { i, f ->
                ToggleButton(
                    "${f.name}  (adr. ${f.address})",
                    selected == i,
                    {
                        selected = i
                        if (c.testFixture != null) c.startTest(i)
                    },
                    Modifier.fillMaxWidth(),
                    height = 44.dp,
                )
            }
        }
        val f = RIG[selected]
        val testing = c.testFixture == selected
        Panel("${f.name} – ${f.kind.label}", 1f) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ToggleButton(
                    if (testing) "Ukončit test" else "Spustit test",
                    testing,
                    { if (testing) c.stopTest() else c.startTest(selected) },
                    Modifier.width(180.dp),
                    selectedColor = DangerRed,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Při testu jdou na toto zařízení přímo hodnoty z faderů. Pohni faderem a sleduj, co světlo dělá.",
                    color = TextDim,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            f.kind.channels.forEachIndexed { i, name ->
                val v = c.testValues[i]
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "${i + 1}. $name",
                        fontSize = 13.sp,
                        color = Color.White,
                        modifier = Modifier.width(190.dp),
                    )
                    Slider(
                        value = v / 255f,
                        onValueChange = { c.testValues[i] = (it * 255).toInt() },
                        enabled = testing,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
                    )
                    Text("$v", color = TextDim, fontSize = 13.sp, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Settings

@Composable
private fun SettingsScreen() {
    val c = Controller
    Row(Modifier.fillMaxSize()) {
        Panel("Výstup Art-Net", 1f) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Odesílat DMX", color = Color.White)
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = c.outputEnabled,
                    onCheckedChange = { c.outputEnabled = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Amber),
                )
            }
            Spacer(Modifier.height(8.dp))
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
            Text(
                "255.255.255.255 = odeslat všem v síti (broadcast). Funguje s většinou převodníků. " +
                    "Pokud znáš IP převodníku, zadej ji.",
                color = TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(8.dp))
            NumberField("Universe (0 = první)", c.universe) {
                c.universe = it.coerceIn(0, 32767)
                c.saveSettings()
            }
        }
        Panel("DMX adresy zařízení", 1.3f) {
            Text(
                "Nastav stejné startovní adresy, jaké mají světla v menu na displeji.",
                color = TextDim,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(6.dp))
            RIG.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(f.name, color = Color.White, modifier = Modifier.width(130.dp))
                    Text("${f.channelCount} k.", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(48.dp))
                    NumberField("Adresa", f.address, Modifier.width(130.dp)) {
                        f.address = it.coerceIn(1, 512)
                        c.saveSettings()
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("až ${f.address + f.channelCount - 1}", color = TextDim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            ToggleButton("Obnovit výchozí adresy", false, { c.resetAddresses() }, Modifier.fillMaxWidth())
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
