package com.buffup.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.buffup.app.game.Cosmetic
import com.buffup.app.game.GameData
import com.buffup.app.game.GameSave
import com.buffup.app.game.HeroLook
import com.buffup.app.game.Progression
import com.buffup.app.game.Progression.nextStage
import com.buffup.app.game.Progression.owns
import com.buffup.app.game.Progression.wearing
import com.buffup.app.game.Slot
import com.buffup.app.game.Unlock
import com.buffup.app.ui.components.HeroActor
import com.buffup.app.ui.components.BodyText
import com.buffup.app.ui.components.Counter
import com.buffup.app.ui.components.GroundShadow
import com.buffup.app.ui.components.HeroSprite
import com.buffup.app.ui.components.IconButton
import com.buffup.app.ui.components.Label
import com.buffup.app.ui.components.Panel
import com.buffup.app.ui.components.PixelButton
import com.buffup.app.ui.components.Scene
import com.buffup.app.ui.components.Sprite
import com.buffup.app.ui.components.pixelBox
import com.buffup.app.ui.theme.Palette
import com.buffup.app.ui.theme.pixel

private val TABS = listOf("Body", "Hair", "Outfit", "Headgear", "Weapon")
private val SKIN_COLORS = listOf(0xFFF9D5BA, 0xFFD38B59, 0xFFAE6B3F, 0xFF9C663E).map(::Color)
private val HAIR_COLORS = listOf(0xFF5A3418, 0xFF26222E, 0xFFF2CB52, 0xFFC0392B, 0xFFEDEDED, 0xFFFF6FB5).map(::Color)

private fun HeroLook.with(item: Cosmetic) = when (item.slot) {
    Slot.OUTFIT -> copy(outfit = item.index)
    Slot.ACCESSORY -> copy(accessory = item.index)
    Slot.WEAPON -> copy(weapon = item.index)
}

