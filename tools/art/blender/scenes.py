"""Writes one backdrop job per zone. usage: scenes.py outdir w h samples"""
import json, os, sys
Q = os.environ.get('QUATERNIUS_GLB', '/home/claude/trebeljahr/quaternius-showcase/public/glb')
N = f'{Q}/nature_pack'; V = f'{Q}/medieval_village_pack'; D = f'{Q}/modular_dungeon_pack'; D1 = f'{Q}/modular_dungeon_1'
R = f'{Q}/rpg_items_pack'; PG = f'{Q}/platformer_game_pack'
SN = f'{Q}/simple_nature_pack'; CR = f'{Q}/crops_pack'; RTS = f'{Q}/real_time_strategy_pack'; DP = D
def nat(*names): return [f'{N}/{n}.glb' for n in names]
def rng(stem, a, b): return [f'{N}/{stem}_{i}.glb' for i in range(a, b + 1)]
CY = [0.08, 0.7, 1.0]; PU = [0.5, 0.18, 1.0]


def clusters(spots, seed=3):
    """Glowing crystal clusters: one big crystal per spot with smaller ones leaning off it."""
    import random
    rnd = random.Random(seed); out = []
    for x, y, s, tint in spots:
        for k in range(4):
            out.append({'file': f'{R}/Crystal{rnd.choice([2, 3, 4, 5])}.glb',
                        'loc': [x + rnd.uniform(-1.2, 1.2) * (k > 0), y + rnd.uniform(-1, 1) * (k > 0), 0], 'rz': rnd.uniform(0, 360),
                        's': s * (1 if k == 0 else rnd.uniform(0.45, 0.75)), 'glow': 0.9, 'tint': tint,
                        'tilt': [0, 0] if k == 0 else [rnd.uniform(-28, 28), rnd.uniform(-28, 28)]})
    return out


