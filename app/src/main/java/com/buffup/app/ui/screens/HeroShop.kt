package com.buffup.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.buffup.app.game.Difficulty
import com.buffup.app.game.Difficulty.repDamage
import com.buffup.app.game.Difficulty.tested
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.Progression
import com.buffup.app.game.Daily
import com.buffup.app.game.Daily.currentStreak
import com.buffup.app.game.Gym
import com.buffup.app.game.Gym.best
import com.buffup.app.game.Gym.recentMoves
import com.buffup.app.game.Gym.trend
import com.buffup.app.game.Gym.tracksDistance
import com.buffup.app.game.LogEntry
import com.buffup.app.game.LiftKind
import com.buffup.app.game.Progression.level
import com.buffup.app.game.Progression.maxHp
import com.buffup.app.game.Progression.statCap
import com.buffup.app.game.Progression.statCapped
import com.buffup.app.game.Progression.statLevel
import com.buffup.app.game.Relic
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.DialogTitle
import com.buffup.app.ui.components.Divider
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.Inset
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.iconTile
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.SectionTitle
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.StatBar
import com.buffup.app.ui.components.Tag
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.body
import com.buffup.app.ui.theme.color
import com.buffup.app.ui.theme.pixel
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import com.buffup.app.ui.components.DialogPanel
import kotlin.math.roundToInt

