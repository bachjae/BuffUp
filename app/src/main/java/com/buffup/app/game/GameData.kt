package com.buffup.app.game

import com.buffup.app.game.Exercise.JACK
import com.buffup.app.game.Exercise.PUSHUP
import com.buffup.app.game.Exercise.SITUP
import com.buffup.app.game.Exercise.SQUAT
import com.buffup.app.game.MonsterType.ARMORED
import com.buffup.app.game.MonsterType.FLYING
import com.buffup.app.game.MonsterType.HEAVY
import com.buffup.app.game.MonsterType.SLIPPERY
import kotlin.random.Random

object GameData {
    val zones = listOf(
        Zone(1, "Sluggard Meadow", "Where good intentions take a nap.", "zone_meadow"),
        Zone(2, "Cramp Caverns", "Dark, damp and full of excuses.", "zone_cavern"),
        Zone(3, "Mount Burnout", "Only the consistent reach the top.", "zone_mountain"),
    )

    private data class Spec(
        val name: String, val art: String, val hp: Int,
        val type: MonsterType, val taunt: String, val traits: Set<Trait> = emptySet(),
    )

    private val boss = setOf(Trait.SHIFTER, Trait.ENRAGE)

    private val specs = listOf(
        Spec("Couch Slime", "m_slime", 60, HEAVY, "Sit down. Stay a while..."),
        Spec("Snooze Bat", "m_bat", 90, FLYING, "Five more minutes!"),
        Spec("Lazy Shroom", "m_shroom", 110, ARMORED, "Why stand when you can sprout?"),
        Spec("Procrasti-Crab", "m_crab", 140, SLIPPERY, "We can fight tomorrow."),
        Spec("Sofa Golem", "m_golem", 260, HEAVY, "NONE SHALL LEAVE THE CUSHIONS.", boss),
        Spec("Stitch Spider", "m_spider", 200, FLYING, "Feel that pinch in your side?"),
        Spec("Jelly Legs", "m_jelly", 240, HEAVY, "Wobble, wobble, wobble.", setOf(Trait.REGEN)),
        Spec("Doom Scroller", "m_ghost", 280, ARMORED, "Just one more video..."),
        Spec("Snack Goblin", "m_goblin", 320, SLIPPERY, "Crunch chips, not abs.", setOf(Trait.REGEN)),
        Spec("Lord Lactic", "m_dragon", 550, ARMORED, "I AM THE BURN.", boss),
        Spec("Frost Slacker", "m_snowman", 420, FLYING, "Too cold to train today.", setOf(Trait.ENRAGE)),
        Spec("Gravity Ogre", "m_ogre", 480, HEAVY, "Down is easy. Up is mine.", setOf(Trait.REGEN)),
        Spec("Iron Sloth", "m_sloth", 540, SLIPPERY, "Slow... and... steady... loses.", setOf(Trait.REGEN)),
        Spec("Skip-Day Wraith", "m_wraith", 600, ARMORED, "You missed one. Miss another.", setOf(Trait.ENRAGE)),
        Spec("Titan of Tomorrow", "m_titan", 1000, FLYING, "TOMORROW NEVER COMES.", boss + Trait.REGEN),
    )

    val stages: List<Stage> = specs.mapIndexed { i, s ->
        val id = i + 1
        val boss = id % 5 == 0
        val attack = ((6 + 1.5f * id) * if (boss) 1.15f else 1f).toInt()
        val interval = (9000 - 170L * id).coerceAtLeast(6500)
        Stage(
            id = id,
            zone = i / 5 + 1,
            monster = Monster(s.name, s.art, s.hp, attack, interval, s.type, s.taunt, s.traits),
            isBoss = boss,
        )
    }

    private val dailyTitles = listOf("Rogue", "Feral", "Ancient", "Cursed", "Gilded", "Restless")

