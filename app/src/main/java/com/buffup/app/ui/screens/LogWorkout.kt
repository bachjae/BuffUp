@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.buffup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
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
import com.buffup.app.game.CustomLift
import com.buffup.app.game.Exercise
import com.buffup.app.game.Gym.best
import com.buffup.app.game.Gym.lastSets
import com.buffup.app.game.Gym.recentMoves
import com.buffup.app.game.WorkoutLog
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
 * Each move starts with the sets logged for it last time, so a repeat session is a few taps.
 * The session is kept in the save as it is built, so leaving the screen or the app loses
 * nothing: it opens again where it was left. Ticking a set starts the rest timer.
 */
@Composable
fun LogWorkoutScreen(
    save: GameSave,
    onClose: () -> Unit,
    onSave: (List<LogEntry>) -> LogSummary?,
    onDraft: (List<LogEntry>?) -> Unit = {},
    onAddCustom: (CustomLift) -> Unit = {},
    onRest: (Int) -> Unit = {},
    onEditWorkout: (Int, List<LogEntry>) -> Unit = { _, _ -> },
) {
    val entries = remember { mutableStateListOf<LogEntry>().apply { save.draftLog?.let { addAll(it) } } }
    var picking by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<LogSummary?>(null) }
    var discarding by remember { mutableStateOf(false) }
    var askUnticked by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Int?>(null) }
    // The rest timer: seconds left, or 0 when it isn't running.
    var restLeft by remember { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    val kg = save.useKg
    val total = entries.sumOf { Gym.effort(it).toDouble() }.toFloat()

    // Keep the session in the save as it changes.
    LaunchedEffect(Unit) {
        snapshotFlow { entries.toList() }.collect { if (summary == null) onDraft(it.ifEmpty { null }) }
    }
    LaunchedEffect(restLeft > 0) {
        while (restLeft > 0) {
            delay(1000)
            restLeft -= 1
            if (restLeft == 0) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun finish(onlyTicked: Boolean) {
        val chosen = if (onlyTicked) entries.map { e -> e.copy(sets = e.sets.filter { it.done }) } else entries.toList()
        summary = onSave(chosen)
    }

    BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().gameBackground()) {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton("ic_back", "Back", onClose, Modifier.size(44.dp))
                Label("LOG WORKOUT", pixel(22.sp), Modifier.weight(1f).padding(start = 4.dp), maxLines = 1)
                Label("${setsText(total)} SETS", pixel(18.sp, if (total > 0) Palette.Lime else Palette.TextDim), maxLines = 1)
                if (entries.isNotEmpty()) {
                    Spacer(Modifier.width(4.dp))
                    IconButton("ic_delete", "Discard workout", { discarding = true }, Modifier.size(40.dp), tint = Palette.TextDim)
                }
                Spacer(Modifier.width(4.dp))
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
                    val recent = save.recentMoves().take(6)
                    if (recent.isNotEmpty()) {
                        SectionTitle("Repeat a recent move")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recent.forEach { move -> MoveChip(move.label, move.stat) { entries += freshEntry(save, move.lift, move.custom) } }
                        }
                    }
                }
                entries.forEachIndexed { i, entry ->
                    EntryCard(
                        entry, kg, save,
                        onChange = { entries[i] = it },
                        onRemove = { entries.removeAt(i) },
                        onTicked = { restLeft = save.restSeconds },
                    )
                }
                PixelButton(
                    "ADD EXERCISE", { picking = true }, Modifier.fillMaxWidth(),
                    color = Palette.PanelHi, icon = "ic_add", height = 48.dp, fontSize = 17,
                )
                if (entries.isEmpty() && save.workouts.isNotEmpty()) {
                    SectionTitle("Past workouts")
                    save.workouts.take(PAST_SHOWN).forEachIndexed { i, w -> PastWorkoutRow(w, kg) { editing = i } }
                }
                Spacer(Modifier.height(8.dp))
            }

            Column(Modifier.fillMaxWidth().barBackground().windowInsetsPadding(WindowInsets.navigationBars).padding(14.dp)) {
                if (restLeft > 0) {
                    RestBar(restLeft, save.restSeconds,
                        onLonger = { restLeft += 15; onRest(save.restSeconds + 15) },
                        onShorter = { restLeft = (restLeft - 15).coerceAtLeast(1); onRest(save.restSeconds - 15) },
                        onSkip = { restLeft = 0 },
                    )
                    Spacer(Modifier.height(10.dp))
                }
                PixelButton(
                    if (total > 0) "FINISH  +${(total * Gym.XP_PER_SET).toInt()} XP" else "FINISH",
                    {
                        val ticked = entries.any { e -> e.sets.any { it.done } }
                        val unticked = entries.any { e -> e.sets.any { !it.done && Gym.effort(e.kind, it) > 0f } }
                        if (ticked && unticked) askUnticked = true else finish(onlyTicked = false)
                    },
                    Modifier.fillMaxWidth(), enabled = total > 0, icon = "ic_check", height = 54.dp,
                )
            }
        }

        // Sheets with typing in them are drawn in this screen rather than as dialogs, so the
        // keyboard pushes them up instead of covering them.
        if (picking) MovePicker(save, onDismiss = { picking = false }, onAddCustom = onAddCustom) { lift, custom ->
            picking = false
            entries += freshEntry(save, lift, custom)
        }
        editing?.let { i ->
            save.workouts.getOrNull(i)?.let { w ->
                EditWorkoutSheet(w, save, onDismiss = { editing = null }) { changed -> editing = null; onEditWorkout(i, changed) }
            }
        }
    }
    if (discarding) {
        Dialog(onDismissRequest = { discarding = false }) {
            DialogPanel {
                DialogTitle("DISCARD WORKOUT?") { discarding = false }
                BodyText("This clears every exercise and set on this screen.", Modifier.fillMaxWidth().padding(vertical = 8.dp), align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("KEEP", { discarding = false }, Modifier.weight(1f), color = Palette.PanelHi, height = 46.dp, fontSize = 16)
                    PixelButton("DISCARD", { discarding = false; restLeft = 0; entries.clear() }, Modifier.weight(1f), color = Palette.Red, height = 46.dp, fontSize = 16)
                }
            }
        }
    }
    if (askUnticked) {
        Dialog(onDismissRequest = { askUnticked = false }) {
            DialogPanel {
                DialogTitle("SOME SETS NOT TICKED") { askUnticked = false }
                BodyText("Did you do the sets you didn't tick?", Modifier.fillMaxWidth().padding(vertical = 8.dp), align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("ONLY TICKED", { askUnticked = false; finish(onlyTicked = true) }, Modifier.weight(1f), color = Palette.PanelHi, height = 46.dp, fontSize = 15)
                    PixelButton("COUNT ALL", { askUnticked = false; finish(onlyTicked = false) }, Modifier.weight(1f), height = 46.dp, fontSize = 15)
                }
            }
        }
    }
    summary?.let { LogSummaryDialog(it) { summary = null; onClose() } }
}

