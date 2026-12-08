# BuffUp

**Your reps are your weapons.** BuffUp is an Android game where you fight monsters with real
push-ups, squats, sit-ups and jumping jacks. The camera counts every rep on-device; each one lands
a hit.

<p>
  <img src="docs/screens/home.png" width="150" alt="Home">
  <img src="docs/screens/briefing.png" width="150" alt="Boss briefing">
  <img src="docs/screens/battle.png" width="150" alt="Battle">
  <img src="docs/screens/rest.png" width="150" alt="Breather between monsters">
  <img src="docs/screens/victory.png" width="150" alt="Victory">
</p>
<p>
  <img src="docs/screens/fitness.png" width="150" alt="Fitness test">
  <img src="docs/screens/map.png" width="150" alt="Map">
  <img src="docs/screens/hero.png" width="150" alt="Hero">
  <img src="docs/screens/trophies.png" width="150" alt="Trophies">
  <img src="docs/screens/wardrobe.png" width="150" alt="Wardrobe">
</p>

## Install

Grab the latest APK from [Releases](../../releases) on an Android 8.0+ phone and open it.
Pick the `arm64` file unless your phone is old; the plain `.apk` works everywhere.

## How it plays

1. Prop the phone up, step back until your whole body is in frame.
2. A stage is a lineup of monsters, fought one after another. Every rep damages the one in
   front of you.
3. Each monster is weak to one move. The game switches to it for you and says so out loud, so
   you never have to walk back to the phone.
4. Keep a rhythm to build a **combo** (up to +50% damage). Go deep for a **perfect** rep (1.5x).
5. Reps fill the **power meter**. When it is full, your next rep is a triple-damage power strike
   that also cancels the monster's attack.
6. The monster charges an attack while you rest. Reps knock the charge back.
7. Between monsters you get a short **breather** and some health back. It is longer when the
   next monster needs the phone moved between standing and the floor.
8. Win for gold, XP and up to three stars. Lose and you still keep the XP from your reps.

### Fights that fit you

BuffUp starts with a **fitness test**: 30 seconds of each move, counted by the camera (or pick
a level and skip it). What you managed in those 30 seconds is one *set*, and everything is
measured in sets:

- A monster's health is a number of sets, so a beginner and an athlete are asked for the same
  effort, just not the same rep count.
- Moves you can do fewer of hit harder. A set of push-ups and a set of jumping jacks deal the
  same damage.
- XP and stat growth follow effort too, so everyone levels at the same pace.

On top of that a **challenge rating** drifts up after comfortable wins and eases off after
losses. You can nudge it by hand or retake the test from the Hero tab.

Power cannot be ground out: stats are capped by how far you are in the story, and free
training pays a fraction of what a fight does.

### Monster types

Every monster has a type. One exercise is super effective against it, one is resisted.

| Type | Super effective (x1.5) | Resisted (x0.5) |
| --- | --- | --- |
| Flyer | Jumping jacks | Sit-ups |
| Heavy | Squats | Jumping jacks |
| Armored | Push-ups | Squats |
| Slippery | Sit-ups | Push-ups |

Some monsters also have traits:

- **Shape-shifter** (bosses): swaps type every 20 seconds. Types pair up by posture
  (Flyer and Heavy standing, Armored and Slippery on the floor), so you never have to move the phone.
- **Regenerates**: heals whenever you stop moving.
- **Enrages**: attacks faster below 30% HP.
- **Guarded**: blocks half of every hit until your combo reaches 4.

### Also in the game

- **A story without an end**: 42 written stages over six zones, each zone closing with a boss,
  then generated zones with elite monsters for as long as you keep going
- **Daily reasons to show up**: a daily boss, three daily quests, a chest that grows with your
  streak, and a weekly activity chart
- **The Gauntlet**: an endless run of monsters, each tougher than the last, with a record to beat
- **Gym log**: sets of weight × reps, reps, time or distance for 60+ moves plus your own,
  ticks with a rest timer, a draft that survives closing the app, past workouts you can fix,
  personal records and a progress chart per lift. Logged sets count toward the daily goal,
  your stats and the raid boss.