    /** One bonus fight per day: a known monster with a new type, scaled to the hero. */
    fun dailyBoss(day: Long, level: Int): Stage {
        val rng = Random(day * 31 + 7)
        val base = specs[rng.nextInt(specs.size)]
        val type = MonsterType.entries[rng.nextInt(MonsterType.entries.size)]
        val title = dailyTitles[rng.nextInt(dailyTitles.size)]
        return Stage(
            id = Stage.DAILY_ID,
            zone = rng.nextInt(zones.size) + 1,
            monster = Monster(
                name = "$title ${base.name.substringAfterLast(' ')}",
                art = base.art,
                maxHp = 70 + 40 * level,
                attack = (7 + 1.5f * level).toInt(),
                attackIntervalMs = 7500,
                type = type,
                taunt = "Today, you are mine.",
                traits = setOf(Trait.ENRAGE),
            ),
            isBoss = true,
            goldReward = 50 + 15 * level,
            xpReward = 40 + 10 * level,
        )
    }

    fun stage(id: Int): Stage = stages.first { it.id == id }

    val trainingDummy = Monster(
        name = "Training Dummy", art = "m_dummy", maxHp = Int.MAX_VALUE, attack = 0,
        attackIntervalMs = Long.MAX_VALUE, type = MonsterType.ARMORED, taunt = "Hit me with your best rep.",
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

    // ---- Wardrobe ------------------------------------------------------------------------
    // Index order matches the columns of the hero parts atlas (tools/sprites/hero_parts.py).

    val bodyNames = listOf("Broad", "Slim")
    val hairNames = listOf("Short", "Long", "Mohawk", "Top knot", "Curly", "Bald")

    val cosmetics: List<Cosmetic> = listOf(
        Cosmetic("o_tank", Slot.OUTFIT, 0, "Gym Tank", Unlock.Free),
        Cosmetic("o_gi", Slot.OUTFIT, 1, "Dojo Gi", Unlock.Level(3)),
        Cosmetic("o_hoodie", Slot.OUTFIT, 2, "Cozy Hoodie", Unlock.Gold(120)),
        Cosmetic("o_armor", Slot.OUTFIT, 3, "Knight Plate", Unlock.Boss(5)),
        Cosmetic("o_track", Slot.OUTFIT, 4, "Tracksuit", Unlock.Gold(200)),
        Cosmetic("o_ninja", Slot.OUTFIT, 5, "Shadow Garb", Unlock.Boss(10)),
        Cosmetic("o_champ", Slot.OUTFIT, 6, "Champion Gold", Unlock.Boss(15)),

        Cosmetic("a_none", Slot.ACCESSORY, 0, "None", Unlock.Free),
        Cosmetic("a_band", Slot.ACCESSORY, 1, "Headband", Unlock.Free),
        Cosmetic("a_cap", Slot.ACCESSORY, 2, "Cap", Unlock.Gold(60)),
        Cosmetic("a_shades", Slot.ACCESSORY, 3, "Shades", Unlock.Gold(100)),
        Cosmetic("a_crown", Slot.ACCESSORY, 4, "Titan Crown", Unlock.Boss(15)),
        Cosmetic("a_helm", Slot.ACCESSORY, 5, "Horned Helm", Unlock.Boss(5)),
        Cosmetic("a_phones", Slot.ACCESSORY, 6, "Headphones", Unlock.Level(5)),
        Cosmetic("a_halo", Slot.ACCESSORY, 7, "Halo", Unlock.Level(10)),

        Cosmetic("w_fists", Slot.WEAPON, 0, "Bare Fists", Unlock.Free),
        Cosmetic("w_gloves", Slot.WEAPON, 1, "Boxing Gloves", Unlock.Free, "Push-ups +10% damage"),
        Cosmetic("w_sword", Slot.WEAPON, 2, "Steel Sword", Unlock.Level(2), "Combos last 0.5s longer"),
        Cosmetic("w_hammer", Slot.WEAPON, 3, "War Hammer", Unlock.Gold(250), "Squats +10% damage"),
        Cosmetic("w_dumbbell", Slot.WEAPON, 4, "Dumbbell", Unlock.Level(4), "Sit-ups +10% damage"),
        Cosmetic("w_staff", Slot.WEAPON, 5, "Storm Staff", Unlock.Boss(10), "Jumping jacks +10% damage"),
    )

    fun cosmetics(slot: Slot): List<Cosmetic> = cosmetics.filter { it.slot == slot }

    /** The exercise a weapon favours, by weapon index. */
    fun weaponExercise(weapon: Int): Exercise? = when (weapon) {
        1 -> PUSHUP
        3 -> SQUAT
        4 -> SITUP
        5 -> JACK
        else -> null
    }

    const val WEAPON_SWORD = 2
}
