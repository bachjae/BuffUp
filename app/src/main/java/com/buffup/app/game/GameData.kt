package com.buffup.app.game

import com.buffup.app.game.Exercise.JACK
import com.buffup.app.game.Exercise.PUSHUP
import com.buffup.app.game.Exercise.SITUP
import com.buffup.app.game.Exercise.SQUAT
import com.buffup.app.game.MonsterType.ARMORED
import com.buffup.app.game.MonsterType.FLYING
import com.buffup.app.game.MonsterType.HEAVY
import com.buffup.app.game.MonsterType.SLIPPERY
import com.buffup.app.game.Trait.ENRAGE
import com.buffup.app.game.Trait.GUARD
import com.buffup.app.game.Trait.REGEN
import com.buffup.app.game.Trait.SHIFTER
import kotlin.math.sqrt
import kotlin.random.Random

object GameData {
    const val STAGES_PER_ZONE = 7

    val zones = listOf(
        Zone(1, "Sluggard Meadow", "Where good intentions take a nap.", "zone_meadow"),
        Zone(2, "Cramp Caverns", "Dark, damp and full of excuses.", "zone_cavern"),
        Zone(3, "Burnout Woods", "Only the consistent find the way out.", "zone_mountain"),
        Zone(4, "Plateau Cliffs", "Where progress goes to stall.", "zone_cliffs"),
        Zone(5, "The Grindworks", "The machines never skip a day.", "zone_works"),
        Zone(6, "Quitter's Crypt", "Every excuse is buried here.", "zone_crypt"),
    )

    // ---- Monsters ------------------------------------------------------------------------

    private val bossTraits = setOf(SHIFTER, ENRAGE)

    private val goblin = Mob("Couch Goblin", "mob_goblin", HEAVY, "Sit down. Stay a while...")
    private val imp = Mob("Snooze Imp", "mob_imp", FLYING, "Five more minutes!")
    private val boar = Mob("Lazy Boar", "mob_boar", ARMORED, "Why stand when you can wallow?")
    private val rat = Mob("Procrasti-Rat", "mob_rat", SLIPPERY, "We can fight tomorrow.")
    private val sheep = Mob("Counting Sheep", "mob_sheep", HEAVY, "One... two... zzz.")
    private val rabbit = Mob("Rest-Day Rabbit", "mob_rabbit", SLIPPERY, "Every day is rest day.")
    private val troll = Mob("Sofa Troll", "mob_troll", HEAVY, "NONE SHALL LEAVE THE CUSHIONS.", bossTraits)

    private val bat = Mob("Side-Stitch Bat", "mob_bat", FLYING, "Feel that stitch yet?")
    private val vampire = Mob("Cramp Vampire", "mob_vampire", FLYING, "Feel that pinch in your side?")
    private val zombie = Mob("Wobble Zombie", "mob_zombie", HEAVY, "Legs... so... heavy...", setOf(REGEN))
    private val skeleton = Mob("Doom Scroller", "mob_skeleton", ARMORED, "Just one more video...")
    private val pig = Mob("Snack Pig", "mob_pig", SLIPPERY, "Crunch chips, not abs.", setOf(REGEN))
    private val mouse = Mob("Cheat-Day Mouse", "mob_mouse", SLIPPERY, "Just one little cheat day.")
    private val minotaur = Mob("Lord Lactic", "mob_minotaur", ARMORED, "I AM THE BURN.", bossTraits)

    private val sprite = Mob("Sugar Sprite", "mob_sprite", FLYING, "Just one more cookie!")
    private val wolf = Mob("Doubt Wolf", "mob_wolf", HEAVY, "Nobody will notice if you quit.", setOf(ENRAGE))
    private val moth = Mob("Moth of Meh", "mob_moth", FLYING, "Meh.")
    private val lizard = Mob("Lounge Lizard", "mob_lizard", SLIPPERY, "Why sweat when you can lounge?")
    private val shaman = Mob("Excuse Shaman", "mob_shaman", ARMORED, "The stars say: skip it.", setOf(REGEN))
    private val orc = Mob("Gravity Orc", "mob_orc", HEAVY, "Down is easy. Up is mine.", setOf(GUARD))
    private val sloth = Mob("Iron Sloth", "mob_franken", SLIPPERY, "SLOW... AND... STEADY... LOSES.", bossTraits + REGEN)