private const val PAST_SHOWN = 10

/** A dialog-like panel drawn over this screen on a dimmed backdrop; tapping outside or Back closes it. */
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onDismiss)
    val outside = remember { MutableInteractionSource() }
    val inside = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = 0.72f))
            .clickable(outside, indication = null, onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.safeDrawing).imePadding().padding(horizontal = 18.dp, vertical = 24.dp),
        Alignment.Center,
    ) {
        Box(Modifier.widthIn(max = 520.dp).clickable(inside, indication = null) {}) { content() }
    }
}

/** A move with the sets logged for it last time, or one sensible starting set. Nothing is ticked yet. */
internal fun freshEntry(save: GameSave, lift: Lift, custom: CustomLift? = null): LogEntry {
    val probe = LogEntry(lift, emptyList(), custom)
    val last = save.lastSets(probe.key)
    val start = when (probe.kind) {
        LiftKind.WEIGHT -> LiftSet(reps = 8, weight = 45f)
        LiftKind.BODYWEIGHT -> LiftSet(reps = 10)
        LiftKind.TIME -> LiftSet(seconds = 60)
        LiftKind.CARDIO -> LiftSet(seconds = 20 * 60)
    }
    val sets = last ?: List(if (probe.kind == LiftKind.CARDIO) 1 else 3) { start }
    return probe.copy(sets = sets.map { it.copy(done = false) })
}

