"""Writes one sprite job per monster. usage: monsters.py outdir"""
import json, sys, os
U = os.environ["QUATERNIUS_MONSTERS"].rstrip("/") + "/"
# art key -> model. Names in GameData follow these models.
M = {
    "mob_goblin": "Blob/GreenBlob", "mob_imp": "Flying/Pigeon", "mob_boar": "Blob/PinkBlob", "mob_rat": "Big/Monkroose",
    "mob_sheep": "Blob/Chicken", "mob_rabbit": "Big/Bunny", "mob_troll": "Big/Yeti",
    "mob_bat": "Flying/Goleling", "mob_vampire": "Flying/Ghost", "mob_zombie": "Big/Orc_Skull", "mob_skeleton": "Flying/Ghost_Skull",
    "mob_pig": "Blob/Dog", "mob_mouse": "Blob/Cat", "mob_minotaur": "Big/Demon",
    "mob_sprite": "Flying/Hywirl", "mob_wolf": "Big/BlueDemon", "mob_moth": "Flying/Glub", "mob_lizard": "Big/Dino",
    "mob_shaman": "Big/Tribal", "mob_orc": "Big/Orc", "mob_franken": "Big/MushroomKing",
    "mob_drake": "Flying/Dragon", "mob_ogre": "Big/Frog", "mob_wasp": "Flying/Armabee", "mob_warthog": "Big/Cactoro",
    "mob_alien": "Big/Alien", "mob_knight": "Big/Ninja", "mob_dragon": "Flying/Dragon_Evolved",
    "mob_ghoul": "Big/Fish", "mob_golem": "Flying/Goleling_Evolved",
    "mob_reaper": "Flying/Squidle", "mob_lunar": "Blob/Wizard", "mob_titan": "Flying/Alpaking_Evolved",
    "mob_dummy": "Blob/Mushnub",
}
def acts(cat):
    if cat == "Flying": return "Flying_Idle", ["Punch", "Headbutt"], "HitReact"
    if cat == "Blob": return "Idle", ["Bite_Front"], "HitRecieve"
    return "Idle", ["Weapon", "Punch"], "HitReact"
if __name__ == "__main__":
    out = sys.argv[1]; os.makedirs(out, exist_ok=True)
    for art, m in M.items():
        cat = m.split('/')[0]; idle, atk, hit = acts(cat)
        model = U + cat + "/glTF/" + m.split('/')[1] + ".gltf"
        names = [x['name'] for x in json.load(open(model))['animations']]
        a = next(x for x in atk if x in names)
        fr = [[idle, f] for f in (0, 0.25, 0.5, 0.75)] + [[a, f] for f in (0.3, 0.5, 0.75)] + [[hit, 0.4]] + [["Death", f] for f in (0.45, 0.85)]
        j = dict(model=model, out=out + "/png", name=art, res=384, samples=40, yaw=35, pitch=10, exposure=-0.3,
                 frames=fr, bounds_n=8, auto_ground=True, pad=1.45 if cat == "Blob" else 1.12)
        json.dump(j, open(f"{out}/{art}.json", "w"))
# frame index map, mirrored in the app: idle 0-3, attack 4-6, hit 7, death 8-9
