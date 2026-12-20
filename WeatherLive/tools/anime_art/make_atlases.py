"""애니풍 꽃잎·낙엽 그림 3장을 만든다 (2x2 칸, 앱의 같은 이름 파일을 대체).
사용: python3 -I make_atlases.py <출력폴더>
 petals-photo-atlas.webp 1254x1254: 칸 0·3 = 펼친 꽃잎, 1·2 = 옆모습
 botanical-atlas.webp    1254x1254: 윗줄 = 꽃잎, 아랫줄 = 단풍(앱이 색조를 곱함)
 ginkgo-atlas.webp       1024x1024: 은행잎 4장
"""
import math, sys, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
S = 3  # 겹쳐 그리기 배율

def bez(p0, p1, p2, p3, n=40):
    t = np.linspace(0, 1, n)[:, None]
    p0, p1, p2, p3 = map(np.array, (p0, p1, p2, p3))
    return ((1-t)**3*p0 + 3*(1-t)**2*t*p1 + 3*(1-t)*t**2*p2 + t**3*p3).tolist()

def grad_fill(size, poly, c_in, c_out, center, radius):
    """윤곽 안을 중심(밝은 색)에서 가장자리(진한 색)로 부드럽게 칠한다."""
    w, h = size
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).polygon([tuple(p) for p in poly], fill=255)
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.clip(np.hypot(xx-center[0], yy-center[1]) / radius, 0, 1)[..., None]
    a = np.array(c_in, float); b = np.array(c_out, float)
    rgb = (a*(1-d) + b*d).astype(np.uint8)
    img = Image.fromarray(rgb, "RGB").convert("RGBA")
    img.putalpha(mask)
    return img

def line(img, pts, color, width):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(layer).line([tuple(p) for p in pts], fill=color, width=max(1, int(width)), joint="curve")
    a = np.minimum(np.array(layer.getchannel("A")), np.array(img.getchannel("A")))
    layer.putalpha(Image.fromarray(a))
    img.alpha_composite(layer)

def petal_flat(cell, flip=False, tilt=0.0):
    W = cell*S
    cx = W/2
    ys = np.linspace(0.0, 1.0, 60)
    hw = 0.47*np.sin(np.pi*(0.07+0.93*ys**0.7))**0.85
    top, H = W*.08, W*.84
    poly = [(cx+W*h, top+H*y) for h, y in zip(hw[::-1], ys[::-1])]
    poly += [(cx+W*.02, top+H*.0), (cx, top+H*.07), (cx-W*.02, top+H*.0)]
    poly += [(cx-W*h, top+H*y) for h, y in zip(hw, ys)]
    c, sn = math.cos(tilt), math.sin(tilt)
    poly = [((x-cx)*c-(y-W/2)*sn+cx, (x-cx)*sn+(y-W/2)*c+W/2) for x, y in poly]
    body = grad_fill((W, W), poly, (255, 243, 247), (248, 150, 184), (cx, W*.34), W*.52)
    for dx, al in ((0, 80), (-.13, 50), (.13, 50)):
        pts = [(cx+dx*W*(0.3+0.7*(1-t)), top+H*(0.9-0.8*t)) for t in np.linspace(0, 1, 20)]
        pts = [((x-cx)*c-(y-W/2)*sn+cx, (x-cx)*sn+(y-W/2)*c+W/2) for x, y in pts]
        line(body, pts, (255, 255, 255, al), W*.011)
    edge = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(edge).line([tuple(p) for p in poly]+[tuple(poly[0])], fill=(242, 120, 164, 110), width=int(W*.012), joint="curve")
    body.alpha_composite(edge)
    if flip: body = body.transpose(Image.FLIP_LEFT_RIGHT)
    return body

def petal_side(cell, mirror=False):
    """옆에서 본 꽃잎: 가늘게 휘어진 초승달 모양."""
    W = cell*S; img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    a = bez((W*.30, W*.88), (W*.10, W*.55), (W*.30, W*.22), (W*.62, W*.14), 40)
    b = bez((W*.62, W*.14), (W*.50, W*.30), (W*.46, W*.58), (W*.30, W*.88), 40)
    poly = a + b
    body = grad_fill((W, W), poly, (255, 226, 236), (240, 140, 176), (W*.45, W*.3), W*.5)
    line(body, bez((W*.32, W*.82), (W*.28, W*.55), (W*.40, W*.35), (W*.58, W*.2), 20), (255, 255, 255, 90), W*.014)
    if mirror: body = body.transpose(Image.FLIP_LEFT_RIGHT)
    return body