@Composable
private fun MoveChip(label: String, stat: Exercise, onClick: () -> Unit) {
    Row(
        Modifier.pixelBox(Palette.PanelHi).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(stat.color))
        Spacer(Modifier.width(8.dp))
        Label(label, body(14.sp, Palette.Text, bold = true), maxLines = 1)
    }
}

@Composable
private fun EntryCard(
    entry: LogEntry,
    kg: Boolean,
    save: GameSave,
    onChange: (LogEntry) -> Unit,
    onRemove: () -> Unit,
    onTicked: (() -> Unit)?,
) {
    Panel(Modifier.fillMaxWidth(), padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(entry.label.uppercase(), pixel(18.sp), maxLines = 1)
                val best = save.best(entry)
                val hint = when {
                    best == null -> "First time: this sets your record."
                    entry.kind == LiftKind.WEIGHT -> "Best ${Gym.weightText(best.weight, kg)} ${Gym.unit(kg)} · est. 1RM ${Gym.weightText(best.oneRm.toInt().toFloat(), kg)}"
                    entry.kind == LiftKind.BODYWEIGHT -> "Best ${best.reps} reps"
                    else -> "Best ${Gym.duration(best.seconds)}"
                }
                Label(hint, body(12.sp), maxLines = 1)
            }
            Tag(entry.stat.stat, entry.stat.color)
            IconButton("ic_delete", "Remove ${entry.label}", onRemove, Modifier.size(40.dp), tint = Palette.TextDim)
        }
        Spacer(Modifier.height(8.dp))
        entry.sets.forEachIndexed { i, set ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onTicked != null) {
                    SetTick(i + 1, set.done) {
                        onChange(entry.copy(sets = entry.sets.toMutableList().also { it[i] = set.copy(done = !set.done) }))
                        if (!set.done) onTicked()
                    }
                } else {
                    Label("${i + 1}", pixel(16.sp, Palette.TextDim), Modifier.width(18.dp), align = TextAlign.Center, maxLines = 1)
                }
                SetFields(entry.kind, set, kg, Modifier.weight(1f)) { changed ->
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
                    .clickable(role = Role.Button) {
                        val next = (entry.sets.lastOrNull() ?: LiftSet()).copy(done = onTicked == null)
                        onChange(entry.copy(sets = entry.sets + next))
                    }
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

/** The set's number, which turns into a tick once the set is done. */
@Composable
private fun SetTick(number: Int, done: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp).pixelBox(if (done) Palette.Lime else Palette.Inset, bevel = false)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = if (done) "Set $number done" else "Mark set $number done" },
        Alignment.Center,
    ) {
        if (done) Sprite("ic_check", Modifier.size(20.dp), tint = Palette.Ink)
        else Label("$number", pixel(16.sp, Palette.TextDim), maxLines = 1)
    }
}

/** The rest countdown after a ticked set, with nudges that also become the next default. */
@Composable
private fun RestBar(left: Int, length: Int, onLonger: () -> Unit, onShorter: () -> Unit, onSkip: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pixelBox(Palette.Inset, bevel = false).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Sprite("ic_clock", Modifier.size(22.dp), tint = Palette.Lime)
        Column(Modifier.weight(1f)) {
            Label("REST ${Gym.duration(left)}", pixel(20.sp, Palette.Lime), maxLines = 1)
            Box(Modifier.fillMaxWidth().height(4.dp).background(Palette.PanelHi)) {
                Box(Modifier.fillMaxWidth((left.toFloat() / length.coerceAtLeast(1)).coerceIn(0f, 1f)).height(4.dp).background(Palette.Lime))
            }
        }
        PixelButton("-15", onShorter, Modifier.width(56.dp), color = Palette.PanelHi, height = 40.dp, fontSize = 14)
        PixelButton("+15", onLonger, Modifier.width(56.dp), color = Palette.PanelHi, height = 40.dp, fontSize = 14)
        PixelButton("SKIP", onSkip, Modifier.width(64.dp), color = Palette.PanelHi, height = 40.dp, fontSize = 14)
    }
}

