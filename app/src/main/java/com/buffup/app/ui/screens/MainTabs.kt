package com.buffup.app.ui.screens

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
import androidx.compose.foundation.background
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
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Quest
import com.buffup.app.game.Relic
import com.buffup.app.game.Stage
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.pixel

private val TABS = listOf("ic_home" to "Home", "ic_map" to "Map", "ic_hero" to "Hero", "ic_shop" to "Shop")

@Composable
fun MainTabs(
    save: GameSave,
    today: Long,
    tab: Int,
    onTab: (Int) -> Unit,
    onFight: (stage: Stage?, exercise: Exercise) -> Unit,
    onClaim: (Quest) -> Unit,
    onBuy: (Relic) -> Unit,
    onVoice: (Boolean) -> Unit,
    onFrontCamera: (Boolean) -> Unit,
    onLook: (HeroLook) -> Unit,
    onWear: (Cosmetic) -> Unit,
    onBuyCosmetic: (Cosmetic) -> Unit,
) {
    // The stage whose briefing is open. Kept here so every tab shares one dialog.
    var briefing by remember { mutableStateOf<Stage?>(null) }
    var training by remember { mutableStateOf<Exercise?>(null) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                0 -> HomeScreen(save, today, onStage = { briefing = it }, onTrain = { training = it }, onClaim = onClaim)
                1 -> AdventureScreen(save, onStage = { briefing = it })
                2 -> HeroScreen(save, today, onVoice, onFrontCamera, onLook, onWear, onBuyCosmetic)
                else -> ShopScreen(save, onBuy)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Palette.Ink).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.forEachIndexed { i, (icon, label) ->
                val selected = i == tab
                Column(
                    Modifier.weight(1f).height(60.dp)
                        .pixelBox(if (selected) Palette.PanelHi else Palette.Panel)
                        .clickable(role = Role.Tab, onClickLabel = label) { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Sprite(icon, Modifier.size(24.dp), tint = if (selected) Palette.Gold else Palette.Text)
                    Label(label.uppercase(), pixel(11.sp, if (selected) Palette.Gold else Palette.Text), outline = Palette.Ink)
                }
            }
            PixelButton(
                "BATTLE", { briefing = save.nextStage() }, Modifier.weight(2f),
                height = 55.dp, fontSize = 20,
            )
        }
    }

    briefing?.let { stage ->
        StageDialog(save, stage, onDismiss = { briefing = null }) { exercise ->
            briefing = null
            onFight(stage, exercise)
        }
    }
    training?.let { exercise ->
        TrainingDialog(save, exercise, onDismiss = { training = null }) {
            training = null
            onFight(null, exercise)
        }
    }
}
