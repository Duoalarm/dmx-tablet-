package cz.linka.lightdeck.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.linka.lightdeck.dmx.ColorFx
import cz.linka.lightdeck.dmx.Controller
import cz.linka.lightdeck.dmx.Engine
import cz.linka.lightdeck.dmx.FixtureKind
import cz.linka.lightdeck.dmx.Group
import cz.linka.lightdeck.dmx.LIGHT_INDICES
import cz.linka.lightdeck.dmx.MAX_FX_COLORS
import cz.linka.lightdeck.dmx.MoveFx
import cz.linka.lightdeck.dmx.RIG
import cz.linka.lightdeck.dmx.ROT_GOBO_NAMES
import cz.linka.lightdeck.dmx.STATIC_GOBO_NAMES
import cz.linka.lightdeck.dmx.SyncMode

@Composable
fun LiveScreen() {
    Column(Modifier.fillMaxSize()) {
        SelectionStrip()
        Row(Modifier.weight(1f).fillMaxWidth()) {
            MovePanel()
            CenterPanel()
            ColorPanel()
        }
        PresetBar()
    }
}

// ---------------------------------------------------------------- selection

@Composable
private fun SelectionStrip() {
    val c = Controller
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Group.entries.forEach { g ->
            val members = cz.linka.lightdeck.dmx.GROUP_MEMBERS.getValue(g)
            val all = members.all { it in c.selected } && c.selected.size == members.size
            ToggleButton(g.label, all, { c.selectGroup(g) }, Modifier.width(112.dp), height = 44.dp)
        }
        ToggleButton("Vše", c.selected.size == LIGHT_INDICES.size, { c.selectAll() }, Modifier.width(70.dp), height = 44.dp)
        Spacer(Modifier.width(8.dp))
        LIGHT_INDICES.forEach { i ->
            val f = RIG[i]
            ToggleButton(
                f.shortName + if (f.hasOverrides) "•" else "",
                i in c.selected,
                { c.toggleSelect(i) },
                Modifier.width(52.dp),
                height = 44.dp,
            )
        }
    }
}

private fun selectionHasPanTilt() = Controller.selected.any { RIG[it].hasPanTilt }
private fun selectionHasThunder() = Controller.selected.any { RIG[it].kind == FixtureKind.THUNDER }

private fun speedText(v: Float): String =
    if (Controller.syncMode == SyncMode.BPM) "${Engine.divisionLabel(v)} d." else "${(v * 100).toInt()} %"

// ---------------------------------------------------------------- move