CAM = {'loc': [0, 9, 1.9], 'look': [0, -12, 1.6], 'lens': 28}
ZONES = {
    'zone_meadow': dict(
        ground=[0.08, 0.19, 0.045], ground2=[0.16, 0.27, 0.06], ambient=[0.65, 0.8, 1.0], ambient_k=0.8,
        haze={'fog': [0.7, 0.84, 0.95], 'fog_start': 10, 'fog_dist': 70, 'fog_max': 0.75},
        sun={'dir': [-0.6, 0.4, -0.55], 'color': [1, 0.93, 0.8], 'k': 4.0},
        groups=[
            {'files': rng('CommonTree', 1, 5), 'n': 40, 'x': [-50, 50], 'y': [-80, -14], 's': [2.6, 3.6], 'gap': 5},
            {'files': rng('CommonTree', 1, 5) + rng('BirchTree', 1, 5), 'n': 6, 'x': [-18, 18], 'y': [-12, -2], 's': [2.6, 3.2], 'gap': 5, 'clear': [7, -14]},
            {'files': [f'{SN}/Bush1.glb', f'{SN}/Bush2.glb', f'{SN}/Bush3.glb'] + nat('BushBerries_1'), 'n': 14, 'x': [-14, 14], 'y': [-25, 3], 's': [0.9, 1.4], 'clear': [3.5, -5]},
            {'files': nat('Grass', 'Grass_2', 'Grass_Short', 'Flowers'), 'n': 160, 'x': [-12, 12], 'y': [-30, 6], 's': [0.5, 0.9], 'clear': [2.4, -1.5]},
            {'files': nat('Rock_Moss_1', 'Rock_Moss_2', 'Rock_Moss_3', 'Rock_1', 'Rock_2'), 'n': 8, 'x': [-12, 12], 'y': [-20, 4], 's': [1.2, 2.2], 'clear': [3.5, -4]},
        ],
        place=[{'file': f'{PG}/Cloud_1.glb', 'loc': [-30, -120, 38], 's': 9}, {'file': f'{PG}/Cloud_2.glb', 'loc': [25, -130, 44], 's': 11},
               {'file': f'{PG}/Cloud_3.glb', 'loc': [60, -140, 30], 's': 10}],
        sky=[[0.24, 0.5, 0.82], [0.72, 0.87, 0.97]],
    ),
    'zone_cavern': dict(
        ground=[0.05, 0.045, 0.07], ground2=[0.09, 0.08, 0.12], ambient=[0.25, 0.22, 0.45], ambient_k=0.25,
        haze={'fog': [0.07, 0.06, 0.14], 'fog_start': 12, 'fog_dist': 40, 'fog_max': 0.8},
        sun={'dir': [0.3, -0.5, -0.8], 'color': [0.6, 0.6, 1.0], 'k': 0.6},
        groups=[
            {'files': nat(*[f'Rock_{i}' for i in range(1, 8)]), 'n': 30, 'x': [-40, 40], 'y': [-50, -16], 's': [7, 14], 'gap': 4},
            {'files': nat(*[f'Rock_{i}' for i in range(1, 8)]), 'n': 16, 'x': [-16, 16], 'y': [-16, 2], 's': [2.5, 5], 'clear': [6, -12]},
            {'files': [f'{R}/Crystal{i}.glb' for i in (2, 3, 4, 5)], 'n': 16, 'x': [-18, 18], 'y': [-30, 2], 's': [2.2, 3.8], 'clear': [5, -6], 'glow': 0.8, 'tints': [CY, PU]},
            {'files': [f'{CR}/Mushroom_{i}.glb' for i in (1, 2, 3, 4)], 'n': 10, 'x': [-12, 12], 'y': [-16, 4], 's': [2.8, 4.2], 'clear': [3.4, -3], 'glow': 0.5, 'tints': [[0.2, 0.45, 1.0], [0.55, 0.25, 1.0]]},
            {'files': [f'{DP}/Rock{i}.glb' for i in range(1, 6)], 'n': 30, 'x': [-12, 12], 'y': [-20, 6], 's': [0.6, 1.2], 'clear': [2.6, -2]},
        ],
        emissive={'crystal': 6, 'Crystal': 6, 'Light': 4},
        place=clusters([(-8.5, -7, 5.5, CY), (9.5, -10, 6, PU), (-15, -20, 7, PU), (16, -24, 7.5, CY), (3, -34, 7, CY), (-4, -28, 5, PU)]),
        lights=[{'loc': [-7.5, -6, 2.5], 'color': [0.3, 0.9, 1.0], 'k': 1400, 'r': 1}, {'loc': [8.5, -9, 2.5], 'color': [0.65, 0.4, 1.0], 'k': 1400, 'r': 1},
                {'loc': [-14, -19, 3], 'color': [0.65, 0.4, 1.0], 'k': 1200, 'r': 1}, {'loc': [15, -23, 3], 'color': [0.3, 0.9, 1.0], 'k': 1200, 'r': 1},
                {'loc': [0, 2, 4], 'color': [0.5, 0.7, 1.0], 'k': 400, 'r': 2}],
        sky=[[0.02, 0.015, 0.04], [0.08, 0.06, 0.15]],
    ),
    'zone_mountain': dict(
        ground=[0.2, 0.08, 0.03], ground2=[0.3, 0.15, 0.04], ambient=[0.7, 0.45, 0.6], ambient_k=0.5,
        haze={'fog': [0.85, 0.48, 0.42], 'fog_start': 8, 'fog_dist': 55, 'fog_max': 0.8},
        sun={'dir': [0.8, -0.3, -0.18], 'color': [1, 0.62, 0.35], 'k': 4.5, 'soft': 3},
        groups=[
            {'files': rng('CommonTree_Autumn', 1, 5) + rng('PineTree_Autumn', 1, 5), 'n': 40, 'x': [-50, 50], 'y': [-80, -14], 's': [2.6, 3.6], 'gap': 5},
            {'files': rng('CommonTree_Dead', 1, 5) + rng('BirchTree_Autumn', 1, 5), 'n': 7, 'x': [-18, 18], 'y': [-12, -2], 's': [2.4, 3.2], 'gap': 5, 'clear': [7, -14]},
            {'files': nat('TreeStump', 'WoodLog', 'TreeStump_Moss'), 'n': 6, 'x': [-12, 12], 'y': [-18, 3], 's': [1.3, 1.8], 'clear': [3.5, -4]},
            {'files': nat('Grass', 'Grass_2', 'Grass_Short'), 'n': 120, 'x': [-12, 12], 'y': [-30, 6], 's': [0.5, 0.9], 'clear': [2.4, -1.5]},
            {'files': nat('Rock_1', 'Rock_2', 'Rock_3'), 'n': 8, 'x': [-12, 12], 'y': [-20, 4], 's': [1.2, 2.2], 'clear': [3.5, -4]},
        ],
        place=[{'file': f'{RTS}/Mountain_Group_1.glb', 'loc': [-60, -170, 0], 's': 14}, {'file': f'{RTS}/Mountain_Group_2.glb', 'loc': [60, -190, 0], 's': 16}],
        sky=[[0.2, 0.12, 0.32], [0.98, 0.55, 0.36]],
    ),
    'zone_cliffs': dict(
        ground=[0.07, 0.1, 0.035], ground2=[0.15, 0.13, 0.09], ambient=[0.7, 0.82, 1.0], ambient_k=0.8,
        haze={'fog': [0.78, 0.87, 0.95], 'fog_start': 20, 'fog_dist': 90, 'fog_max': 0.8},
        sun={'dir': [-0.4, 0.3, -0.7], 'color': [1, 0.97, 0.9], 'k': 4.2},
        groups=[
            {'files': rng('PineTree', 1, 5) + rng('PineTree_Snow', 1, 3), 'n': 30, 'x': [-50, 50], 'y': [-70, -16], 's': [2.4, 3.4], 'gap': 5, 'clear': [14, -40]},
            {'files': nat(*[f'Rock_{i}' for i in range(1, 8)]), 'n': 14, 'x': [-30, 30], 'y': [-40, -10], 's': [4, 9], 'gap': 6, 'clear': [8, -25]},
            {'files': nat(*[f'Rock_{i}' for i in range(1, 8)]), 'n': 10, 'x': [-12, 12], 'y': [-18, 4], 's': [1.2, 2.4], 'clear': [3.5, -4]},
            {'files': nat('Grass_Short', 'Grass_2', 'Grass'), 'n': 140, 'x': [-12, 12], 'y': [-25, 6], 's': [0.4, 0.8], 'clear': [2.4, -1.5]},
            {'files': rng('PineTree', 1, 5), 'n': 4, 'x': [-16, 16], 'y': [-10, 0], 's': [2.2, 2.8], 'gap': 5, 'clear': [8, -14]},
        ],
        place=[{'file': f'{RTS}/MountainLarge_Single.glb', 'loc': [-10, -200, 0], 's': 22}, {'file': f'{RTS}/Mountain_Group_2.glb', 'loc': [-90, -170, 0], 's': 16},
               {'file': f'{RTS}/Mountain_Group_1.glb', 'loc': [80, -180, 0], 's': 15},
               {'file': f'{PG}/Cloud_2.glb', 'loc': [-40, -130, 34], 's': 10}, {'file': f'{PG}/Cloud_3.glb', 'loc': [45, -140, 40], 's': 9}],
        sky=[[0.2, 0.42, 0.72], [0.82, 0.9, 0.97]],
    ),
    'zone_works': dict(
        ground=[0.07, 0.06, 0.06], ground2=[0.12, 0.09, 0.07], ambient=[0.5, 0.35, 0.3], ambient_k=0.3,
        haze={'fog': [0.3, 0.18, 0.12], 'fog_start': 6, 'fog_dist': 45, 'fog_max': 0.85},
        sun={'dir': [0.4, -0.3, -0.6], 'color': [1, 0.6, 0.35], 'k': 1.2},
        groups=[
            {'files': [f'{V}/{n}.glb' for n in ('Blacksmith', 'Sawmill', 'Mill', 'Stable')], 'n': 8, 'x': [-36, 36], 'y': [-45, -18], 's': [2.2, 2.8], 'gap': 14, 'rz': [-30, 30]},
            {'files': [f'{V}/{n}.glb' for n in ('Barrel', 'Crate', 'Cart', 'Cauldron', 'Package_1', 'Package_2', 'Bags', 'Hay')] + [f'{D1}/Barrel2.glb'], 'n': 34, 'x': [-14, 14], 'y': [-16, 4], 's': [1.3, 2.0], 'clear': [3.5, -5]},
            {'files': [f'{V}/Bonfire_Lit.glb'], 'n': 4, 'x': [-12, 12], 'y': [-14, -2], 's': [2.0, 2.4], 'clear': [5, -12], 'glow': 2},
            {'files': [f'{V}/Rock_1.glb', f'{V}/Rock_2.glb', f'{V}/Rock_3.glb'], 'n': 20, 'x': [-14, 14], 'y': [-20, 6], 's': [0.6, 1.2], 'clear': [2.6, -2]},
        ],
        emissive={},
        lights=[{'loc': [-7, -8, 2], 'color': [1, 0.45, 0.15], 'k': 1500, 'r': 1}, {'loc': [8, -12, 3], 'color': [1, 0.5, 0.2], 'k': 1800, 'r': 1},
                {'loc': [0, -30, 6], 'color': [1, 0.4, 0.15], 'k': 4000, 'r': 3}],
        sky=[[0.05, 0.04, 0.05], [0.35, 0.18, 0.1]],
    ),
    'zone_crypt': dict(
        ground=[0.03, 0.03, 0.05], ground2=[0.06, 0.055, 0.08], ambient=[0.35, 0.35, 0.7], ambient_k=0.3,
        haze={'fog': [0.14, 0.12, 0.26], 'fog_start': 15, 'fog_dist': 45, 'fog_max': 0.7},
        sun={'dir': [-0.3, 0.6, -0.7], 'color': [0.65, 0.7, 1.0], 'k': 0.9},
        groups=[
            {'files': rng('CommonTree_Dead', 1, 5) + rng('Willow_Dead', 1, 5), 'n': 30, 'x': [-50, 50], 'y': [-70, -18], 's': [2.4, 3.4], 'gap': 5},
            {'files': [f'{DP}/Column.glb'], 'n': 12, 'x': [-18, 18], 'y': [-30, -8], 's': [0.9, 1.2], 'gap': 4, 'clear': [6, -20]},
            {'files': [f'{DP}/Bones.glb', f'{DP}/Bones2.glb', f'{D1}/Skull.glb', f'{DP}/Rock1.glb', f'{DP}/Rock2.glb'], 'n': 30, 'x': [-12, 12], 'y': [-16, 5], 's': [0.5, 0.9], 'clear': [2.8, -3]},
            {'files': [f'{DP}/Candelabrum_tall.glb'], 'n': 4, 'x': [-10, 10], 'y': [-12, -2], 's': [0.9, 1.1], 'clear': [4, -8], 'glow': 1.2},
            {'files': nat('Grass_Short'), 'n': 40, 'x': [-12, 12], 'y': [-25, 6], 's': [0.4, 0.7], 'clear': [2.4, -1.5]},
        ],
        emissive={'Candle': 10, 'candle': 10, 'Flame': 12, 'flame': 12, 'Fire': 12},
        lights=[{'loc': [-6, -6, 2.5], 'color': [1, 0.7, 0.4], 'k': 500, 'r': 0.6}, {'loc': [6, -8, 2.5], 'color': [1, 0.7, 0.4], 'k': 500, 'r': 0.6},
                {'loc': [0, -40, 30], 'color': [0.7, 0.75, 1.0], 'k': 9000, 'r': 6}],
        sky=[[0.02, 0.02, 0.06], [0.2, 0.16, 0.38]],
    ),
    'scene_town': dict(
        ground=[0.12, 0.2, 0.06], ground2=[0.2, 0.26, 0.09], ambient=[0.7, 0.8, 1.0], ambient_k=0.8,
        haze={'fog': [0.95, 0.82, 0.68], 'fog_start': 12, 'fog_dist': 80, 'fog_max': 0.7},
        sun={'dir': [-0.7, 0.2, -0.4], 'color': [1, 0.85, 0.65], 'k': 4.2},
        groups=[
            {'files': [f'{V}/{n}.glb' for n in ('House_1', 'House_2', 'House_3', 'House_4', 'Inn', 'Bell_Tower', 'Mill')], 'n': 9, 'x': [-34, 34], 'y': [-40, -14], 's': [1.8, 2.2], 'gap': 9, 'rz': [-25, 25], 'clear': [6, -26]},
            {'files': rng('CommonTree', 1, 5), 'n': 26, 'x': [-60, 60], 'y': [-90, -30], 's': [2.6, 3.4], 'gap': 6},
            {'files': [f'{V}/{n}.glb' for n in ('MarketStand_1', 'MarketStand_2', 'Well', 'Cart', 'Barrel', 'Crate', 'Hay', 'Bench_1')], 'n': 12, 'x': [-14, 14], 'y': [-14, 3], 's': [1.3, 1.7], 'gap': 2.5, 'clear': [4, -8]},
            {'files': nat('Grass', 'Grass_Short', 'Flowers'), 'n': 80, 'x': [-12, 12], 'y': [-25, 6], 's': [0.5, 0.8], 'clear': [2.4, -1.5]},
        ],
        emissive={'Window': 2, 'window': 2},
        place=[{'file': f'{PG}/Cloud_1.glb', 'loc': [-30, -120, 40], 's': 9}, {'file': f'{PG}/Cloud_3.glb', 'loc': [40, -140, 36], 's': 10}],
        sky=[[0.35, 0.55, 0.85], [0.98, 0.85, 0.7]],
    ),
}
out, W, H, S = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4])
os.makedirs(out, exist_ok=True)
only = sys.argv[5:] or list(ZONES)
for name in only:
    z = dict(ZONES[name]); sky = z.pop('sky'); haze = z.pop('haze')
    j = dict(out=out, name=name, w=W, h=H, samples=S, seed=7, cam=z.pop('cam', CAM), **z)
    json.dump(j, open(f'{out}/{name}.json', 'w')); json.dump({'sky': sky, **haze}, open(f'{out}/{name}.sky.json', 'w'))