@Composable
fun HeroScreen(save: GameSave, today: Long, actions: GameActions) {
    var wardrobe by rememberSaveable { mutableStateOf(false) }
    var credits by rememberSaveable { mutableStateOf(false) }
    var trophies by rememberSaveable { mutableStateOf(false) }
    var chart by remember { mutableStateOf<LogEntry?>(null) }
    chart?.let { LiftChartDialog(save, it) { chart = null } }
    if (credits) CreditsDialog { credits = false }
    if (trophies) TrophiesDialog(save, actions.claimTrophy) { trophies = false }
    if (wardrobe) {
        WardrobeScreen(save, actions.setLook, actions.wear, actions.buyCosmetic, onBack = { wardrobe = false })
        return
    }
    val cleared = save.stageStars.count { it.value > 0 }
    Column(Modifier.fillMaxSize()) {
        Scene("scene_town", Modifier.fillMaxWidth().height(230.dp)) { ground ->
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LevelChip(save, Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Counter("ic_heart", "${save.maxHp()}")
            }
            Box(Modifier.align(BiasAlignment(-0.55f, 1f)).padding(bottom = ground), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 76.dp, height = 12.dp).offset(y = 4.dp))
                HeroActor(save.look, Modifier.size(124.dp))
            }
            Column(Modifier.align(BiasAlignment(0.85f, 0.35f)).width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Label(save.heroName, pixel(24.sp), maxLines = 1, outline = Palette.Ink)
                Spacer(Modifier.height(6.dp))
                PixelButton("CUSTOMIZE", { wardrobe = true }, Modifier.fillMaxWidth(), color = Palette.Purple, height = 44.dp, fontSize = 16)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("This week", color = Palette.Cyan)
            WeekChart(save, today)

            if (save.bests.isNotEmpty() || save.customBests.isNotEmpty()) {
                SectionTitle("Lift progress")
                LiftProgress(save) { chart = it }
            }

            SectionTitle("Stats", color = Palette.Orange)
            Panel(Modifier.fillMaxWidth()) {
                Exercise.entries.forEachIndexed { i, ex ->
                    if (i > 0) Spacer(Modifier.height(12.dp))
                    val statXp = save.statXp[ex] ?: 0f
                    val capped = save.statCapped(ex)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).pixelBox(Palette.Inset, bevel = false, px = 2.dp), Alignment.Center) {
                            Sprite(ex.art, Modifier.size(38.dp), frame = 1, tint = ex.color)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Label(ex.stat, pixel(17.sp), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
                                if (capped) {
                                    Tag("MAX", Palette.Gold)
                                    Spacer(Modifier.width(4.dp))
                                }
                                Tag("LV ${save.statLevel(ex)}", ex.color)
                            }
                            Spacer(Modifier.height(4.dp))
                            StatBar(if (capped) 1f else Progression.statProgress(statXp), ex.color, Modifier.fillMaxWidth(), height = 12.dp)
                            Label(
                                "${save.totalReps[ex] ?: 0} ${ex.label.lowercase()}  ·  ${save.repDamage(ex).roundToInt()} damage per rep",
                                body(12.sp), Modifier.padding(top = 2.dp), maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                BodyText(
                    "Stats grow with reps in battle and top out at level ${save.statCap()} for now. Beat new stages to raise the cap.",
                    size = 12,
                )
            }

            SectionTitle("Fitness level", color = Palette.Red)
            FitnessCard(save, actions)

            SectionTitle("Records", color = Palette.Gold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_map", "$cleared", "Stages cleared", Modifier.weight(1f))
                Record("ic_star", "${save.stageStars.values.sum()} / ${cleared * 3}", "Stars", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_bolt", "${save.totalReps.values.sum()}", "Total reps", Modifier.weight(1f))
                Record("ic_clock", duration(save.activeMs), "Time in battle", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_flame", "${save.currentStreak(today)} / ${save.bestStreak}", "Streak / best", Modifier.weight(1f))
                Record("ic_flame", "${save.bestCombo}x", "Best combo", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Record("ic_skull", "${save.monstersDefeated}", "Monsters beaten", Modifier.weight(1f))
                Record("ic_tower", "${save.bestGauntlet}", "Best gauntlet", Modifier.weight(1f))
            }
            PixelButton(
                "TROPHIES  ${save.trophiesClaimed.size}/${GameData.trophies.size}", { trophies = true }, Modifier.fillMaxWidth(),
                color = Palette.PanelHi, icon = "ic_trophy", height = 46.dp, fontSize = 16,
            )

            SectionTitle("Settings")
            Panel(Modifier.fillMaxWidth(), padding = 4.dp) {
                GoalSetting(save.goalSets, actions.setGoal)
                Divider()
                Toggle("ic_bell", "Daily reminder", "A nudge at ${clock(save.reminderMinutes)} if today's goal isn't done.", save.remindersOn, actions.setReminders)
                if (save.remindersOn) TimeSetting(save.reminderMinutes, actions.setReminderTime)
                Divider()
                Toggle("ic_dumbbell", "Kilograms", "Log and show weights in kg instead of lb.", save.useKg, actions.setUnits)
                Divider()
                Toggle(if (save.voiceEnabled) "ic_sound" else "ic_sound_off", "Voice coach", "Calls out reps and warnings so you never have to look.", save.voiceEnabled, actions.setVoice)
                Divider()
                Toggle("ic_target", "Auto-detect moves", "The camera works out which move you are doing.", save.autoMove, actions.setAutoMove)
                Divider()
                Toggle("ic_camera", "Front camera", "Turn off to use the rear camera with a spotter.", save.frontCamera, actions.setFrontCamera)
                Divider()
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { credits = true }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Sprite("ic_star", Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Label("Credits", pixel(16.sp), maxLines = 1, outline = Palette.Ink)
                        BodyText("The artists whose work appears in BuffUp.", size = 12)
                    }
                }
            }

            if (save.history.isNotEmpty()) {
                SectionTitle("Recent sessions")
                Panel(Modifier.fillMaxWidth(), padding = 4.dp) {
                    save.history.take(8).forEachIndexed { i, s ->
                        if (i > 0) Divider()
                        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Sprite(s.art, Modifier.size(32.dp), frame = 0)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Label(s.title, pixel(15.sp), maxLines = 1, outline = Palette.Ink)
                                BodyText(
                                    when (today - s.day) { 0L -> "Today"; 1L -> "Yesterday"; else -> "${today - s.day} days ago" } +
                                        " · ${s.reps} reps",
                                    size = 12,
                                )
                            }
                            if (s.art.startsWith("mob_") && s.art != "mob_dummy") Tag(if (s.won) "WON" else "LOST", if (s.won) Palette.Lime else Palette.Red)
                            Label("  +${s.xp} XP", pixel(14.sp, Palette.Cyan), maxLines = 1, outline = Palette.Ink)
                        }
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

/** Reps on each day of the current week, as bars. */
@Composable
private fun WeekChart(save: GameSave, today: Long) {
    val monday = weekStart(today)
    val days = (0 until 7).map { save.dayLog[monday + it] ?: 0 }
    val top = days.max().coerceAtLeast(1)
    Panel(Modifier.fillMaxWidth(), padding = 10.dp) {
        Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, reps ->
                val day = monday + i
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (reps > 0) Label("$reps", pixel(11.sp), maxLines = 1, outline = Palette.Ink)
                    Box(
                        Modifier.fillMaxWidth().height((6 + 54 * reps / top).dp).pixelBox(
                            fill = when { reps > 0 -> Palette.Lime; day > today -> Palette.Inset; else -> Palette.PanelLo },
                            border = if (day == today) Palette.Gold else Palette.Ink, px = 2.dp, bevel = reps > 0,
                        )
                    )
                    Label("MTWTFSS"[i].toString(), pixel(11.sp, if (day == today) Palette.Gold else Palette.TextDim), Modifier.padding(top = 3.dp), maxLines = 1)
                }
            }
        }
        val active = days.count { it > 0 }
        BodyText("$active active ${if (active == 1) "day" else "days"} and ${days.sum()} reps this week.", Modifier.padding(top = 6.dp), size = 12)
    }
}

/** The hero's test numbers, how hard fights currently are, and the controls to change both. */
@Composable
private fun FitnessCard(save: GameSave, actions: GameActions) {
    Panel(Modifier.fillMaxWidth(), border = if (save.calibrated) Palette.Ink else Palette.Gold) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Exercise.entries.forEach { ex ->
                Column(Modifier.weight(1f).pixelBox(Palette.Inset, bevel = false, px = 2.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Sprite(ex.art, Modifier.size(28.dp), frame = 1, tint = ex.color)
                    Label("${save.tested(ex)}", pixel(18.sp), maxLines = 1, outline = Palette.Ink)
                    Label("IN 30s", pixel(9.sp, Palette.TextDim), maxLines = 1)
                }
            }
        }
        BodyText(
            if (save.calibrated) "Monsters are sized to these numbers. Retake the test whenever you feel stronger."
            else "These are guesses. Take the 3-minute test so monsters match what you can really do.",
            Modifier.padding(top = 8.dp), size = 12, color = if (save.calibrated) Palette.TextDim else Palette.Gold,
        )
        Spacer(Modifier.height(8.dp))
        PixelButton(
            if (save.calibrated) "RETAKE FITNESS TEST" else "TAKE FITNESS TEST", actions.fitnessTest, Modifier.fillMaxWidth(),
            color = if (save.calibrated) Palette.PanelHi else Palette.Gold, icon = "ic_dumbbell", height = 46.dp, fontSize = 16,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("CHALLENGE  ${(save.rating * 100).roundToInt()}%", pixel(15.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                BodyText("Rises after easy wins, eases off after losses.", size = 12)
            }
            Spacer(Modifier.width(8.dp))
            PixelButton("", { actions.nudgeDifficulty(false) }, Modifier.width(52.dp), color = Palette.PanelHi, icon = "ic_down", height = 40.dp, enabled = save.rating > Difficulty.MIN_RATING)
            Spacer(Modifier.width(6.dp))
            PixelButton("", { actions.nudgeDifficulty(true) }, Modifier.width(52.dp), color = Palette.PanelHi, icon = "ic_up", height = 40.dp, enabled = save.rating < Difficulty.MAX_RATING)
        }
    }
}

private const val CREDITS = """Heroes: KayKit Adventurers by Kay Lousberg (kaylousberg.com), CC0.
Monsters: Ultimate Monsters by Quaternius (quaternius.com), CC0.
Rendered in Blender.
Fonts: Barlow Condensed and Inter, SIL Open Font License.
Icons: Material Symbols by Google, Apache 2.0."""

/** Attribution for the art and fonts in the app. */
@Composable
private fun CreditsDialog(onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel(footer = { PixelButton("CLOSE", onDismiss, Modifier.fillMaxWidth(), color = Palette.PanelHi, height = 46.dp) }) {
            DialogTitle("CREDITS", onDismiss)
            Spacer(Modifier.height(8.dp))
            BodyText(CREDITS, size = 13, color = Palette.Text)
            BodyText("Thank you to the artists who share their work freely.", Modifier.padding(top = 10.dp), size = 12)
        }
    }
}

private fun clock(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "%d:%02d %s".format(h12, m, if (h < 12) "AM" else "PM")
}

/** How many sets make a day count. Light suits a busy week; Hard suits a training block. */
@Composable
private fun GoalSetting(goal: Int, onGoal: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite("ic_target", Modifier.size(26.dp), tint = Palette.Lime)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Label("Daily goal", pixel(16.sp), maxLines = 1)
                BodyText("Sets a day to keep the streak. A fight counts as one or more.", size = 12)
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Daily.GOAL_OPTIONS.forEach { option ->
                val picked = option == goal
                Column(
                    Modifier.weight(1f).pixelBox(if (picked) Palette.PanelHi else Palette.Inset, if (picked) Palette.Lime else Palette.Ink, bevel = picked)
                        .clickable(role = Role.RadioButton) { onGoal(option) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Label("$option SETS", pixel(16.sp, if (picked) Palette.Lime else Palette.Text), maxLines = 1)
                    Label(Daily.goalLabel(option).uppercase(), body(10.sp, Palette.TextDim, bold = true), maxLines = 1)
                }
            }
        }
    }
}

/** The reminder time, moved half an hour at a time. */
@Composable
private fun TimeSetting(minutes: Int, onTime: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 48.dp, end = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        PixelButton("", { onTime(Math.floorMod(minutes - 30, 24 * 60)) }, Modifier.width(48.dp), color = Palette.PanelHi, icon = "ic_remove", height = 38.dp)
        Label(clock(minutes), pixel(18.sp), Modifier.weight(1f), align = TextAlign.Center, maxLines = 1)
        PixelButton("", { onTime(Math.floorMod(minutes + 30, 24 * 60)) }, Modifier.width(48.dp), color = Palette.PanelHi, icon = "ic_add", height = 38.dp)
    }
}

