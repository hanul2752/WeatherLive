"""Preview of the landing-raindrops mock-up. Draws what GlassDrops.java dumped with the shaders here.

  preview.py <dump.txt|now> <photo> <out_dir> <first> <count> <width px> [--zoom x,y,w] [--now-from sec]
  dump.txt : from `java GlassDrops <height> <amount> <seed> <from s> <seconds> <fps> <dump.txt>`
  now      : the shader the app has now, for comparison (30 frames per second)
Writes JPEG frames 0000.jpg... The rain streaks behind the drops are a port of MoodRenderer.wind().
Needs skia-python, numpy, pillow (see ../glass_preview/glass_preview.py).
"""
import argparse, math, os, random, re
import numpy as np, skia
from PIL import Image

ap = argparse.ArgumentParser()
for n in ('dump', 'photo', 'out'): ap.add_argument(n)
for n in ('first', 'count', 'width'): ap.add_argument(n, type=int)
ap.add_argument('--zoom'); ap.add_argument('--now-from', type=float, default=60)
ap.add_argument('--amount', type=float, default=.39)   # the app's value at 50% rain
a = ap.parse_args()

here = os.path.dirname(os.path.abspath(__file__))
java = open(os.path.join(here, '../../android/app/src/main/java/kr/weathermood/app/RainGlassShader.java'), encoding='utf-8').read()
m = re.search(r'private static final String SRC =\s*(.*?);\n', java, re.S)
SRC = ''.join(bytes(x, 'utf-8').decode('unicode_escape') for x in re.findall(r'"((?:[^"\\]|\\.)*)"', m.group(1)))
def effect(src):
    r = skia.RuntimeEffect.MakeForShader(src)
    return getattr(r, 'effect', r)
def cut(start, end): return SRC[SRC.index(start):SRC.index(end)]
HEAD = ('uniform shader blurTex;uniform float2 blurScale;uniform float3 skyCol;\n'
        + cut('float S(', 'float3 N13') + cut('float3 blur(', '// Normalised') + cut('half4 dropAt', '// Drop of one layer'))
DROP, TRAIL, NOW = (effect(s) for s in (HEAD + open(here + '/drop.agsl').read(), HEAD + open(here + '/trail.agsl').read(), SRC))