def maple(cell, c_in, c_out, rot=0.0, lobes=5):
    W = cell*S
    cx, cy = W/2, W*.55
    pts = []
    for k in range(720):
        th = 2*math.pi*k/720
        t = th  # 0이 위쪽 갈래
        lobe = abs(math.cos(lobes/2*t))**2.4
        top = 1.0 + .22*math.exp(-(t % (2*math.pi) if t % (2*math.pi) < math.pi else 2*math.pi - t % (2*math.pi))**2/.25)
        tooth = 1.0 + .06*math.sin(lobes*6*t)
        r = W*(.17 + .27*lobe*top*tooth)
        a = t - math.pi/2 + rot
        pts.append((cx + r*math.cos(a), cy + r*math.sin(a)))
    body = grad_fill((W, W), pts, c_in, c_out, (cx, cy), W*.42)
    for k in range(lobes):
        a = -math.pi/2 + 2*math.pi*k/lobes + rot
        line(body, [(cx, cy), (cx+W*.30*math.cos(a), cy+W*.30*math.sin(a))], (255, 225, 180, 120), W*.011)
    stem = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(stem).line([(cx, cy), (cx-W*.03, cy+W*.38)], fill=tuple(c_out)+(255,), width=int(W*.014))
    body.alpha_composite(stem)
    return body

def ginkgo(cell, c_in, c_out):
    W = cell*S
    cx = W/2
    # 부채꼴 + 가운데 홈
    arc = [(cx + W*.42*math.cos(a)*(1.0 + .04*math.sin(a*9)), W*.62 - W*.5*math.sin(a)*(1.0 + .04*math.sin(a*7))) for a in np.linspace(math.radians(18), math.radians(162), 70)]
    # 아래 자루 쪽으로 모이는 점
    poly = [(cx, W*.66)] + arc[::-1] + [(cx, W*.66)]
    # 가운데 홈(위쪽을 판다)
    poly = [(x, y) if abs(x-cx) > W*.012 or y > W*.3 else (x, y+W*.1) for x, y in poly]
    body = grad_fill((W, W), poly, c_in, c_out, (cx, W*.62), W*.5)
    for a in np.linspace(math.radians(30), math.radians(150), 9):
        line(body, [(cx, W*.66), (cx + W*.40*math.cos(a), W*.62 - W*.44*math.sin(a))], (255, 250, 190, 70), W*.005)
    st = Image.new('RGBA', (W, W), (0, 0, 0, 0)); ImageDraw.Draw(st).line([(cx, W*.64), (cx+W*.004, W*.94)], fill=tuple(c_out)+(255,), width=int(W*.012)); body.alpha_composite(st)
    return body

def atlas(size, cells):
    cell = size//2
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for i, c in enumerate(cells):
        c = c.resize((cell, cell), Image.LANCZOS)
        out.alpha_composite(c, ((i % 2)*cell, (i//2)*cell))
    return out

def main(o):
    os.makedirs(o, exist_ok=True)
    cell = 627
    petals = atlas(1254, [petal_flat(cell, tilt=-.05), petal_side(cell), petal_side(cell, True), petal_flat(cell, True, .08)])
    petals.save(os.path.join(o, "petals-photo-atlas.webp"), quality=92, method=4)
    bot = atlas(1254, [petal_flat(cell, tilt=.1), petal_flat(cell, True, -.1),
                       maple(cell, (245, 120, 90), (190, 50, 45), 0.0, 5), maple(cell, (255, 190, 90), (225, 110, 40), .35, 5)])
    bot.save(os.path.join(o, "botanical-atlas.webp"), quality=92, method=4)
    g = atlas(1024, [ginkgo(512, (255, 232, 110), (245, 190, 40)), ginkgo(512, (255, 220, 90), (240, 170, 30)),
                     ginkgo(512, (255, 190, 80), (240, 120, 40)), ginkgo(512, (255, 238, 120), (250, 200, 50))])
    g.save(os.path.join(o, "ginkgo-atlas.webp"), quality=92, method=4)

if __name__ == "__main__":
    main(sys.argv[1])
