"""Sky, haze and grade for a rendered backdrop. usage: compose.py scene_dir name out.png
Reads {name}.png (RGBA render), {name}.depth.png (distance/400), {name}.meta.json and {name}.sky.json:
{sky:[top,bottom], fog:[r,g,b], fog_start, fog_dist, fog_max}."""
import json, sys
import numpy as np
from PIL import Image
d, name, out = sys.argv[1:4]
cfg = json.load(open(f'{d}/{name}.sky.json')); meta = json.load(open(f'{d}/{name}.meta.json'))
im = np.asarray(Image.open(f'{d}/{name}.png').convert('RGBA')).astype(np.float32) / 255
dep = np.asarray(Image.open(f'{d}/{name}.depth.png')).astype(np.float32)
dep = (dep[..., 0] if dep.ndim == 3 else dep) / 65535.0 * 400
H, W = im.shape[:2]
top, bot = np.array(cfg['sky'][0]), np.array(cfg['sky'][1])
y = np.arange(H)[:, None] / max(1, meta['horizon'] * H)
t = np.clip(y, 0, 1) ** 1.4
sky = top[None, None] * (1 - t[..., None]) + bot[None, None] * t[..., None]
sky = np.broadcast_to(sky, (H, W, 3))
fog = np.array(cfg.get('fog', cfg['sky'][1]))
h = cfg.get('fog_max', 0.8) * (1 - np.exp(-np.maximum(0, dep - cfg.get('fog_start', 8)) / cfg.get('fog_dist', 60)))
a = im[..., 3:4]
rgb = im[..., :3] * (1 - h[..., None]) + fog * h[..., None]
res = sky * (1 - a) + rgb * a
Image.fromarray((np.clip(res, 0, 1) * 255).astype(np.uint8)).save(out)
