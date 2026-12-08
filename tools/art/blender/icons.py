"""Writes one Blender job per interface icon: CC0 Quaternius props rendered as glossy 3D icons."""
import json, os, sys
Q = os.environ['QUATERNIUS_GLB']
R = f'{Q}/rpg_items_pack'; P = f'{Q}/platformer_game_pack'; F = f'{Q}/cute_fish_pack'; M = f'{Q}/medieval_weapons_pack'; S = f'{Q}/survival_pack'
LONG = {'rot': [0, 40, 0]}
GLASS = {'bounces': 10}
ICONS = {
    'ic_coin': (f'{R}/Coin.glb', {'rot': [0, 0, 70]}),
    'ic_heart': (f'{R}/Heart.glb', {}),
    'ic_star': (f'{P}/Star.glb', {}),
    'ic_bolt': (f'{P}/Thunder.glb', {}),
    'ic_trophy': (f'{R}/Chalice.glb', {}),
    'ic_skull': (f'{R}/Skull.glb', {}),
    'ic_chest': (f'{R}/Chest_Closed.glb', {}),
    'ic_sword': (f'{R}/Sword.glb', LONG),
    'ic_freeze': (f'{R}/Snowflake3.glb', {}),
    'ic_medal': (f'{R}/Crown2.glb', {}),
    'ic_gem': (f'{P}/Gem_Blue.glb', {}),
    'ic_flame': (f'{S}/Bonfire_Fire.glb', {'drop_mats': ['Wood', 'LightWood'], 'fire': 0.5}),
    'r_gauntlets': (f'{R}/Glove.glb', {}),
    'r_boots': (f'{R}/Hammer_Double.glb', LONG),
    'r_belt': (f'{R}/Crystal4.glb', {}),
    'r_band': (f'{R}/Ring2.glb', {}),
    'r_charm': (f'{R}/Potion1_Filled.glb', GLASS),
    'r_hourglass': (f'{R}/Parchment.glb', {}),
    'r_coin': (f'{R}/Coin_Star.glb', {'rot': [0, 0, 70]}),
    'r_wind': (f'{R}/Potion10_Filled.glb', GLASS),
    'r_lens': (f'{R}/Crystal2.glb', {}),
    'r_bracer': (f'{M}/Shield_Heater.glb', {}),
    'r_drum': (f'{R}/Axe_Double_Golden.glb', LONG),
    'r_plate': (f'{R}/Armor_Golden.glb', {}),
    # Monster type badges
    'ty_flying': (f'{P}/Bee.glb', {}),
    'ty_heavy': (f'{P}/Rock_1.glb', {}),
    'ty_armored': (f'{R}/Armor_Metal.glb', {}),
    'ty_slippery': (f'{F}/Koi.glb', {'yaw': 60}),
}
out, res, samples = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
os.makedirs(out, exist_ok=True)
for name, (model, extra) in ICONS.items():
    job = dict(model=model, out=f'{out}/png', name=name, res=res, samples=samples, yaw=28, pitch=22, pad=1.1,
               frames=[['-', 0]], shadow=False, exposure=-0.15, rough=0.35, coat=0.6, key=1.1)
    job.update(extra)
    json.dump(job, open(f'{out}/{name}.json', 'w'))
print(len(ICONS))
