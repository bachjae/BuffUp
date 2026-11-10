# BuffUp

**Your reps are your weapons.** BuffUp is an Android game where you fight monsters with real
push-ups, squats, sit-ups and jumping jacks. The camera counts every rep on-device; each one lands
a hit.

<p>
  <img src="docs/screens/home.png" width="150" alt="Home">
  <img src="docs/screens/map.png" width="150" alt="Map">
  <img src="docs/screens/briefing.png" width="150" alt="Boss briefing">
  <img src="docs/screens/battle.png" width="150" alt="Battle">
  <img src="docs/screens/victory.png" width="150" alt="Victory">
  <img src="docs/screens/wardrobe.png" width="150" alt="Wardrobe">
</p>

## Install

Grab the latest APK from [Releases](../../releases) on an Android 8.0+ phone and open it.
Pick the `arm64` file unless your phone is old; the plain `.apk` works everywhere.

## How it plays

1. Prop the phone up, step back until your whole body is in frame.
2. Pick a move. Every rep damages the monster.
3. Keep a rhythm to build a **combo** (up to +50% damage). Go deep for a **perfect** rep (1.5x).
4. Reps fill the **power meter**. When it is full, your next rep is a triple-damage power strike
   that also cancels the monster's attack.
5. The monster charges an attack while you rest. Reps knock the charge back.
6. Win for gold, XP and up to three stars. Lose and you still keep the XP from your reps.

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
- **Regenerates**: heals if you stop for five seconds.
- **Enrages**: attacks faster below 30% HP.

### Also in the game

- **15 stages** over three zones, each ending in a boss, plus a **daily boss** scaled to your level
- **Four stats** (Strength, Legs, Core, Stamina) that level up with the matching exercise
- **Hero customization**: body, skin, hair, outfits, headgear and weapons. Some are bought with
  gold, some drop from bosses, some unlock by level. Weapons carry a small perk.
- **Daily quests**, day **streaks**, and a **relic shop** with permanent upgrades
- **Free training** against a dummy when you just want reps
- **Animated** hero and monsters: they breathe, blink, lunge, recoil, celebrate and fall
- **Voice coach** that calls out reps, type changes and warnings, so you never need to look

Video is analysed on the phone and never recorded or uploaded.

## How rep counting works

[ML Kit Pose Detection](https://developers.google.com/ml-kit/vision/pose-detection) gives body
landmarks for each camera frame. `RepCounter` turns them into one "depth" number per exercise
(0 = rest, 1 = full rep) and counts a rep when depth rises past 0.7 and returns below 0.3; the gap
between the two thresholds prevents double counts.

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
./gradlew testDebugUnitTest        # rep counting, game rules, every screen composes
./gradlew testDebugUnitTest -Pscreens   # also writes screen renders to app/build/screens
```

To publish a release, push a `v*` tag or run the **Release** workflow with a tag name.

Builds are signed with `keystore/buffup-shared.jks`, a key that is public on purpose so
sideloaded builds can update each other. Swap in a private key before shipping to a store.

## Code map

| Path | What lives there |
| --- | --- |
| `app/src/main/java/com/buffup/app/game` | Pure game rules: battle, progression, quests, content |
| `app/src/main/java/com/buffup/app/pose` | Camera, pose detection, rep counting |
| `app/src/main/java/com/buffup/app/ui` | Compose screens, pixel widgets, theme |
| `tools/lpc`, `tools/scenes`, `tools/sprites` | Build the art (see below) |

## Art

| What | Source | Made by |
| --- | --- | --- |
| Hero layers and monsters | [Universal LPC Spritesheet Character Generator](https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator) | `tools/lpc/build.py` |
| Backdrops | Four CC0 packs by Ansimuz on opengameart.org | `tools/scenes/build.py` |
| Icons, pictograms, relics | Drawn or generated in code | `tools/sprites/generate.py` |

The hero is composited in the app from LPC layer strips (body, outfit, hair, headgear, weapon),
so every combination works. Monsters are LPC creatures flattened at build time. Both use LPC's
own frames: slash to attack, spellcast to celebrate, hurt to collapse.

To rebuild the art:

```sh
git clone --filter=blob:none --no-checkout \
    https://github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator lpc
python3 tools/lpc/build.py lpc          # fetches only the sheets it needs
python3 tools/scenes/build.py packs     # see the script for the four pack URLs
python3 tools/sprites/generate.py
```

## Licences and credits

- **LPC sprites** are by many artists under CC-BY-SA 3.0, GPL 3.0 and/or OGA-BY 3.0. The full
  list is generated into `app/src/main/assets/lpc_credits.txt` and shown in the app under
  Hero → Settings → Credits. Anyone redistributing the art must keep that attribution and the
  same licences.
- **Backdrops**: Gothicvania Town, Warped Caves, Mountain at Dusk and Forest Background by
  Ansimuz, CC0.
- **Relic icons**: generated with a port of ZzSprite by Frank Force, MIT.
- **Fonts**: Lilita One and Nunito, SIL Open Font License.
- Licence texts are in `licenses/`.
