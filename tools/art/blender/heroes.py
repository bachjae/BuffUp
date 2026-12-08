"""Writes one sprite job per hero class x weapon. usage: heroes.py outdir [bounds]"""
import json, sys, os
K = os.environ["KAYKIT_ADVENTURERS"]
C, A = K + "/Characters/gltf/", K + "/Assets/gltf/"
CLASSES = {"knight": "Knight", "barbarian": "Barbarian", "mage": "Mage", "rogue": "Rogue"}
# weapon index -> (asset file, idle anim, attack anim, attack fractions, built-in prop per class)
W = {
    0: (None, "Unarmed_Idle", "Unarmed_Melee_Attack_Punch_A", [0.22, 0.42, 0.65], {}),
    1: ("dagger", "Idle", "1H_Melee_Attack_Stab", [0.25, 0.42, 0.65], {"rogue": "Knife"}),
    2: ("sword_1handed", "Idle", "1H_Melee_Attack_Chop", [0.43, 0.6, 0.78], {"knight": "1H_Sword"}),
    3: ("axe_1handed", "Idle", "1H_Melee_Attack_Slice_Diagonal", [0.35, 0.55, 0.75], {"barbarian": "1H_Axe"}),
    4: ("axe_2handed", "2H_Melee_Idle", "2H_Melee_Attack_Chop", [0.43, 0.62, 0.85], {"barbarian": "2H_Axe"}),
    5: ("staff", "Idle", "Spellcast_Shoot", [0.2, 0.4, 0.65], {"mage": "2H_Staff"}),
    6: ("wand", "Idle", "Spellcast_Shoot", [0.2, 0.4, 0.65], {"mage": "1H_Wand"}),
    7: ("crossbow_2handed", "2H_Ranged_Aiming", "2H_Ranged_Shoot", [0.1, 0.3, 0.6], {"rogue": "2H_Crossbow"}),
    8: ("sword_2handed", "2H_Melee_Idle", "2H_Melee_Attack_Chop", [0.43, 0.62, 0.85], {"knight": "2H_Sword"}),
}
SHIELD = {"knight": "Badge_Shield", "barbarian": "Barbarian_Round_Shield"}
ONE_HAND = {1, 2, 3}
def frames(w):
    _, idle, atk, fr, _ = W[w]
    return ([[idle, f] for f in (0, 0.25, 0.5, 0.75)] + [[atk, f] for f in fr] + [["Hit_A", 0.3]]
            + [["Cheer", f] for f in (0.3, 0.5, 0.7)] + [["Death_A", f] for f in (0.3, 0.5)])
# frame index map, mirrored in the app: idle 0-3, attack 4-6, hit 7, cheer 8-10, death 11-12
FRAMING = dict(span=3.4, center_cam=[0.0, 1.2])
if __name__ == "__main__":
    out = sys.argv[1]; bounds = len(sys.argv) > 2; os.makedirs(out, exist_ok=True)
    fr_path = os.path.join(out, "framing.json")
    if os.path.exists(fr_path): FRAMING = json.load(open(fr_path))
    for cls, model in CLASSES.items():
        for w, (asset, *_rest) in W.items():
            built = W[w][4].get(cls)
            props = [built] if built else []
            if cls in SHIELD and w in ONE_HAND | {0}: props.append(SHIELD[cls])
            attach = [] if built or not asset else [{"file": A + asset + ".gltf"}]
            j = dict(model=C + model + ".glb", out=out + "/png", name=f"hero_{cls}_w{w}", res=384, samples=40,
                     yaw=-35, pitch=10, exposure=-0.3, props=props, attach=attach, frames=frames(w), **FRAMING)
            if bounds: j["bounds_only"] = True
            json.dump(j, open(f"{out}/hero_{cls}_w{w}.json", "w"))