private fun bestText(move: LogEntry, save: GameSave): String {
    val best = save.best(move) ?: return ""
    val kg = save.useKg
    return when (move.kind) {
        LiftKind.WEIGHT -> "${Gym.weightText(best.weight, kg)} ${Gym.unit(kg)}"
        LiftKind.BODYWEIGHT -> "${best.reps} reps"
        LiftKind.TIME -> Gym.duration(best.seconds)
        LiftKind.CARDIO -> if (best.distance > 0) "%.1f %s".format(best.distance, if (kg) "km" else "mi") else Gym.duration(best.seconds)
    }
}

/** What a chart point means for a lift, for the axis caption. */
private fun trendUnit(move: LogEntry, kg: Boolean, byDistance: Boolean): String = when (move.kind) {
    LiftKind.WEIGHT -> "Est. one-rep max (${Gym.unit(kg)})"
    LiftKind.BODYWEIGHT -> "Most reps in a set"
    LiftKind.TIME -> "Longest hold (seconds)"
    LiftKind.CARDIO -> if (byDistance) "Farthest (${if (kg) "km" else "mi"})" else "Longest (minutes)"
}

/** Each logged lift's best, with a small trend line, most recently trained first. */
@Composable
private fun LiftProgress(save: GameSave, onOpen: (LogEntry) -> Unit) {
    // Built-in and the hero's own moves together, most recently trained first.
    val moves = save.recentMoves().filter { save.best(it) != null }
    val lifts = moves.sortedByDescending { save.best(it)?.day ?: 0L }.take(6)
    Panel(Modifier.fillMaxWidth(), padding = 4.dp) {
        lifts.forEachIndexed { i, lift ->
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(lift) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label(lift.label, pixel(16.sp), maxLines = 1)
                    Label("Best ${bestText(lift, save)}", body(12.sp), maxLines = 1)
                }
                Sparkline(save.trend(lift.key).map { it.second }, lift.stat.color, Modifier.size(width = 96.dp, height = 34.dp))
                Spacer(Modifier.width(6.dp))
                Sprite("ic_chevron", Modifier.size(18.dp), tint = Palette.TextDim)
            }
        }
    }
}