HEIGHT = 870.
x0, y0, zw = [float(v) for v in a.zoom.split(',')] if a.zoom else (0., 0., 400.)
W = a.width; K = W / zw; H = int(round(W * (1. if a.zoom else HEIGHT / 400.))) // 2 * 2
photo = Image.open(a.photo).convert('RGB').resize((int(400 * max(K, 2.7)), int(HEIGHT * max(K, 2.7))), Image.LANCZOS)
bl = photo.resize((360, int(HEIGHT * .9)))
for _ in range(3): bl = bl.resize((bl.width // 2, bl.height // 2), Image.BILINEAR)
b = np.asarray(bl, float) / 255; top = b[:b.shape[0] * 2 // 5].reshape(-1, 3); lum = top.sum(1)
sky = [float(v) for v in top[lum >= np.sort(lum)[int(len(lum) * .9)]].mean(0)]
sk = lambda im: skia.Image.fromarray(np.ascontiguousarray(np.asarray(im.convert('RGBA'))), colorType=skia.kRGBA_8888_ColorType)
blsh = sk(bl).makeShader(skia.TileMode.kClamp, skia.TileMode.kClamp, skia.SamplingOptions(skia.FilterMode.kLinear))
def common(e):
    u = skia.RuntimeEffectBuilder(e)
    u.setUniform('blurScale', [bl.width / 400., bl.height / HEIGHT]); u.setUniform('skyCol', sky); u.setChild('blurTex', blsh)
    return u
back = skia.Surface(W, H); c = back.getCanvas(); c.scale(K, K); c.translate(-x0, -y0)
c.drawImageRect(sk(photo), skia.Rect(0, 0, 400, HEIGHT), skia.SamplingOptions(skia.FilterMode.kLinear, skia.MipmapMode.kLinear))
back = back.makeImageSnapshot()

R = random.Random(4); STREAKS = [[R.random() for _ in range(6)] for _ in range(80)]
def streaks(c, t):
    f = 1.5625
    for s, a1, a2, a3, a4, a5 in STREAKS:
        f2 = .94 * s + .37; f3 = HEIGHT * (s * .34 + .69); fall = (a1 * .32 + .41) / f2; per = .48 + fall
        w = (t + a2 * per) % per
        if w >= fall: continue
        y = f3 * w / fall; sl = -.018 - a4 * .08; x = a3 * 456 - 28 + (y - f3) * sl; ln = f2 * (a5 * 23 + 6); wd = s * .5 + .42
        al = (s * .54 + .16) * f
        for col, st, kk, dx, l2 in ((0x344952, 1.55 * wd, .27, .34, ln), (0xCBDFE7, 1.32 * wd, .54, 0, ln), (0xEDF6FA, 1.32 * wd, 1.25, 0, ln * .47)):
            p = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeWidth=st, Color=(int(min(255, al * kk * 255)) << 24) | col)
            c.drawLine(x - sl * l2 + dx, y - l2, x + dx, y, p)

def new_glass(c, rows):
    rows = [[float(v) for v in r.split()] for r in rows if r]
    for r in rows:
        x, y, rad, fl, tr, el, age, runs, v, px, py, slope, bend, r0, gone, into, splash = r[:17]
        if runs:
            u = common(TRAIL); u.setUniform('P', [px, py, slope, bend]); u.setUniform('Q', [y, max(v, 60.), r0, gone])
            c.drawRect(skia.Rect(min(x, px) - 25, py - 5, max(x, px) + 25, y), skia.Paint(Shader=u.makeShader()))
    # Each bead is drawn as one body with the largest bead joining it; smaller ones slip in under it.
    partner = {}
    for r in rows:
        if r[15] >= 0:
            big = id(rows[int(r[15])])
            if big not in partner or r[2] > partner[big][2]: partner[big] = r
    merged = {id(q) for q in partner.values()}
    for r in sorted(rows, key=lambda r: r[2]):
        x, y, rad, fl, tr, el, age, runs, v, px, py, slope, bend, r0, gone, into, splash = r[:17]
        if gone > 0: continue
        if age < 0:                                   # flying in: a short streak ending on the glass
            if not splash: continue
            s = max(0., min(1., 1 + age / .08)); l = 46 * (1 - s) + 16; d = (1 - s) * 60
            p = skia.Paint(AntiAlias=True, Style=skia.Paint.kStroke_Style, StrokeCap=skia.Paint.kRound_Cap, StrokeWidth=r0 * .5,
                           Color=(int(150 * (.35 + .65 * s)) << 24) | 0xDCE8EE, MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle, 1.1))
            c.drawLine(x + (d + l) * .06, y - d - l, x + d * .06, y - d, p); continue
        if id(r) in merged: continue                  # drawn as one body with the bead it joins
        seeds = r[17:]
        part = partner.get(id(r))
        u = common(DROP); u.setUniform('D', [x, y, rad]); u.setUniform('N', seeds[:3]); u.setUniform('M', seeds[3:])
        u.setUniform('E', [min(1., max(0., (r0 - 1.6) / 7.)), .9 * el, fl, tr])
        u.setUniform('B', [part[0], part[1], max(part[2], .5), 1.] if part else [0., 0., 1., 0.])
        g = rad * 2.2 + (part[2] * 2 + abs(part[1] - y) + abs(part[0] - x) if part else 0)
        c.drawRect(skia.Rect(x - g, y - g - rad, x + g, y + g), skia.Paint(Shader=u.makeShader()))

os.makedirs(a.out, exist_ok=True)
frames = None if a.dump == 'now' else [f.strip().split('\n') for f in open(a.dump).read().split('F\n')[1:]]
for i in range(a.first, a.first + a.count):
    surf = skia.Surface(W, H); c = surf.getCanvas(); c.drawImage(back, 0, 0)
    c.scale(K, K); c.translate(-x0, -y0)
    t = i / 30.
    c.saveLayerAlpha(None, 179)                        # MoodRenderer draws the whole rain effect at 179/255
    streaks(c, t)
    if frames is None:
        u = common(NOW); T = a.now_from + t
        u.setUniform('R', [400., HEIGHT]); u.setUniform('T', T * (.8 * a.amount + .6)); u.setUniform('A', a.amount)
        c.drawRect(skia.Rect(0, 0, 400, HEIGHT), skia.Paint(Shader=u.makeShader()))
    else: new_glass(c, frames[i])
    c.restore()
    px = surf.makeImageSnapshot().toarray(colorType=skia.kRGBA_8888_ColorType)
    Image.fromarray(px[..., :3]).save('%s/%04d.jpg' % (a.out, i), quality=93)
