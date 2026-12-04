@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.buffup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.ui.components.barBackground
import com.buffup.app.ui.components.gameBackground
import com.buffup.app.game.GameSave
import com.buffup.app.game.Gym
import com.buffup.app.game.Gym.lastSets
import com.buffup.app.game.Gym.recentLifts
import com.buffup.app.game.Lift
import com.buffup.app.game.LiftKind
import com.buffup.app.game.LiftSet
import com.buffup.app.game.LogEntry
import com.buffup.app.game.LogSummary
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.DialogPanel
import com.buffup.app.ui.components.DialogTitle
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.body
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel

/**
 * Logs a workout the camera can't count: a gym session or anything done away from the phone.
 * Each lift starts with the sets logged for it last time, so a repeat session is a few taps.
 */
@Composable
fun LogWorkoutScreen(save: GameSave, onClose: () -> Unit, onSave: (List<LogEntry>) -> LogSummary?) {
    val entries = remember { mutableStateListOf<LogEntry>() }
    var picking by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<LogSummary?>(null) }
    var leaving by remember { mutableStateOf(false) }
    val kg = save.useKg
    val total = entries.sumOf { Gym.effort(it).toDouble() }.toFloat()

    BackHandler { if (entries.isEmpty()) onClose() else leaving = true }

    Column(Modifier.fillMaxSize().gameBackground()) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton("ic_back", "Back", { if (entries.isEmpty()) onClose() else leaving = true }, Modifier.size(44.dp))
            Label("LOG WORKOUT", pixel(22.sp), Modifier.weight(1f).padding(start = 4.dp), maxLines = 1)
            Label("${setsText(total)} SETS", pixel(18.sp, if (total > 0) Palette.Lime else Palette.TextDim), maxLines = 1)
            Spacer(Modifier.width(8.dp))
        }

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (entries.isEmpty()) {
                Panel(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Sprite("ic_dumbbell", Modifier.align(Alignment.CenterHorizontally).size(44.dp), tint = Palette.Lime)
                    Spacer(Modifier.height(8.dp))
                    Label("WHAT DID YOU TRAIN?", pixel(19.sp), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1)
                    BodyText(
                        "Gym lifts, runs, planks: every working set counts toward today's goal, levels your hero and hits the raid boss.",
                        Modifier.fillMaxWidth().padding(top = 4.dp), align = TextAlign.Center, size = 13,
                    )
                }
                val recent = save.recentLifts().take(6)
                if (recent.isNotEmpty()) {
                    SectionTitle("Repeat a recent lift")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { lift -> LiftChip(lift) { entries += freshEntry(save, lift) } }
                    }
                }
            }
            entries.forEachIndexed { i, entry ->
                EntryCard(
                    entry, kg, save,
                    onChange = { entries[i] = it },
                    onRemove = { entries.removeAt(i) },
                )
            }
            PixelButton(
                "ADD EXERCISE", { picking = true }, Modifier.fillMaxWidth(),
                color = Palette.PanelHi, icon = "ic_add", height = 48.dp, fontSize = 17,
            )
            Spacer(Modifier.height(8.dp))
        }

        Box(Modifier.fillMaxWidth().barBackground().windowInsetsPadding(WindowInsets.navigationBars).padding(14.dp)) {
            PixelButton(
                if (total > 0) "FINISH  +${(total * Gym.XP_PER_SET).toInt()} XP" else "FINISH",
                { summary = onSave(entries.toList()) },
                Modifier.fillMaxWidth(), enabled = total > 0, icon = "ic_check", height = 54.dp,
            )
        }
    }

    if (picking) LiftPicker(save, onDismiss = { picking = false }) { lift ->
        picking = false
        entries += freshEntry(save, lift)
    }
    if (leaving) {
        Dialog(onDismissRequest = { leaving = false }) {
            DialogPanel {
                DialogTitle("DISCARD WORKOUT?") { leaving = false }
                BodyText("Nothing is saved until you press Finish.", Modifier.fillMaxWidth().padding(vertical = 8.dp), align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("KEEP", { leaving = false }, Modifier.weight(1f), color = Palette.PanelHi, height = 46.dp, fontSize = 16)
                    PixelButton("DISCARD", onClose, Modifier.weight(1f), color = Palette.Red, height = 46.dp, fontSize = 16)
                }
            }
        }
    }
    summary?.let { LogSummaryDialog(it) { summary = null; onClose() } }
}

/** A lift with the sets logged for it last time, or one sensible starting set. */
private fun freshEntry(save: GameSave, lift: Lift): LogEntry {
    val last = save.lastSets(lift)
    val start = when (lift.kind) {
        LiftKind.WEIGHT -> LiftSet(reps = 8, weight = 45f)
        LiftKind.BODYWEIGHT -> LiftSet(reps = 10)
        LiftKind.TIME -> LiftSet(seconds = 60)
        LiftKind.CARDIO -> LiftSet(seconds = 20 * 60)
    }
    return LogEntry(lift, last ?: listOf(start, start, start).take(if (lift.kind == LiftKind.CARDIO) 1 else 3))
}

