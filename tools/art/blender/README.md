# 3D art pipeline

Heroes, monsters, items and rewards are low-poly 3D models rendered in Blender (Cycles) to
transparent WebP frames under `app/src/main/res/drawable-nodpi`. `pack.py` also writes
`ui/components/Strips.kt`, the index of animation strips the app plays.

## Sources (all CC0)

- Heroes: KayKit Character Pack: Adventurers by Kay Lousberg
- Monsters: Quaternius Ultimate Monsters
- Icons: Quaternius RPG Items, Platformer Game, Medieval Weapons and Survival packs (glTF)

## Run

```
pip install bpy pillow
export KAYKIT_ADVENTURERS=/path/to/kaykit_character_pack_adventures
export QUATERNIUS_MONSTERS="/path/to/Ultimate Monsters"
export QUATERNIUS_GLB=/path/to/glb        # holds rpg_items_pack, platformer_game_pack, ...

python3 heroes.py out/heroes && python3 monsters.py out/monsters
for j in out/heroes/*.json out/monsters/*.json; do python3 -I sprite.py -- "$j"; done
python3 pack.py out ../../../app

python3 icons.py out/icons 256 40
for j in out/icons/*.json; do python3 -I sprite.py -- "$j"; done
python3 pack_icons.py out/icons/png ../../../app
```

`sprite.py` reads one JSON job (model, props, camera, lighting, frames) and renders it.
A full hero and monster batch takes a few hours on CPU.