/** Dress-up screen. Tapping a locked item previews it on the hero without wearing it. */
@Composable
fun WardrobeScreen(
    save: GameSave,
    onLook: (HeroLook) -> Unit,
    onWear: (Cosmetic) -> Unit,
    onBuy: (Cosmetic) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // A locked item being tried on. Cleared when the tab changes.
    var preview by remember(tab) { mutableStateOf<Cosmetic?>(null) }
    val shown = preview?.let { save.look.with(it) } ?: save.look

    Column(Modifier.fillMaxSize()) {
        Scene(GameData.zones[save.nextStage().zone - 1].art, Modifier.fillMaxWidth().height(250.dp)) {
            Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton("ic_back", "Back", onBack)
                Spacer(Modifier.width(10.dp))
                Label("WARDROBE", pixel(24.sp), Modifier.weight(1f), outline = Palette.Ink)
                Counter("ic_coin", "${save.gold}", color = Palette.Gold)
            }
            Box(Modifier.align(BiasAlignment(0f, PATH_BIAS + 0.08f)), Alignment.BottomCenter) {
                GroundShadow(Modifier.size(width = 90.dp, height = 14.dp).offset(y = 4.dp))
                HeroActor(shown, Modifier.size(156.dp))
            }
        }
        Row(Modifier.fillMaxWidth().background(Palette.Ink).padding(horizontal = 6.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TABS.forEachIndexed { i, name ->
                Box(
                    Modifier.weight(1f).height(40.dp).pixelBox(if (i == tab) Palette.Purple else Palette.Panel, px = 2.dp)
                        .clickable(role = Role.Tab) { tab = i },
                    Alignment.Center,
                ) { Label(name.uppercase(), pixel(11.sp), maxLines = 1, outline = Palette.Ink) }
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (tab) {
                0 -> {
                    Label("BUILD", pixel(13.sp, Palette.Title), outline = Palette.Ink)
                    Grid(HeroLook.BODIES) { i ->
                        Tile(selected = save.look.body == i, onClick = { onLook(save.look.copy(body = i)) }, caption = GameData.bodyNames[i]) {
                            HeroSprite(save.look.copy(body = i), Modifier.fillMaxSize())
                        }
                    }
                    Label("SKIN", pixel(13.sp, Palette.Title), outline = Palette.Ink)
                    Swatches(SKIN_COLORS, save.look.skin) { onLook(save.look.copy(skin = it)) }
                }
                1 -> {
                    Label("STYLE", pixel(13.sp, Palette.Title), outline = Palette.Ink)
                    Grid(HeroLook.HAIR_STYLES) { i ->
                        Tile(selected = save.look.hair == i, onClick = { onLook(save.look.copy(hair = i)) }, caption = GameData.hairNames[i]) {
                            HeroSprite(save.look.copy(hair = i, accessory = 0), Modifier.fillMaxSize())
                        }
                    }
                    Label("COLOUR", pixel(13.sp, Palette.Title), outline = Palette.Ink)
                    Swatches(HAIR_COLORS, save.look.hairColor) { onLook(save.look.copy(hairColor = it)) }
                }
                else -> {
                    val items = GameData.cosmetics(listOf(Slot.OUTFIT, Slot.ACCESSORY, Slot.WEAPON)[tab - 2])
                    Grid(items.size) { i ->
                        val item = items[i]
                        val owned = save.owns(item)
                        Tile(
                            selected = save.wearing(item),
                            previewing = preview == item,
                            locked = !owned,
                            caption = item.name,
                            onClick = { if (owned) { preview = null; onWear(item) } else preview = item },
                        ) { HeroSprite(save.look.with(item), Modifier.fillMaxSize()) }
                    }
                    val focus = preview ?: items.firstOrNull { save.wearing(it) }
                    if (focus != null) ItemCard(save, focus, onBuy = { onBuy(focus); preview = null })
                }
            }
        }
    }
}

@Composable
private fun ItemCard(save: GameSave, item: Cosmetic, onBuy: () -> Unit) {
    val owned = save.owns(item)
    Panel(Modifier.fillMaxWidth(), padding = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(item.name, pixel(18.sp, Palette.Title), outline = Palette.Ink)
                BodyText(item.perk ?: "Looks only. No effect in battle.", color = if (item.perk != null) Palette.Lime else Palette.TextDim, size = 13)
                if (!owned) {
                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Sprite("ic_lock", Modifier.size(14.dp), tint = Palette.TextDim)
                        BodyText(" ${Progression.unlockText(item)}", size = 13, color = Palette.Text)
                    }
                }
            }
            val price = (item.unlock as? Unlock.Gold)?.price
            when {
                owned -> Sprite("ic_check", Modifier.size(28.dp), tint = Palette.Lime)
                price != null -> PixelButton(
                    "$price", onBuy, Modifier.width(110.dp), color = Palette.Gold,
                    enabled = save.gold >= price, icon = "ic_coin", height = 46.dp, fontSize = 17,
                )
            }
        }
    }
}

/** Lays [count] cells out four to a row, padding the last row so cells keep their size. */
@Composable
private fun Grid(count: Int, cell: @Composable (Int) -> Unit) {
    (0 until count).chunked(4).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { i -> Box(Modifier.weight(1f)) { cell(i) } }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun Tile(
    selected: Boolean,
    onClick: () -> Unit,
    caption: String,
    previewing: Boolean = false,
    locked: Boolean = false,
    content: @Composable () -> Unit,
) {
    Column(Modifier.clickable(role = Role.RadioButton, onClickLabel = caption, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).pixelBox(
                fill = if (locked) Palette.PanelLo else Palette.Inset,
                border = when { selected -> Palette.Lime; previewing -> Palette.Gold; else -> Palette.Ink },
                bevel = false,
            ).padding(6.dp),
        ) {
            content()
            if (locked) Sprite("ic_lock", Modifier.align(Alignment.BottomEnd).size(18.dp), tint = Palette.Gold)
            if (selected) Sprite("ic_check", Modifier.align(Alignment.TopEnd).size(16.dp), tint = Palette.Lime)
        }
        Label(caption, pixel(11.sp, if (selected) Palette.Lime else Palette.Text), Modifier.padding(top = 2.dp), maxLines = 1, outline = Palette.Ink)
    }
}

@Composable
private fun Swatches(colors: List<Color>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEachIndexed { i, c ->
            Box(
                Modifier.size(48.dp).pixelBox(c, border = if (i == selected) Palette.Lime else Palette.Ink)
                    .clickable(role = Role.RadioButton) { onSelect(i) },
                Alignment.Center,
            ) { if (i == selected) Sprite("ic_check", Modifier.size(20.dp), tint = Palette.Ink) }
        }
    }
}