@Composable
private fun Sparkline(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) {
            drawCircle(color, 4.dp.toPx(), Offset(size.width - 4.dp.toPx(), size.height / 2))
            return@Canvas
        }
        val lo = values.min()
        val hi = values.max().coerceAtLeast(lo + 1e-3f)
        val pts = values.mapIndexed { i, v ->
            Offset(i * size.width / (values.size - 1), size.height - 3.dp.toPx() - (v - lo) / (hi - lo) * (size.height - 6.dp.toPx()))
        }
        val path = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 3.5.dp.toPx(), pts.last())
    }
}

/** One lift's history as a line chart, with its records under it. */
@Composable
private fun LiftChartDialog(save: GameSave, lift: LogEntry, onDismiss: () -> Unit) {
    val kg = save.useKg
    val points = save.trend(lift.key)
    val values = points.map { (_, v) -> if (lift.kind == LiftKind.WEIGHT && kg) v * Gym.KG_PER_LB else v }
    Dialog(onDismissRequest = onDismiss) {
        DialogPanel {
            DialogTitle(lift.label.uppercase(), onDismiss)
            BodyText(trendUnit(lift, kg, save.tracksDistance(lift.key)), Modifier.padding(top = 6.dp), size = 12)
            Inset(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                if (values.size < 2) {
                    BodyText("Log it once more to see a trend.", Modifier.fillMaxWidth().padding(vertical = 30.dp), align = TextAlign.Center)
                } else {
                    val lo = values.min()
                    val hi = values.max()
                    // Runs keep a decimal (2.5 mi); weights, reps and seconds read as whole numbers.
                    val num = { v: Float -> if (lift.kind == LiftKind.CARDIO) Gym.weightText((v * 10).roundToInt() / 10f, false) else "${v.roundToInt()}" }
                    Row {
                        Column(Modifier.height(160.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Label(num(hi), body(10.sp), maxLines = 1)
                            Label(num(lo), body(10.sp), maxLines = 1)
                        }
                        Spacer(Modifier.width(6.dp))
                        LineChart(values, lift.stat.color, Modifier.weight(1f).height(160.dp))
                    }
                    val first = points.first().first
                    BodyText(
                        "${values.size} sessions over ${points.last().first - first + 1} days. " +
                            "Change: ${if (values.last() >= values.first()) "+" else ""}${num(values.last() - values.first())}",
                        Modifier.padding(top = 8.dp), size = 12,
                    )
                }
            }
            SectionTitle("Records", Modifier.padding(top = 12.dp))
            BodyText("Best: ${bestText(lift, save)}", Modifier.padding(top = 4.dp), color = Palette.Text)
            val best = save.best(lift)
            if (lift.kind == LiftKind.WEIGHT && best != null) {
                BodyText("Estimated one-rep max: ${Gym.weightText(best.oneRm.roundToInt().toFloat(), kg)} ${Gym.unit(kg)}", color = Palette.Text)
            }
        }
    }
}

@Composable
private fun LineChart(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val lo = values.min()
        val hi = values.max().coerceAtLeast(lo + 1e-3f)
        val pad = 6.dp.toPx()
        repeat(4) { i ->
            val y = pad + i * (size.height - 2 * pad) / 3
            drawLine(Palette.Line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        val pts = values.mapIndexed { i, v ->
            Offset(pad + i * (size.width - 2 * pad) / (values.size - 1), size.height - pad - (v - lo) / (hi - lo) * (size.height - 2 * pad))
        }
        val line = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
        val fill = Path().apply {
            addPath(line)
            lineTo(pts.last().x, size.height)
            lineTo(pts.first().x, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent)))
        drawPath(line, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        pts.forEach { drawCircle(Palette.Inset, 4.dp.toPx(), it); drawCircle(color, 2.5.dp.toPx(), it) }
    }
}

@Composable
private fun Record(icon: String, value: String, label: String, modifier: Modifier) {
    Panel(modifier, padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sprite(icon, Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Label(value, pixel(20.sp), maxLines = 1, outline = Palette.Ink)
                BodyText(label, size = 12)
            }
        }
    }
}

@Composable
private fun Toggle(icon: String, title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!on) }.padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Sprite(icon, Modifier.size(26.dp), tint = if (on) Palette.Lime else Palette.TextDim)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Label(title, pixel(16.sp), maxLines = 1, outline = Palette.Ink)
            BodyText(text, size = 12)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(width = 54.dp, height = 30.dp).pixelBox(if (on) Palette.Lime else Palette.Inset, bevel = false).padding(5.dp)) {
            Box(Modifier.align(if (on) Alignment.CenterEnd else Alignment.CenterStart).size(20.dp).pixelBox(Palette.Text, px = 2.dp))
        }
    }
}

