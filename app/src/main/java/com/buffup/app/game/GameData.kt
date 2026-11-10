package com.buffup.app.game

import com.buffup.app.game.Exercise.JACK
import com.buffup.app.game.Exercise.PUSHUP
import com.buffup.app.game.Exercise.SITUP
import com.buffup.app.game.Exercise.SQUAT

object GameData {
    val zones = listOf(
        Zone(1, "Sluggard Meadow", "Where good intentions take a nap.", "zone_meadow"),
        Zone(2, "Cramp Caverns", "Dark, damp and full of excuses.", "zone_cavern"),
        Zone(3, "Mount Burnout", "Only the consistent reach the top.", "zone_mountain"),
    )

    private data class Spec(
        val name: String, val art: String, val hp: Int,
        val weakness: Exercise, val taunt: String,
    )

    private val specs = listOf(
        Spec("Couch Slime", "m_slime", 60, SQUAT, "Sit down. Stay a while..."),
        Spec("Snooze Bat", "m_bat", 90, JACK, "Five more minutes!"),
        Spec("Lazy Shroom", "m_shroom", 110, PUSHUP, "Why stand when you can sprout?"),
        Spec("Procrasti-Crab", "m_crab", 140, SITUP, "We can fight tomorrow."),
        Spec("Sofa Golem", "m_golem", 260, SQUAT, "NONE SHALL LEAVE THE CUSHIONS."),
        Spec("Stitch Spider", "m_spider", 200, JACK, "Feel that pinch in your side?"),
        Spec("Jelly Legs", "m_jelly", 240, SQUAT, "Wobble, wobble, wobble."),
        Spec("Doom Scroller", "m_ghost", 280, PUSHUP, "Just one more video..."),
        Spec("Snack Goblin", "m_goblin", 320, SITUP, "Crunch chips, not abs."),
        Spec("Lord Lactic", "m_dragon", 550, PUSHUP, "I AM THE BURN."),
        Spec("Frost Slacker", "m_snowman", 420, JACK, "Too cold to train today."),
        Spec("Gravity Ogre", "m_ogre", 480, SQUAT, "Down is easy. Up is mine."),
        Spec("Iron Sloth", "m_sloth", 540, SITUP, "Slow... and... steady... loses."),
        Spec("Skip-Day Wraith", "m_wraith", 600, PUSHUP, "You missed one. Miss another."),
        Spec("Titan of Tomorrow", "m_titan", 1000, JACK, "TOMORROW NEVER COMES."),
    )

    val stages: List<Stage> = specs.mapIndexed { i, s ->
        val id = i + 1
        val boss = id % 5 == 0
        val attack = ((6 + 1.5f * id) * if (boss) 1.15f else 1f).toInt()
        val interval = (9000 - 170L * id).coerceAtLeast(6500)
        Stage(
            id = id,
            zone = i / 5 + 1,
            monster = Monster(s.name, s.art, s.hp, attack, interval, s.weakness, s.taunt),
            isBoss = boss,
        )
    }

    fun stage(id: Int): Stage = stages.first { it.id == id }

    val trainingDummy = Monster(
        name = "Training Dummy", art = "m_dummy", maxHp = Int.MAX_VALUE, attack = 0,
        attackIntervalMs = Long.MAX_VALUE, weakness = PUSHUP, taunt = "Hit me with your best rep.",
    )

    const val RELIC_GAUNTLETS = "iron_gauntlets"
    const val RELIC_BOOTS = "quake_boots"
    const val RELIC_BELT = "ember_belt"
    const val RELIC_BAND = "storm_band"
    const val RELIC_CHARM = "heart_charm"
    const val RELIC_PLATE = "titan_plate"
    const val RELIC_HOURGLASS = "combo_hourglass"
    const val RELIC_COIN = "lucky_coin"
    const val RELIC_LENS = "crit_lens"

    val relics = listOf(
        Relic(RELIC_GAUNTLETS, "Iron Gauntlets", "r_gauntlets", "Push-ups hit 25% harder", 150),
        Relic(RELIC_BOOTS, "Quake Boots", "r_boots", "Squats hit 25% harder", 150),
        Relic(RELIC_BELT, "Ember Belt", "r_belt", "Sit-ups hit 25% harder", 150),
        Relic(RELIC_BAND, "Storm Band", "r_band", "Jumping jacks hit 25% harder", 150),
        Relic(RELIC_CHARM, "Heart Charm", "r_charm", "+40 max HP", 200),
        Relic(RELIC_HOURGLASS, "Combo Hourglass", "r_hourglass", "Combos last 1.5s longer", 250),
        Relic(RELIC_COIN, "Lucky Coin", "r_coin", "+25% gold from battles", 300),
        Relic(RELIC_LENS, "Focus Lens", "r_lens", "Perfect reps deal double damage", 400),
        Relic(RELIC_PLATE, "Titan Plate", "r_plate", "+80 max HP", 500),
    )

    fun exerciseRelic(ex: Exercise): String = when (ex) {
        PUSHUP -> RELIC_GAUNTLETS
        SQUAT -> RELIC_BOOTS
        SITUP -> RELIC_BELT
        JACK -> RELIC_BAND
    }
}