    private val drake = Mob("Frost Drake", "mob_drake", FLYING, "Too cold to train today.", setOf(ENRAGE))
    private val ogre = Mob("Plateau Ogre", "mob_ogre", HEAVY, "You will never get past me.", setOf(GUARD))
    private val wasp = Mob("Buzz Kill", "mob_wasp", FLYING, "Fun's over.")
    private val warthog = Mob("Wont Warthog", "mob_warthog", ARMORED, "Won't. Can't. Shan't.", setOf(ENRAGE))
    private val alien = Mob("Apathy Alien", "mob_alien", SLIPPERY, "Effort is illogical.", setOf(REGEN))
    private val knight = Mob("Rust Knight", "mob_knight", ARMORED, "I used to train. Once.", setOf(GUARD))
    private val dragon = Mob("Plateau Dragon", "mob_dragon", FLYING, "NO ONE CLIMBS HIGHER.", bossTraits + GUARD)

    private val ghoul = Mob("Overtime Ghoul", "mob_ghoul", HEAVY, "No time. Never any time.", setOf(REGEN))
    private val golem = Mob("Grind Golem", "mob_golem", ARMORED, "REST IS A MALFUNCTION.", bossTraits + GUARD)

    private val reaper = Mob("Skip-Day Reaper", "mob_reaper", ARMORED, "You missed one. Miss another.", setOf(ENRAGE))
    private val lunar = Mob("Midnight Lurker", "mob_lunar", FLYING, "Stay up late. Sleep in.", setOf(REGEN))
    private val titan = Mob("Titan of Tomorrow", "mob_titan", FLYING, "TOMORROW NEVER COMES.", bossTraits + REGEN)

    /** Weekly raid bosses, one a week in turn. */
    val raidBosses: List<Mob> = listOf(troll, minotaur, sloth, dragon, golem, titan)

    /**
     * The story, zone by zone. Each stage lists its monsters in the order they appear; the last
     * one is the stage's namesake. Moves done standing and on the floor are kept together so the
     * phone has to be moved at most once per stage.
     */
    private val lineups: List<List<Mob>> = listOf(
        listOf(goblin, imp), listOf(rat, boar), listOf(sheep, imp, goblin), listOf(rabbit, boar, rat),
        listOf(imp, sheep, boar), listOf(goblin, imp, rabbit, boar), listOf(goblin, imp, troll),

        listOf(bat, zombie), listOf(mouse, skeleton, pig), listOf(vampire, zombie, bat), listOf(pig, mouse, skeleton),
        listOf(zombie, vampire, skeleton, pig), listOf(bat, vampire, mouse, skeleton), listOf(skeleton, pig, mouse, minotaur),

        listOf(sprite, wolf, moth), listOf(lizard, shaman, lizard), listOf(moth, orc, sprite),
        listOf(shaman, lizard, wolf, moth), listOf(orc, wolf, sprite, shaman), listOf(lizard, shaman, orc, wolf),
        listOf(shaman, pig, lizard, sloth),

        listOf(wasp, ogre, drake), listOf(alien, knight, warthog), listOf(drake, wasp, ogre),
        listOf(warthog, alien, knight, alien), listOf(ogre, drake, knight, warthog), listOf(alien, knight, wasp, ogre),
        listOf(wasp, ogre, drake, dragon),

        listOf(ghoul, wasp, orc), listOf(skeleton, alien, knight), listOf(ghoul, drake, wolf, moth),
        listOf(knight, lizard, shaman, mouse), listOf(orc, ghoul, warthog, alien), listOf(skeleton, shaman, ghoul, drake),
        listOf(knight, alien, warthog, golem),

        listOf(lunar, ghoul, vampire), listOf(reaper, alien, knight), listOf(lunar, ogre, bat, wolf),
        listOf(reaper, lizard, knight, pig), listOf(ghoul, lunar, reaper, alien), listOf(knight, reaper, lunar, ogre, drake),
        listOf(reaper, alien, lunar, ghoul, titan),
    )