@Composable
private fun PastWorkoutRow(w: WorkoutLog, kg: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pixelBox(Palette.Panel).clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(dayText(w.day), body(13.sp, Palette.Text, bold = true), maxLines = 1)
            Label(w.entries.joinToString(" · ") { "${it.label} ${it.sets.size}×" }, body(12.sp), maxLines = 1)
        }
        Sprite("ic_edit", Modifier.size(20.dp), tint = Palette.TextDim)
    }
}

private fun dayText(day: Long): String =
    java.time.LocalDate.ofEpochDay(day).format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))

/** Fixes a past workout's numbers or deletes it. Records follow; experience already earned stays. */
@Composable
private fun EditWorkoutSheet(w: WorkoutLog, save: GameSave, onDismiss: () -> Unit, onSave: (List<LogEntry>) -> Unit) {
    val entries = remember(w) { mutableStateListOf<LogEntry>().apply { addAll(w.entries) } }
    var deleting by remember { mutableStateOf(false) }
    Sheet(onDismiss) {
        DialogPanel(footer = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("DELETE", { deleting = true }, Modifier.weight(1f), color = Palette.Red, height = 46.dp, fontSize = 16)
                PixelButton("SAVE", { onSave(entries.toList()) }, Modifier.weight(1f), height = 46.dp, fontSize = 16)
            }
        }) {
            DialogTitle(dayText(w.day), onDismiss)
            BodyText("Fixes change your records. Experience you already earned stays.", Modifier.fillMaxWidth().padding(bottom = 8.dp), align = TextAlign.Center, size = 12)
            entries.forEachIndexed { i, entry ->
                EntryCard(entry, save.useKg, save, onChange = { entries[i] = it }, onRemove = { entries.removeAt(i) }, onTicked = null)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (deleting) {
        Dialog(onDismissRequest = { deleting = false }) {
            DialogPanel {
                DialogTitle("DELETE WORKOUT?") { deleting = false }
                BodyText("It leaves your history and records. Experience you already earned stays.", Modifier.fillMaxWidth().padding(vertical = 8.dp), align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("KEEP", { deleting = false }, Modifier.weight(1f), color = Palette.PanelHi, height = 46.dp, fontSize = 16)
                    PixelButton("DELETE", { deleting = false; onSave(emptyList()) }, Modifier.weight(1f), color = Palette.Red, height = 46.dp, fontSize = 16)
                }
            }
        }
    }
}

/** The inputs one set needs: weight and reps, reps alone, a hold time, or a duration and distance. */
@Composable
private fun SetFields(kind: LiftKind, set: LiftSet, kg: Boolean, modifier: Modifier, onChange: (LiftSet) -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        when (kind) {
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

/**
 * Every move, grouped as a gym splits its day, with the hero's recent and own moves first. A
 * search box narrows the list, and a move that isn't there can be added by name.
 */
@Composable
private fun MovePicker(save: GameSave, onDismiss: () -> Unit, onAddCustom: (CustomLift) -> Unit, onPick: (Lift, CustomLift?) -> Unit) {
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    Sheet(onDismiss) {
        DialogPanel(footer = {
            PixelButton("NEW EXERCISE", { creating = true }, Modifier.fillMaxWidth(), color = Palette.PanelHi, icon = "ic_add", height = 46.dp, fontSize = 16)
        }) {
            DialogTitle("ADD EXERCISE", onDismiss)
            SearchField(query, { query = it }, Modifier.padding(top = 6.dp))
            val q = query.trim().lowercase()
            val builtIn = Lift.entries.filter { it != Lift.CUSTOM }
            if (q.isEmpty()) {
                val recent = save.recentMoves().take(6)
                if (recent.isNotEmpty()) {
                    SectionTitle("Recent", Modifier.padding(top = 10.dp))
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        recent.forEach { m -> MoveChip(m.label, m.stat) { onPick(m.lift, m.custom) } }
                    }
                }
                if (save.customLifts.isNotEmpty()) {
                    SectionTitle("Yours", Modifier.padding(top = 12.dp))
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        save.customLifts.forEach { c -> MoveChip(c.name, c.stat) { onPick(Lift.CUSTOM, c) } }
                    }
                }
                builtIn.groupBy { it.group }.forEach { (group, lifts) ->
                    SectionTitle(group, Modifier.padding(top = 12.dp))
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        lifts.forEach { MoveChip(it.label, it.stat) { onPick(it, null) } }
                    }
                }
            } else {
                val mine = save.customLifts.filter { q in it.name.lowercase() }
                val found = builtIn.filter { q in it.label.lowercase() || q in it.group.lowercase() }
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    mine.forEach { c -> MoveChip(c.name, c.stat) { onPick(Lift.CUSTOM, c) } }
                    found.forEach { MoveChip(it.label, it.stat) { onPick(it, null) } }
                }
                if (mine.isEmpty() && found.isEmpty()) {
                    BodyText("Nothing called \"${query.trim()}\" yet. Add it as a new exercise.", Modifier.fillMaxWidth().padding(top = 10.dp), align = TextAlign.Center)
                }
            }
        }
    }
    if (creating) NewMoveDialog(query.trim(), onDismiss = { creating = false }) { c ->
        creating = false
        onAddCustom(c)
        onPick(Lift.CUSTOM, c)
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, hint: String = "Search exercises") {
    Row(
        modifier.fillMaxWidth().height(46.dp).pixelBox(Palette.Inset, bevel = false).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite("ic_search", Modifier.size(18.dp), tint = Palette.TextDim)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Label(hint, body(14.sp, Palette.TextDim), maxLines = 1)
            BasicTextField(
                value, { onChange(it.take(40)) }, Modifier.fillMaxWidth(), singleLine = true,
                textStyle = body(15.sp, Palette.Text), cursorBrush = SolidColor(Palette.Lime),
            )
        }
    }
}

