"""pack_icons.py renders_dir app_dir: trims each icon render to its content, centres it in a square and
saves it as a WebP drawable under the same name, replacing the old vector drawable of that name."""
import glob, os, subprocess, sys
from PIL import Image
src, app = sys.argv[1], sys.argv[2]
dst = os.path.join(app, 'src/main/res/drawable-nodpi')
os.makedirs(dst, exist_ok=True)
for f in sorted(glob.glob(os.path.join(src, '*_00.png'))):
    name = os.path.basename(f)[:-7]
    im = Image.open(f).convert('RGBA')
    box = im.getchannel('A').point(lambda a: 255 if a > 8 else 0).getbbox()
    im = im.crop(box)
    side = int(max(im.size) * 1.06)
    sq = Image.new('RGBA', (side, side), (0, 0, 0, 0))
    sq.alpha_composite(im, ((side - im.width) // 2, (side - im.height) // 2))
    sq = sq.resize((160, 160), Image.LANCZOS)
    sq.save(os.path.join(dst, name + '.webp'), 'WEBP', quality=88, method=6, alpha_quality=95)
    old = os.path.join(app, 'src/main/res/drawable', name + '.xml')
    if os.path.exists(old): subprocess.run(['git', '-C', app, 'rm', '-q', old], check=True)
    print(name, os.path.getsize(os.path.join(dst, name + '.webp')))