@Composable
fun ShopScreen(save: GameSave, onBuy: (Relic) -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("RELIC SHOP", pixel(28.sp, Palette.Title), Modifier.weight(1f), maxLines = 1, outline = Palette.Ink)
            Counter("ic_coin", "${save.gold}", color = Palette.Gold)
        }
        BodyText("Relics are permanent power-ups. Outfits and weapons live in Hero → Customize.")
        val glows = listOf(Palette.Orange, Palette.Cyan, Palette.Red, Palette.Purple, Palette.Gold, Palette.Lime)
        GameData.relics.forEachIndexed { i, relic ->
            val owned = relic.id in save.relics
            Panel(Modifier.fillMaxWidth(), color = if (owned) Palette.PanelLo else Palette.Panel, padding = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp).iconTile(glows[i % glows.size]), Alignment.Center) {
                        Sprite(relic.art, Modifier.size(52.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Label(relic.name, pixel(17.sp, Palette.Title), maxLines = 1, outline = Palette.Ink)
                        BodyText(relic.description, size = 13)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (owned) {
                        Tag("OWNED", Palette.Lime)
                    } else {
                        PixelButton(
                            "${relic.price}", { onBuy(relic) }, Modifier.width(96.dp),
                            color = Palette.Gold, enabled = save.gold >= relic.price,
                            icon = "ic_coin", height = 44.dp, fontSize = 17,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}