@Composable
private fun androidx.compose.foundation.layout.RowScope.MovePanel() {
    val c = Controller
    val st = c.shown()
    Panel("Pohyb", 1f) {
        if (c.selected.isEmpty()) {
            Text("Vyber nahoře světla.", color = TextDim)
            return@Panel
        }
        if (!selectionHasPanTilt()) {
            Text("Vybraná světla se nepohybují.", color = TextDim)
            return@Panel
        }
        ChoiceGrid(MoveFx.entries, st.moveFx, { it.label }, { fx -> c.edit { it.copy(moveFx = fx) } })
        Spacer(Modifier.height(8.dp))
        ParamSlider(
            params = listOf("Fáze", "Velikost", "Rychlost"),
            values = listOf(st.mPhase, st.mSize, st.mSpeed),
            onChange = { i, v ->
                c.edit {
                    when (i) {
                        0 -> it.copy(mPhase = v)
                        1 -> it.copy(mSize = v)
                        else -> it.copy(mSpeed = v)
                    }
                }
            },
            valueText = { i, v -> if (i == 2) speedText(v) else "${(v * 100).toInt()} %" },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Vějíř (fan)", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(80.dp))
            Switch(
                checked = st.fanOn,
                onCheckedChange = { on -> c.edit { it.copy(fanOn = on) } },
                colors = SwitchDefaults.colors(checkedTrackColor = Amber),
            )
            Slider(
                value = st.fan,
                onValueChange = { v -> c.edit { it.copy(fan = v, fanOn = true) } },
                valueRange = -1f..1f,
                enabled = st.fanOn,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
            )
            Text("${(st.fan * 100).toInt()} %", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
        }
        SectionLabel("Střed pohybu")
        PositionPad(st.pan, st.tilt) { p, t -> c.edit { it.copy(pan = p, tilt = t) } }
        Spacer(Modifier.height(6.dp))
        ToggleButton("Na střed", false, { c.edit { it.copy(pan = 0.5f, tilt = 0.5f) } }, Modifier.fillMaxWidth(), height = 40.dp)
    }
}

// ---------------------------------------------------------------- center

@Composable
private fun androidx.compose.foundation.layout.RowScope.CenterPanel() {
    val c = Controller
    val st = c.shown()
    var goboDialog by remember { mutableStateOf(false) }
    Panel("Efekty", 0.85f) {
        Text("Podrž = zapnuto, dvojklik = zamknout", color = TextDim, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FlashButton("Mlha", c.smokeHeld, c.smokeLatched, { c.smokeHeld = it }, { c.smokeLatched = !c.smokeLatched }, Modifier.weight(1f), Color(0xFF90A4AE))
            FlashButton("WOW!", c.wowHeld, c.wowLatched, { c.wowHeld = it }, { c.wowLatched = !c.wowLatched }, Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FlashButton("Blinder", c.blinderHeld, c.blinderLatched, { c.blinderHeld = it }, { c.blinderLatched = !c.blinderLatched }, Modifier.weight(1f), Color.White)
            FlashButton("Freeze", c.freezeHeld, c.freezeLatched, { c.freezeHeld = it }, { c.freezeLatched = !c.freezeLatched }, Modifier.weight(1f), Color(0xFF4FC3F7))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            FlashButton("Strobo", c.strobeHeld, c.strobeLatched, { c.strobeHeld = it }, { c.strobeLatched = !c.strobeLatched }, Modifier.width(110.dp))
            Slider(
                value = c.strobeSpeed,
                onValueChange = { c.strobeSpeed = it },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
            )
        }

        if (c.selected.isNotEmpty()) {
            SectionLabel("Vybraná světla")
            LabeledSlider("Stmívání", st.dimmer, { v -> c.edit { it.copy(dimmer = v) } })
            LabeledSlider("Strobo", st.strobe, { v -> c.edit { it.copy(strobe = v) } }, if (st.strobe < 0.02f) "vyp" else null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Svítí", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(92.dp))
                Switch(
                    checked = st.on,
                    onCheckedChange = { on -> c.edit { it.copy(on = on) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Amber),
                )
            }
            if (selectionHasThunder()) {
                SectionLabel("Thunder")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ToggleButton(
                        "Gobo: ${STATIC_GOBO_NAMES[st.gobo]} / ${ROT_GOBO_NAMES[st.rotGobo]}",
                        st.gobo != 0 || st.rotGobo != 0,
                        { goboDialog = true },
                        Modifier.weight(1f),
                    )
                    ToggleButton("Hranol", st.prism, { c.edit { it.copy(prism = !it.prism) } }, Modifier.width(90.dp))
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rotace gobo", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(92.dp))
                    Slider(
                        value = st.goboRot,
                        onValueChange = { v -> c.edit { it.copy(goboRot = if (kotlin.math.abs(v) < 0.05f) 0f else v) } },
                        valueRange = -1f..1f,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
                    )
                    Text(if (st.goboRot == 0f) "stop" else "${(st.goboRot * 100).toInt()} %", color = TextDim, fontSize = 12.sp, modifier = Modifier.width(44.dp))
                }
                LabeledSlider("Zoom", st.zoom, { v -> c.edit { it.copy(zoom = v) } })
                LabeledSlider("Focus", st.focus, { v -> c.edit { it.copy(focus = v) } })
                LabeledSlider("Frost", st.frost, { v -> c.edit { it.copy(frost = v) } })
            }
        }

        SectionLabel("Skupiny (sub dimmery)")
        Group.entries.forEach { g ->
            val gi = g.ordinal
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(g.label, color = Color.White, fontSize = 12.sp, modifier = Modifier.width(70.dp))
                Slider(
                    value = c.subDim[gi],
                    onValueChange = { c.subDim[gi] = it },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = Amber, activeTrackColor = Amber),
                )
                HoldButton("Flash", true, Amber, { c.subFlash[gi] = it }, Modifier.width(60.dp).height(40.dp))
                ToggleButton("Solo", c.solo[gi], { c.solo[gi] = !c.solo[gi] }, Modifier.width(62.dp), height = 40.dp)
            }
        }
    }

    if (goboDialog) {
        AlertDialog(
            onDismissRequest = { goboDialog = false },
            title = { Text("Gobo – Thunder") },
            text = {
                Column {
                    Text("Statické gobo kolo", color = TextDim, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    ChoiceGrid((0 until STATIC_GOBO_NAMES.size).toList(), st.gobo, { STATIC_GOBO_NAMES[it] }, { g -> c.edit { it.copy(gobo = g) } }, columns = 5)
                    Spacer(Modifier.height(10.dp))
                    Text("Rotační gobo kolo (otáčí se posuvníkem Rotace gobo)", color = TextDim, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    ChoiceGrid((0 until ROT_GOBO_NAMES.size).toList(), st.rotGobo, { ROT_GOBO_NAMES[it] }, { g -> c.edit { it.copy(rotGobo = g) } }, columns = 4)
                }
            },
            confirmButton = { TextButton(onClick = { goboDialog = false }) { Text("Hotovo") } },
        )
    }
}

// ---------------------------------------------------------------- colours

@Composable
private fun androidx.compose.foundation.layout.RowScope.ColorPanel() {
    val c = Controller
    val st = c.shown()
    var editColor by remember { mutableStateOf<Int?>(null) }
    Panel("Barvy", 1.1f) {
        if (c.selected.isEmpty()) {
            Text("Vyber nahoře světla.", color = TextDim)
            return@Panel
        }
        ChoiceGrid(ColorFx.entries, st.colorFx, { it.label }, { fx -> c.edit { it.copy(colorFx = fx) } })
        Spacer(Modifier.height(8.dp))
        ParamSlider(
            params = listOf("Fáze", "Velikost", "Prolínání", "Rychlost"),
            values = listOf(st.cPhase, st.cSize, st.cFade, st.cSpeed),
            onChange = { i, v ->
                c.edit {
                    when (i) {
                        0 -> it.copy(cPhase = v)
                        1 -> it.copy(cSize = v)
                        2 -> it.copy(cFade = v)
                        else -> it.copy(cSpeed = v)
                    }
                }
            },
            valueText = { i, v -> if (i == 3) speedText(v) else "${(v * 100).toInt()} %" },
        )
        SectionLabel("Ťukni = přidat/odebrat (max $MAX_FX_COLORS), podrž = upravit barvu")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            c.palette.indices.chunked(5).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { i ->
                        val pos = st.colors.indexOf(i)
                        PaletteSwatch(
                            c.palette[i],
                            if (pos >= 0) pos + 1 else null,
                            {
                                c.edit { s ->
                                    val list = s.colors.toMutableList()
                                    if (i in list) {
                                        if (list.size > 1) list.remove(i)
                                    } else {
                                        if (list.size >= MAX_FX_COLORS) list.removeAt(0)
                                        list.add(i)
                                    }
                                    s.copy(colors = list)
                                }
                            },
                            { editColor = i },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        ToggleButton("Jen jedna barva", false, {
            c.edit { it.copy(colors = listOf(it.colors.lastOrNull() ?: 0), colorFx = ColorFx.STATIC) }
        }, Modifier.fillMaxWidth(), height = 40.dp)
    }

    editColor?.let { i ->
        ColorPickerDialog(
            initial = c.palette[i],
            onDismiss = { editColor = null },
            onConfirm = {
                c.palette[i] = it
                c.saveSettings()
                editColor = null
            },
        )
    }
}

// ---------------------------------------------------------------- presets

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetBar() {
    val c = Controller
    var dialogSlot by remember { mutableStateOf<Int?>(null) }
    var renameBank by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF181818)).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ToggleButton("◀", false, { c.bank = (c.bank + Controller.BANKS - 1) % Controller.BANKS }, Modifier.width(44.dp), height = 60.dp)
        Box(
            Modifier
                .width(84.dp)
                .height(60.dp)
                .background(Color(0xFF2A2A2A), RoundedCornerShape(10.dp))
                .combinedClickable(onClick = {}, onLongClick = { renameBank = true }),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Banka", color = TextDim, fontSize = 10.sp)
                Text(c.bankNames[c.bank], color = Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        }
        ToggleButton("▶", false, { c.bank = (c.bank + 1) % Controller.BANKS }, Modifier.width(44.dp), height = 60.dp)
        for (s in 0 until Controller.SLOTS_PER_BANK) {
            val slot = c.bank * Controller.SLOTS_PER_BANK + s
            val stored = c.presets[slot] != null
            val active = c.lastPreset == slot
            val bg = when {
                active && c.modified -> Color(0xFF9E7A2A)
                active -> Amber
                stored -> Color(0xFF4A3A10)
                else -> ButtonOff
            }
            Box(
                Modifier
                    .weight(1f)
                    .height(60.dp)
                    .background(bg, RoundedCornerShape(10.dp))
                    .combinedClickable(
                        onClick = { if (stored) c.recallPreset(slot) else dialogSlot = slot },
                        onLongClick = { dialogSlot = slot },
                    )
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    c.presetNames[slot] ?: "${s + 1}",
                    color = if (active) Color.Black else if (stored) Color.White else TextDim,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
        ToggleButton("Auto", c.autoPresets, { c.autoPresets = !c.autoPresets }, Modifier.width(64.dp), height = 60.dp)
    }

    dialogSlot?.let { slot -> PresetDialog(slot) { dialogSlot = null } }
    if (renameBank) {
        TextInputDialog("Název banky", c.bankNames[c.bank], { renameBank = false }) {
            if (it.isNotBlank()) c.renameBank(c.bank, it)
            renameBank = false
        }
    }
}

@Composable
private fun PresetDialog(slot: Int, onClose: () -> Unit) {
    val c = Controller
    val stored = c.presets[slot] != null
    var name by remember { mutableStateOf(c.presetNames[slot] ?: "") }
    var withDimmers by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Preset ${slot % Controller.SLOTS_PER_BANK + 1} – banka ${c.bankNames[slot / Controller.SLOTS_PER_BANK]}") },
        text = {
            Column {
                Text(
                    if (stored) "Uložit sem to, co právě svítí? Původní obsah se přepíše." else "Uložit sem to, co právě svítí?",
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it.take(24) }, label = { Text("Název") }, singleLine = true)
                LabeledCheckbox("Uložit i stmívání (master a skupiny)", withDimmers) { withDimmers = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                c.storePreset(slot, name, withDimmers)
                onClose()
            }) { Text("Uložit") }
        },
        dismissButton = {
            Row {
                if (stored) {
                    TextButton(onClick = {
                        c.renamePreset(slot, name.ifBlank { "Preset ${slot % Controller.SLOTS_PER_BANK + 1}" })
                        onClose()
                    }) { Text("Jen přejmenovat") }
                    TextButton(onClick = {
                        c.deletePreset(slot)
                        onClose()
                    }) { Text("Smazat", color = DangerRed) }
                }
                TextButton(onClick = onClose) { Text("Zrušit") }
            }
        },
    )
}
