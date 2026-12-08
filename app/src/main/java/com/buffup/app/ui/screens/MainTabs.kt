package com.buffup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Cosmetic
import com.buffup.app.game.Exercise
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Quest
import com.buffup.app.game.Relic
import com.buffup.app.game.Loot
import com.buffup.app.game.Stage
import com.buffup.app.game.Trophy
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.barBackground
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.pixel

/** Everything the tabs can ask the app to do. Defaults do nothing, for previews and tests. */
class GameActions(
    val fight: (Stage) -> Unit = {},
    val train: (Exercise) -> Unit = {},
    val fitnessTest: () -> Unit = {},
    val claimQuest: (Quest) -> Unit = {},
    val claimTrophy: (Trophy) -> Unit = {},
    val claimLoot: () -> Loot? = { null },
    val claimRaid: () -> Unit = {},
    val dismissFreezeNotice: () -> Unit = {},
    val openLog: () -> Unit = {},
    val setGoal: (Int) -> Unit = {},
    val setUnits: (kg: Boolean) -> Unit = {},
    val setReminders: (Boolean) -> Unit = {},
    val setReminderTime: (minutes: Int) -> Unit = {},
    val buyRelic: (Relic) -> Unit = {},
    val setVoice: (Boolean) -> Unit = {},
    val setFrontCamera: (Boolean) -> Unit = {},
    val setAutoMove: (Boolean) -> Unit = {},
    val nudgeDifficulty: (harder: Boolean) -> Unit = {},
    val setLook: (HeroLook) -> Unit = {},
    val wear: (Cosmetic) -> Unit = {},
    val buyCosmetic: (Cosmetic) -> Unit = {},
)

private val TABS = listOf("ic_home" to "Home", "ic_map" to "Map", "ic_hero" to "Hero", "ic_shop" to "Shop")

@Composable
fun MainTabs(save: GameSave, today: Long, tab: Int, onTab: (Int) -> Unit, actions: GameActions) {
    // The stage whose briefing is open. Kept here so every tab shares one dialog.
    var briefing by remember { mutableStateOf<Stage?>(null) }
    var training by remember { mutableStateOf<Exercise?>(null) }
    var gauntlet by remember { mutableStateOf<Stage?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> HomeScreen(
                    save, today, actions,
                    onStage = { briefing = it },
                    onTrain = { training = it },
                    // A fresh run each time the gauntlet is opened.
                    onGauntlet = { gauntlet = GameData.gauntlet(System.nanoTime(), save.nextStage().id) },
                    onLog = actions.openLog,
                )
                1 -> AdventureScreen(save, onStage = { briefing = it })
                2 -> HeroScreen(save, today, actions)
                else -> ShopScreen(save, actions.buyRelic)
            }
        }
        Row(
            Modifier.fillMaxWidth().barBackground().windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.forEachIndexed { i, (icon, label) ->
                val selected = i == tab
                Column(
                    Modifier.weight(1f).height(60.dp)
                        .pixelBox(if (selected) Palette.PanelHi else Palette.Panel, if (selected) Palette.Gold else Palette.Ink)
                        .clickable(role = Role.Tab, onClickLabel = label) { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Sprite(icon, Modifier.size(24.dp), tint = if (selected) Palette.Gold else Palette.Text)
                    Label(label.uppercase(), pixel(12.sp, if (selected) Palette.Gold else Palette.Text), maxLines = 1)
                }
            }
            PixelButton(
                "BATTLE", { briefing = save.nextStage() }, Modifier.weight(2f),
                height = 55.dp, fontSize = 20,
            )
        }
    }

    briefing?.let { stage ->
        StageDialog(save, stage, onDismiss = { briefing = null }) {
            briefing = null
            actions.fight(stage)
        }
    }
    gauntlet?.let { stage ->
        GauntletDialog(save, onDismiss = { gauntlet = null }) {
            gauntlet = null
            actions.fight(stage)
        }
    }
    training?.let { exercise ->
        TrainingDialog(save, exercise, onDismiss = { training = null }) {
            training = null
            actions.train(exercise)
        }
    }
}