- **Trophies** for lifetime milestones
- **Four stats** (Strength, Legs, Core, Stamina) that level up with the matching exercise
- **Hero customization**: body, skin, hair, outfits, headgear and weapons. Some are bought with
  gold, some drop from bosses, some unlock by level. Weapons carry a small perk.
- A **relic shop** with permanent upgrades
- **Free training** against a dummy when you just want to practice
- **Animated** hero and monsters: they breathe, blink, lunge, recoil, celebrate and fall
- **Voice coach** that calls out reps, the next monster and its weak move, type changes and
  warnings, so you never need to look

Video is analysed on the phone and never recorded or uploaded.

## How rep counting works

[ML Kit Pose Detection](https://developers.google.com/ml-kit/vision/pose-detection) gives body
landmarks for each camera frame. `RepCounter` turns them into one "depth" number per exercise
(0 = rest, 1 = full rep) and counts a rep when depth rises past an enter line and returns below
an exit line; the gap between the two prevents double counts. Depth is measured from where you
actually rest, and if you keep stopping just short of the enter line in a steady rhythm the line
moves down to meet you (within a floor), so a camera angle or a shorter range doesn't eat reps.
A missed or phantom rep is one tap on **+** or **-** during a fight.

| Exercise | Depth signal | Best camera position |
| --- | --- | --- |
| Push-up | Elbow bend, or shoulder drop toward the hands | Floor level, side-on |
| Squat | Hip height above the knee, in shin lengths | Front or side, whole body |
| Sit-up | Angle between torso and thighs | Floor level, side-on |
| Jumping jack | How high both arms are raised | Front, whole body |

## Build

Requires JDK 17+ and the Android SDK (platform 37).

```sh
./gradlew assembleDebug            # APKs in app/build/outputs/apk/debug
./gradlew testDebugUnitTest        # rep counting, game rules, art checks, every screen composes
./gradlew testDebugUnitTest -Pscreens   # also writes screen renders to app/build/screens
```

To publish a release, push a `v*` tag or run the **Release** workflow with a tag name. If
`docs/releases/<tag>.md` exists it becomes the release notes.

Builds are signed with `keystore/buffup-shared.jks`, a key that is public on purpose so
sideloaded builds can update each other. Swap in a private key before shipping to a store.

## Code map

| Path | What lives there |
| --- | --- |
| `app/src/main/java/com/buffup/app/game` | Pure game rules: battle, difficulty, progression, quests, content |
| `app/src/main/java/com/buffup/app/pose` | Camera, pose detection, rep counting |
| `app/src/main/java/com/buffup/app/ui` | Compose screens, pixel widgets, theme |
| `tools/lpc`, `tools/scenes`, `tools/sprites` | Build the art (see below) |

## Art

| What | Source | Made by |
| --- | --- | --- |
| Hero layers and monsters | [Universal LPC Spritesheet Character Generator](https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator) | `tools/lpc/build.py` |
| Backdrops | Seven CC0 packs by Ansimuz on opengameart.org | `tools/scenes/build.py` |
| Icons, pictograms, relics | Drawn or generated in code | `tools/sprites/generate.py` |

The hero is composited in the app from LPC layer strips (body, outfit, hair, headgear, weapon),
so every combination works. Monsters are LPC creatures flattened at build time. Both use LPC's
own frames: slash to attack, spellcast to celebrate, hurt to collapse.

To rebuild the art:

```sh
git clone --filter=blob:none --no-checkout \
    https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator lpc
python3 tools/lpc/build.py lpc          # fetches only the sheets it needs
python3 tools/scenes/build.py packs     # see the script for the pack URLs
python3 tools/sprites/generate.py
```

## Licences and credits

- **LPC sprites** are by many artists under CC-BY-SA 3.0, GPL 3.0 and/or OGA-BY 3.0. The full
  list is generated into `app/src/main/assets/lpc_credits.txt` and shown in the app under
  Hero → Settings → Credits. Anyone redistributing the art must keep that attribution and the
  same licences.
- **Backdrops**: Gothicvania Town, Gothicvania Church, Warped Caves, Mountain at Dusk, Forest
  Background, Magic Cliffs and Industrial Parallax Background by Ansimuz, CC0.
- **Relic icons**: generated with a port of ZzSprite by Frank Force, MIT.
- **Fonts**: Lilita One and Nunito, SIL Open Font License.
- Licence texts are in `licenses/`.