@Composable
private fun LiftChip(lift: Lift, onClick: () -> Unit) {
    Row(
        Modifier.pixelBox(Palette.PanelHi).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(lift.stat.color))
        Spacer(Modifier.width(8.dp))
        Label(lift.label, body(14.sp, Palette.Text, bold = true), maxLines = 1)
    }
}

@Composable
private fun EntryCard(entry: LogEntry, kg: Boolean, save: GameSave, onChange: (LogEntry) -> Unit, onRemove: () -> Unit) {
    val lift = entry.lift
    Panel(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(lift.label.uppercase(), pixel(18.sp), maxLines = 1)
                val best = save.bests[lift]
                val hint = when {
                    best == null -> "First time: this sets your record."
                    lift.kind == LiftKind.WEIGHT -> "Best ${Gym.weightText(best.weight, kg)} ${Gym.unit(kg)} · est. 1RM ${Gym.weightText(best.oneRm.toInt().toFloat(), kg)}"
                    lift.kind == LiftKind.BODYWEIGHT -> "Best ${best.reps} reps"
                    lift.kind == LiftKind.TIME -> "Best ${Gym.duration(best.seconds)}"
                    else -> "Best ${Gym.duration(best.seconds)}"
                }
                Label(hint, body(12.sp), maxLines = 1)
            }
            Tag(lift.stat.stat, lift.stat.color)
            IconButton("ic_delete", "Remove ${lift.label}", onRemove, Modifier.size(40.dp), tint = Palette.TextDim)
        }
        Spacer(Modifier.height(8.dp))
        entry.sets.forEachIndexed { i, set ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Label("${i + 1}", pixel(16.sp, Palette.TextDim), Modifier.width(18.dp), align = TextAlign.Center, maxLines = 1)
                SetFields(lift, set, kg, Modifier.weight(1f)) { changed ->
                    onChange(entry.copy(sets = entry.sets.toMutableList().also { it[i] = changed }))
                }
                IconButton(
                    "ic_close", "Remove set ${i + 1}",
                    { if (entry.sets.size > 1) onChange(entry.copy(sets = entry.sets.filterIndexed { j, _ -> j != i })) else onRemove() },
                    Modifier.size(34.dp), tint = Palette.TextDim,
                )
            }
        }
        if (entry.sets.size < Gym.MAX_SETS) {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).pixelBox(Palette.Inset, bevel = false)
                    .clickable(role = Role.Button) { onChange(entry.copy(sets = entry.sets + entry.sets.last())) }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Sprite("ic_add", Modifier.size(18.dp), tint = Palette.Lime)
                Spacer(Modifier.width(6.dp))
                Label("ADD SET", body(13.sp, Palette.Lime, bold = true), maxLines = 1)
            }
        }
    }
}

/** The inputs one set needs: weight and reps, reps alone, a hold time, or a duration and distance. */
@Composable
private fun SetFields(lift: Lift, set: LiftSet, kg: Boolean, modifier: Modifier, onChange: (LiftSet) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        when (lift.kind) {
            LiftKind.WEIGHT -> {
                val shown = if (kg) set.weight * Gym.KG_PER_LB else set.weight
                NumberField(
                    shown, { v -> onChange(set.copy(weight = if (kg) v / Gym.KG_PER_LB else v)) },
                    step = if (kg) 2.5f else 5f, unit = Gym.unit(kg), decimals = true, modifier = Modifier.weight(1.15f),
                )
                NumberField(set.reps.toFloat(), { onChange(set.copy(reps = it.toInt())) }, 1f, "reps", false, Modifier.weight(1f))
            }
            LiftKind.BODYWEIGHT ->
                NumberField(set.reps.toFloat(), { onChange(set.copy(reps = it.toInt())) }, 1f, "reps", false, Modifier.weight(1f))
            LiftKind.TIME ->
                NumberField(set.seconds.toFloat(), { onChange(set.copy(seconds = it.toInt())) }, 15f, "seconds", false, Modifier.weight(1f))
            LiftKind.CARDIO -> {
                NumberField((set.seconds / 60).toFloat(), { onChange(set.copy(seconds = it.toInt() * 60)) }, 1f, "minutes", false, Modifier.weight(1f))
                NumberField(set.distance, { onChange(set.copy(distance = it)) }, 0.5f, if (kg) "km" else "mi", true, Modifier.weight(1f))
            }
        }
    }
}

private fun numberText(v: Float): String = when {
    v <= 0f -> "0"
    v % 1f == 0f -> "${v.toInt()}"
    else -> "%.1f".format(v)
}

