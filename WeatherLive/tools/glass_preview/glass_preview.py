"""Render the app's rain-on-glass AGSL shader (RainGlassShader.java) with Skia on a PC/server.

The phone runs this shader on the GPU; Robolectric cannot. Skia (the engine Android uses)
compiles the same shader string, so this shows what the phone will draw.

Setup (once):
  python3 -m venv venv && venv/bin/pip install skia-python numpy pillow
  (Linux may also need: apt-get install -y libegl1)

Usage:
  venv/bin/python glass_preview.py <RainGlassShader.java> <photo> <out.png> <times> [--screen <img>]
    photo   : the wallpaper photo the drops refract (the shader's `bg`)
    times   : comma-separated seconds, e.g. 41 or 40,40.5,41,41.5 (also writes out_seq.png)
    --screen: what is visible under the drops (clouds etc.). On the phone the drops only see
              the photo while the screen shows clouds on top of it, so ALWAYS test with a
              screen that differs from the photo, e.g. --screen sky.jpg with a family photo.
"""
import argparse, re
import numpy as np, skia
from PIL import Image

ap = argparse.ArgumentParser()
ap.add_argument('java'); ap.add_argument('photo'); ap.add_argument('out'); ap.add_argument('times')
ap.add_argument('--screen'); ap.add_argument('--amount', type=float, default=.9)
a = ap.parse_args()

java = open(a.java, encoding='utf-8').read()
m = re.search(r'private static final String SRC = (.*?);\n', java, re.S)
src = ''.join(bytes(x, 'utf-8').decode('unicode_escape') for x in re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(1)))
eff = skia.RuntimeEffect.MakeForShader(src)   # raises with the compiler message on errors
print('compiled OK')

W, H = 1080, 2160
height = 400. * H / W                       # scene units: 400 wide
gh = int(round(height * .9))                # RainGlassRenderer: 360 x 0.9*height background
bg = np.ascontiguousarray(np.asarray(Image.open(a.photo).convert('RGBA').resize((360, gh))))
bgsh = skia.Image.fromarray(bg).makeShader(skia.TileMode.kClamp, skia.TileMode.kClamp,
                                           skia.SamplingOptions(skia.FilterMode.kLinear))
screen = np.ascontiguousarray(np.asarray(Image.open(a.screen or a.photo).convert('RGBA').resize((W, H))))
out = []
for T in [float(x) for x in a.times.split(',')]:
    u = skia.RuntimeEffectBuilder(eff)
    u.setUniform('R', [400., height]); u.setUniform('T', (T * (0.8 * a.amount + 0.6)) % 5000.)
    u.setUniform('A', a.amount); u.setUniform('hasBg', 1.); u.setUniform('bgScale', [360 / 400., gh / height])
    u.setChild('bg', bgsh)
    surf = skia.Surface(W, H); c = surf.getCanvas()
    c.drawImageRect(skia.Image.fromarray(screen), skia.Rect(0, 0, W, H))
    c.scale(W / 400., W / 400.)
    c.drawRect(skia.Rect(0, 0, 400, height), skia.Paint(Shader=u.makeShader()))
    out.append(Image.fromarray(surf.makeImageSnapshot().toarray()[..., [2, 1, 0]]))
out[0].save(a.out)
if len(out) > 1:
    fr = [o.crop((540, 300, 1080, 1100)).resize((270, 400)) for o in out]
    s = Image.new('RGB', (270 * len(fr), 400))
    for i, f in enumerate(fr): s.paste(f, (i * 270, 0))
    s.save(a.out.replace('.png', '_seq.png'))