    /** Stages written by hand. Past these the story keeps going with generated ones. */
    val AUTHORED_STAGES = lineups.size

    /** Longest a stage gets, in sets, so late fights stay a workout rather than a marathon. */
    private const val MAX_EFFORT = 6.4f

    fun isBossStage(id: Int): Boolean = id % STAGES_PER_ZONE == 0

    fun zoneOf(stageId: Int): Int = (stageId - 1) / STAGES_PER_ZONE + 1

    /** How many times the hero has been round all six zones before reaching zone [number]. */
    private fun lap(number: Int): Int = (number - 1) / zones.size

    private val numerals = listOf("", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X")

    /** Zone [number], counted from 1 without end: the six zones come round again, renamed. */
    fun zone(number: Int): Zone {
        val base = zones[(number - 1).mod(zones.size)]
        val lap = lap(number)
        val suffix = numerals.getOrElse(lap) { " ${lap + 1}" }
        return base.copy(id = number, name = base.name + suffix)
    }

    /** Total work in a story stage, in sets. Stages get longer up to a cap; bosses longer still. */
    fun stageEffort(id: Int, boss: Boolean = isBossStage(id)): Float =
        (0.9f + 0.13f * (id - 1)).coerceAtMost(MAX_EFFORT) * if (boss) 1.3f else 1f

    /** Splits [total] effort across [mobs]: a boss takes close to half, a namesake a bit extra. */
    private fun waves(mobs: List<Mob>, total: Float, boss: Boolean): List<Wave> {
        val weights = mobs.indices.map { i ->
            when {
                i < mobs.lastIndex -> 1f
                boss -> 0.82f * (mobs.size - 1)
                else -> 1.3f
            }
        }
        val sum = weights.sum()
        return mobs.mapIndexed { i, mob -> Wave(mob, total * weights[i] / sum, boss && i == mobs.lastIndex) }
    }

    /** Every monster that appears in the written story, in order of first appearance. */
    val roster: List<Mob> = lineups.flatten().distinct()

    private val bosses = lineups.filterIndexed { i, _ -> isBossStage(i + 1) }.map { it.last() }
    private val minions = roster - bosses.toSet()

    private fun Mob.standing(): Boolean = !type.weak.floor

    /** A tougher cousin of a monster the hero already knows, for the generated zones. */
    private fun elite(mob: Mob, rng: Random): Mob {
        val extra = listOf(GUARD, ENRAGE, REGEN).filter { it !in mob.traits }
        if (extra.isEmpty()) return mob
        return mob.copy(name = "Elite ${mob.name.substringAfterLast(' ')}", traits = mob.traits + extra[rng.nextInt(extra.size)])
    }

    /**
     * A lineup for a stage beyond the written story. It is drawn from the stage number alone,
     * so the same stage always holds the same monsters.
     */
    private fun generatedLineup(id: Int): List<Mob> {
        val rng = Random(id * 7919L + 13)
        val zone = zoneOf(id)
        val boss = if (isBossStage(id)) bosses[(zone - 1 + lap(zone)).mod(bosses.size)] else null
        val count = if (boss != null) 4 else 4 + rng.nextInt(2)
        // Two postures at most, with the second matching the boss so the phone moves once.
        val second = boss?.standing() ?: rng.nextBoolean()
        val first = if (rng.nextInt(3) == 0) second else !second
        val eliteChance = (0.2f + 0.1f * lap(zone)).coerceAtMost(0.6f)
        val picked = mutableListOf<Mob>()
        repeat(count) { i ->
            val options = minions.filter { it.standing() == (if (i < count / 2) first else second) && it != picked.lastOrNull() }
            val mob = options[rng.nextInt(options.size)]
            picked += if (rng.nextFloat() < eliteChance) elite(mob, rng) else mob
        }
        return picked + listOfNotNull(boss)
    }

    private val built = java.util.concurrent.ConcurrentHashMap<Int, Stage>()

    /** Story stage [id], counted from 1 without end. */
    fun stage(id: Int): Stage = built.getOrPut(id) {
        require(id >= 1) { "no stage $id" }
        val boss = isBossStage(id)
        val mobs = if (id <= lineups.size) lineups[id - 1] else generatedLineup(id)
        Stage(id = id, zone = zoneOf(id), waves = waves(mobs, stageEffort(id, boss), boss), isBoss = boss)
    }

    /** The written story, for callers that want to walk it. */
    val stages: List<Stage> get() = (1..AUTHORED_STAGES).map(::stage)

    // Running totals of the work and reward in every stage before a given one, grown on demand.
    private val effortBefore = mutableListOf(0f)
    private val xpBefore = mutableListOf(0)

    @Synchronized
    private fun totalsBefore(level: Int): Pair<Float, Int> {
        val n = level.coerceAtLeast(1)
        while (effortBefore.size < n) {
            val id = effortBefore.size
            effortBefore += effortBefore.last() + stageEffort(id)
            xpBefore += xpBefore.last() + (20 + 6 * id) * if (isBossStage(id)) 2 else 1
        }
        return effortBefore[n - 1] to xpBefore[n - 1]
    }

    /**
     * Damage of one plain rep for a hero who has kept pace with the story up to [level]. Monster
     * health is sized against this, so stats only help a hero who trains beyond the story.
     */
    fun parDamage(level: Int): Float = 10f + 2f * (parStatLevel(level) - 1f)

    /** The stat level, fractions included, of a hero who has kept pace with the story up to [level]. */
    fun parStatLevel(level: Int): Float {
        val statXp = totalsBefore(level).first * Progression.STAT_PER_SET / Exercise.entries.size
        return 1f + sqrt(statXp / 5f)
    }

    /** The hero level the story expects at stage [level]; used to size monster attacks. */
    fun parHeroLevel(level: Int): Int {
        val (effort, xp) = totalsBefore(level)
        return Progression.levelFor((effort * Progression.XP_PER_SET).toInt() + xp)
    }

    private val dailyTitles = listOf("Rogue", "Feral", "Ancient", "Cursed", "Gilded", "Restless")

    /** Monsters the hero has met by story stage [level] that are fought in one posture. */
    private fun pool(level: Int, standing: Boolean): List<Mob> {
        val seen = lineups.take(level.coerceAtLeast(2)).flatten().distinct()
        return seen.filter { it !in bosses && it.standing() == standing }
    }

    /**
     * One bonus fight per day: two monsters the hero has met, then one of them grown into a boss
     * with a new type. Sized for the stage the hero is on.
     */
    fun dailyBoss(day: Long, level: Int): Stage {
        val rng = Random(day * 31 + 7)
        val standing = rng.nextBoolean()
        val pool = pool(level, standing)
        val base = pool[rng.nextInt(pool.size)]
        val type = MonsterType.entries.filter { it.weak.floor != standing }.let { it[rng.nextInt(it.size)] }
        val title = dailyTitles[rng.nextInt(dailyTitles.size)]
        val boss = Mob("$title ${base.name.substringAfterLast(' ')}", base.art, type, "Today, you are mine.", setOf(ENRAGE, SHIFTER))
        val helpers = List(2) { pool[rng.nextInt(pool.size)] }
        return Stage(
            id = Stage.DAILY_ID,
            zone = rng.nextInt(zones.size) + 1,
            waves = waves(helpers + boss, stageEffort(level, boss = true), boss = true),
            isBoss = true,
            kind = StageKind.DAILY,
            level = level,
            goldReward = 60 + 12 * level,
            xpReward = 40 + 8 * level,
        )
    }

    const val GAUNTLET_UNLOCK_STAGE = STAGES_PER_ZONE
    const val GAUNTLET_WAVES = 50
    private const val GAUNTLET_BLOCK = 5

    /**
     * Endless mode: monsters keep coming, each a little tougher, until the hero falls. They come
     * in blocks of five that share a posture, each block ending in a boss.
     */
    fun gauntlet(seed: Long, level: Int): Stage {
        val rng = Random(seed)
        val startStanding = rng.nextBoolean()
        val waves = List(GAUNTLET_WAVES) { i ->
            val standing = (i / GAUNTLET_BLOCK) % 2 == 0 == startStanding
            val bossWave = i % GAUNTLET_BLOCK == GAUNTLET_BLOCK - 1
            val effort = 0.4f + 0.04f * i
            if (bossWave) {
                val options = bosses.filter { it.standing() == standing }
                Wave(options[rng.nextInt(options.size)], effort * 1.5f, boss = true)
            } else {
                val options = pool(level, standing)
                Wave(options[rng.nextInt(options.size)], effort)
            }
        }
        return Stage(
            id = Stage.GAUNTLET_ID, zone = rng.nextInt(zones.size) + 1, waves = waves, isBoss = false,
            kind = StageKind.GAUNTLET, level = level, goldReward = 0, xpReward = 0,
        )
    }

    val trainingDummy = Monster(
        name = "Training Dummy", art = "mob_dummy", maxHp = Int.MAX_VALUE, attack = 0,
        attackIntervalMs = Long.MAX_VALUE, type = ARMORED, taunt = "Hit me with your best rep.",
    )

    // ---- Relics --------------------------------------------------------------------------

    const val RELIC_GAUNTLETS = "iron_gauntlets"
    const val RELIC_BOOTS = "quake_boots"
    const val RELIC_BELT = "ember_belt"
    const val RELIC_BAND = "storm_band"
    const val RELIC_CHARM = "heart_charm"
    const val RELIC_PLATE = "titan_plate"
    const val RELIC_HOURGLASS = "combo_hourglass"
    const val RELIC_COIN = "lucky_coin"
    const val RELIC_LENS = "crit_lens"
    const val RELIC_WIND = "second_wind"
    const val RELIC_DRUM = "war_drum"
    const val RELIC_BRACER = "guard_bracer"

    val relics = listOf(
        Relic(RELIC_GAUNTLETS, "Iron Gauntlets", "r_gauntlets", "Push-ups hit 25% harder", 150),
        Relic(RELIC_BOOTS, "Quake Boots", "r_boots", "Squats hit 25% harder", 150),
        Relic(RELIC_BELT, "Ember Belt", "r_belt", "Sit-ups hit 25% harder", 150),
        Relic(RELIC_BAND, "Storm Band", "r_band", "Jumping jacks hit 25% harder", 150),
        Relic(RELIC_CHARM, "Heart Charm", "r_charm", "+40 max HP", 200),
        Relic(RELIC_HOURGLASS, "Combo Hourglass", "r_hourglass", "Combos last 1.5s longer", 250),
        Relic(RELIC_COIN, "Lucky Coin", "r_coin", "+25% gold from battles", 300),
        Relic(RELIC_WIND, "Second Wind", "r_wind", "Heal twice as much between monsters", 350),
        Relic(RELIC_LENS, "Focus Lens", "r_lens", "Perfect reps deal double damage", 400),
        Relic(RELIC_BRACER, "Guard Bracer", "r_bracer", "Monster hits hurt 20% less", 450),
        Relic(RELIC_DRUM, "War Drum", "r_drum", "Power strikes charge in 6 reps", 500),
        Relic(RELIC_PLATE, "Titan Plate", "r_plate", "+80 max HP", 600),
    )

    fun exerciseRelic(ex: Exercise): String = when (ex) {
        PUSHUP -> RELIC_GAUNTLETS
        SQUAT -> RELIC_BOOTS
        SITUP -> RELIC_BELT
        JACK -> RELIC_BAND
    }

    // ---- Wardrobe ------------------------------------------------------------------------
    // Index order matches the layer tables in tools/lpc/build.py.

    val bodyNames = listOf("Masculine", "Feminine")
    val hairNames = listOf("Short", "Long", "Mohawk", "Bob", "Afro", "Spiked", "Pixie", "Curly", "Bald")

    private fun bossOf(zone: Int) = Unlock.Boss(zone * STAGES_PER_ZONE)

    val cosmetics: List<Cosmetic> = listOf(
        Cosmetic("o_tank", Slot.OUTFIT, 0, "Gym Tank", Unlock.Free),
        Cosmetic("o_gi", Slot.OUTFIT, 1, "Dojo Gi", Unlock.Level(3)),
        Cosmetic("o_sweater", Slot.OUTFIT, 2, "Cozy Sweater", Unlock.Gold(120)),
        Cosmetic("o_armor", Slot.OUTFIT, 3, "Knight Plate", bossOf(1)),
        Cosmetic("o_leather", Slot.OUTFIT, 4, "Leather Armor", Unlock.Gold(200)),
        Cosmetic("o_ninja", Slot.OUTFIT, 5, "Shadow Garb", bossOf(3)),
        Cosmetic("o_champ", Slot.OUTFIT, 6, "Champion Gold", bossOf(6)),

        Cosmetic("a_none", Slot.ACCESSORY, 0, "None", Unlock.Free),
        Cosmetic("a_band", Slot.ACCESSORY, 1, "Headband", Unlock.Free),
        Cosmetic("a_bandana", Slot.ACCESSORY, 2, "Bandana", Unlock.Gold(60)),
        Cosmetic("a_cap", Slot.ACCESSORY, 3, "Leather Cap", Unlock.Gold(100)),
        Cosmetic("a_crown", Slot.ACCESSORY, 4, "Titan Crown", bossOf(6)),
        Cosmetic("a_helm", Slot.ACCESSORY, 5, "Horned Helm", bossOf(1)),
        Cosmetic("a_hood", Slot.ACCESSORY, 6, "Shadow Hood", Unlock.Level(5)),
        Cosmetic("a_wizard", Slot.ACCESSORY, 7, "Wizard Hat", Unlock.Level(10)),

        Cosmetic("w_fists", Slot.WEAPON, 0, "Bare Fists", Unlock.Free),
        Cosmetic("w_dagger", Slot.WEAPON, 1, "Dagger", Unlock.Free, "Push-ups +10% damage"),
        Cosmetic("w_sword", Slot.WEAPON, 2, "Longsword", Unlock.Level(2), "Combos last 0.5s longer"),
        Cosmetic("w_axe", Slot.WEAPON, 3, "War Axe", Unlock.Gold(250), "Squats +10% damage"),
        Cosmetic("w_mace", Slot.WEAPON, 4, "Mace", Unlock.Level(4), "Sit-ups +10% damage"),
        Cosmetic("w_staff", Slot.WEAPON, 5, "Storm Staff", bossOf(2), "Jumping jacks +10% damage"),
        Cosmetic("w_saber", Slot.WEAPON, WEAPON_SABER, "Saber", Unlock.Level(8), "All moves +5% damage"),
        Cosmetic("w_flail", Slot.WEAPON, WEAPON_FLAIL, "Flail", bossOf(4), "Power strikes hit 4x instead of 3x"),
        Cosmetic("w_scythe", Slot.WEAPON, WEAPON_SCYTHE, "Reaper Scythe", bossOf(5), "Power strikes heal 5% HP"),
    )

    fun cosmetics(slot: Slot): List<Cosmetic> = cosmetics.filter { it.slot == slot }

    /** The exercise a weapon favours, by weapon index. */
    fun weaponExercise(weapon: Int): Exercise? = when (weapon) {
        1 -> PUSHUP
        3 -> SQUAT
        4 -> SITUP
        WEAPON_STAFF -> JACK
        else -> null
    }

    const val WEAPON_SWORD = 2
    const val WEAPON_STAFF = 5
    const val WEAPON_SCYTHE = 6
    const val WEAPON_FLAIL = 7
    const val WEAPON_SABER = 8

    // ---- Trophies ------------------------------------------------------------------------

    private fun GameSave.reps(): Int = totalReps.values.sum()
    private fun GameSave.bossesBeaten(): Int = stageStars.count { (id, stars) -> isBossStage(id) && stars > 0 }
    private fun GameSave.cleared(): Int = stageStars.count { it.value > 0 }

    val trophies: List<Trophy> = listOf(
        Trophy("first_win", "First Blood", "Win a battle", "ic_sword", 1, 30) { it.battlesWon },
        Trophy("reps_100", "Warmed Up", "Do 100 reps", "ic_bolt", 100, 50) { it.reps() },
        Trophy("reps_1000", "Thousand Club", "Do 1,000 reps", "ic_bolt", 1000, 250) { it.reps() },
        Trophy("reps_5000", "Unstoppable", "Do 5,000 reps", "ic_bolt", 5000, 800) { it.reps() },
        Trophy("pushups", "Iron Arms", "Do 200 push-ups", "ex_pushup", 200, 150) { it.totalReps[PUSHUP] ?: 0 },
        Trophy("squats", "Quake Legs", "Do 300 squats", "ex_squat", 300, 150) { it.totalReps[SQUAT] ?: 0 },
        Trophy("situps", "Core of Steel", "Do 250 sit-ups", "ex_situp", 250, 150) { it.totalReps[SITUP] ?: 0 },
        Trophy("jacks", "Storm Caller", "Do 500 jumping jacks", "ex_jack", 500, 150) { it.totalReps[JACK] ?: 0 },
        Trophy("perfect_100", "Form Check", "Land 100 perfect reps", "ic_star", 100, 150) { it.totalPerfects },
        Trophy("combo_20", "In The Zone", "Reach a 20x combo", "ic_flame", 20, 100) { it.bestCombo },
        Trophy("streak_3", "Habit Forming", "Train 3 days in a row", "ic_flame", 3, 60) { it.bestStreak },
        Trophy("streak_7", "Full Week", "Train 7 days in a row", "ic_flame", 7, 200) { it.bestStreak },
        Trophy("streak_30", "Iron Will", "Train 30 days in a row", "ic_flame", 30, 1000) { it.bestStreak },
        Trophy("slayer_50", "Monster Slayer", "Defeat 50 monsters", "ic_skull", 50, 100) { it.monstersDefeated },
        Trophy("slayer_300", "Exterminator", "Defeat 300 monsters", "ic_skull", 300, 400) { it.monstersDefeated },
        Trophy("boss_1", "Off The Sofa", "Beat the first boss", "ic_trophy", 1, 100) { it.bossesBeaten() },
        Trophy("boss_3", "Boss Hunter", "Beat 3 zone bosses", "ic_trophy", 3, 300) { it.bossesBeaten() },
        Trophy("boss_6", "Tomorrow Is Today", "Beat every zone boss", "ic_trophy", 6, 1000) { it.bossesBeaten() },
        Trophy("boss_12", "Second Lap", "Beat 12 zone bosses", "ic_trophy", 12, 2000) { it.bossesBeaten() },
        Trophy("stage_25", "Deep In", "Clear 25 stages", "ic_map", 25, 300) { it.cleared() },
        Trophy("stage_100", "Century", "Clear 100 stages", "ic_map", 100, 1500) { it.cleared() },
        Trophy("stars_60", "Star Collector", "Earn 60 stars", "ic_star", 60, 300) { it.stageStars.values.sum() },
        Trophy("gauntlet_10", "Gauntlet Runner", "Reach wave 10 in the Gauntlet", "ic_tower", 10, 150) { it.bestGauntlet },
        Trophy("gauntlet_25", "Last One Standing", "Reach wave 25 in the Gauntlet", "ic_tower", 25, 600) { it.bestGauntlet },
        Trophy("log_1", "Gym Rat", "Log a workout", "ic_dumbbell", 1, 50) { it.workoutsLogged },
        Trophy("log_25", "Regular", "Log 25 workouts", "ic_dumbbell", 25, 400) { it.workoutsLogged },
        Trophy("pr_10", "Record Breaker", "Set 10 personal records", "ic_up", 10, 300) { it.recordsSet },
        Trophy("raid_1", "Raid Leader", "Defeat a weekly raid boss", "ic_skull", 1, 150) { it.raidsWon },
        Trophy("raid_8", "Warlord", "Defeat 8 weekly raid bosses", "ic_skull", 8, 1000) { it.raidsWon },
    )
}