/** A number the thumb can nudge with minus and plus, or type straight in. */
@Composable
private fun NumberField(
    value: Float,
    onChange: (Float) -> Unit,
    step: Float,
    unit: String,
    decimals: Boolean,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf(numberText(value)) }
    // A nudge from the buttons changes the value; typing changes the text first and keeps it.
    LaunchedEffect(value) { if ((text.toFloatOrNull() ?: 0f) != value) text = numberText(value) }
    Row(
        modifier.height(50.dp).pixelBox(Palette.Inset, bevel = false),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 34.dp, height = 50.dp).clickable(role = Role.Button) { onChange((value - step).coerceAtLeast(0f)) }
                .semantics { contentDescription = "Less $unit" },
            Alignment.Center,
        ) { Sprite("ic_remove", Modifier.size(16.dp), tint = Palette.TextDim) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicTextField(
                text,
                { t ->
                    var clean = t.filter { it.isDigit() || (decimals && it == '.') }.take(6)
                    if (clean.count { it == '.' } > 1) clean = clean.substringBeforeLast('.')
                    text = clean
                    onChange(clean.toFloatOrNull() ?: 0f)
                },
                Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = pixel(20.sp).copy(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
                cursorBrush = SolidColor(Palette.Lime),
            )
            Label(unit.uppercase(), body(9.sp, Palette.TextDim, bold = true), maxLines = 1)
        }
        Box(
            Modifier.size(width = 34.dp, height = 50.dp).clickable(role = Role.Button) { onChange(value + step) }
                .semantics { contentDescription = "More $unit" },
            Alignment.Center,
        ) { Sprite("ic_add", Modifier.size(16.dp), tint = Palette.Lime) }
    }
}

/** Every lift, grouped as a gym splits its day, with the ones this hero logs most at the top. */
@Composable
private fun LiftPicker(save: GameSave, onDismiss: () -> Unit, onPick: (Lift) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel {
            DialogTitle("ADD EXERCISE", onDismiss)
            val recent = save.recentLifts().take(6)
            if (recent.isNotEmpty()) {
                SectionTitle("Recent", Modifier.padding(top = 10.dp))
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recent.forEach { LiftChip(it) { onPick(it) } }
                }
            }
            Lift.entries.groupBy { it.group }.forEach { (group, lifts) ->
                SectionTitle(group, Modifier.padding(top = 12.dp))
                FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lifts.forEach { LiftChip(it) { onPick(it) } }
                }
            }
        }
    }
}

/** What the workout earned, with any records called out first since those feel best. */
@Composable
fun LogSummaryDialog(summary: LogSummary, onDone: () -> Unit) {
    Dialog(onDismissRequest = onDone) {
        DialogPanel(
            border = if (summary.records.isNotEmpty()) Palette.Gold else Palette.Lime,
            footer = { PixelButton("NICE", onDone, Modifier.fillMaxWidth(), height = 50.dp) },
        ) {
            Label("WORKOUT LOGGED", pixel(24.sp, Palette.Lime), Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 1)
            BodyText("${setsText(summary.sets)} sets counted.", Modifier.fillMaxWidth(), align = TextAlign.Center)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Reward("ic_star", "+${summary.xpGained} XP", Palette.Lime, Modifier.weight(1f))
                Reward("ic_coin", "+${summary.goldGained}", Palette.Gold, Modifier.weight(1f))
            }
            if (summary.levelAfter > summary.levelBefore) {
                Label("LEVEL ${summary.levelAfter}!", pixel(20.sp, Palette.Title), Modifier.fillMaxWidth().padding(top = 12.dp), align = TextAlign.Center, maxLines = 1)
            }
            if (summary.records.isNotEmpty()) {
                SectionTitle("New records", Modifier.padding(top = 12.dp))
                summary.records.forEach { (lift, what) ->
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_trophy", Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Label(lift.label, body(13.sp, Palette.Text, bold = true), maxLines = 1)
                            Label(what, body(12.sp, Palette.Gold, bold = true), maxLines = 1)
                        }
                    }
                }
            }
            summary.statLevelUps.forEach { (stat, level) ->
                BodyText("${stat.stat} is now level $level.", Modifier.fillMaxWidth().padding(top = 8.dp), color = stat.color, align = TextAlign.Center)
            }
            val line = when {
                summary.goalMet -> "Today's goal is done. Your loot is waiting on Home."
                summary.streakExtended && summary.streak > 1 -> "${summary.streak}-day streak."
                summary.streakExtended -> "Streak started. Come back tomorrow."
                else -> null
            }
            line?.let { BodyText(it, Modifier.fillMaxWidth().padding(top = 12.dp), color = Palette.Text, align = TextAlign.Center) }
        }
    }
}

@Composable
private fun Reward(icon: String, text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Row(modifier.pixelBox(Palette.Inset, bevel = false).padding(10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Sprite(icon, Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Label(text, pixel(20.sp, color), maxLines = 1)
    }
}