/** Adds a move by name: how it's measured and which part of the hero it trains. */
@Composable
private fun NewMoveDialog(start: String, onDismiss: () -> Unit, onCreate: (CustomLift) -> Unit) {
    var name by remember { mutableStateOf(start) }
    var kind by remember { mutableStateOf(LiftKind.WEIGHT) }
    var stat by remember { mutableStateOf(Exercise.PUSHUP) }
    Sheet(onDismiss) {
        DialogPanel(footer = {
            PixelButton("ADD", { onCreate(CustomLift(name.trim(), kind, stat)) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank(), height = 46.dp, fontSize = 16)
        }) {
            DialogTitle("NEW EXERCISE", onDismiss)
            SearchField(name, { name = it }, Modifier.padding(top = 6.dp), hint = "Name, like Cable kickback")
            SectionTitle("Measured by", Modifier.padding(top = 12.dp))
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(LiftKind.WEIGHT to "Weight × reps", LiftKind.BODYWEIGHT to "Reps", LiftKind.TIME to "Time", LiftKind.CARDIO to "Time + distance")
                    .forEach { (k, text) -> Choice(text, kind == k) { kind = k } }
            }
            SectionTitle("Trains", Modifier.padding(top = 12.dp))
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Exercise.entries.forEach { e -> Choice(e.stat, stat == e) { stat = e } }
            }
        }
    }
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.pixelBox(if (selected) Palette.Lime else Palette.PanelHi).clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) { Label(text, body(14.sp, if (selected) Palette.Ink else Palette.Text, bold = true), maxLines = 1) }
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
                summary.records.forEach { (move, what) ->
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_trophy", Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Label(move, body(13.sp, Palette.Text, bold = true), maxLines = 1)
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
