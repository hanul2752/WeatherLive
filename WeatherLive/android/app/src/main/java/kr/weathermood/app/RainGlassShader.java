package kr.weathermood.app;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;

import java.util.ArrayList;

/**
 * Draws the raindrops of GlassDrops on the window, seen from the wet side.
 *
 * <p>Each bead is a small lens: it shows the scene around it upside down and shrunk, its top and
 * sides darken (more when the scene behind is dark), and light from the sky above gathers in its
 * lower part. Small ones are round; bigger ones sag under gravity. blurTex is the wallpaper photo
 * shrunk to 1/8; skyCol its bright sky colour.
 */
@TargetApi(33)
final class RainGlassShader {
    // ---- 1. Principles: how water looks (AGSL) ----

    /** Shared: the photo behind, and one bead. */
    static final String COMMON =
            "uniform shader blurTex;uniform float2 blurScale;\n"
                    + "uniform float3 skyCol;\n"
                    + "float S(float a,float b,float t){float d=b-a;d=(step(0.,d)*2.-1.)*max(abs(d),1e-4);float x=clamp((t-a)/d,0.,1.);return x*x*(3.-2.*x);}\n"
                    + "float3 blur(float2 p){return blurTex.eval(p*blurScale).rgb;}\n"
                    + "half4 dropAt(float2 fc,float2 c,float Rr,float g,float3 n,float3 m,float el){\n"
                    + " float px=clamp((fc.x-c.x)/Rr,-3.,3.); float py=clamp(-(fc.y-c.y)/(Rr*1.06),-3.,3.);\n"
                    + " // A sliding drop is drawn out upward into a short tail.\n"
                    + " py=mix(py*(1.-.1*el),py/(1.+el),step(0.,py));\n"
                    + " // Shape: gravity makes bigger drops heavier at the bottom, narrower on top, leaning, uneven.\n"
                    + " float sk=m.z*2.-1.; float st=.6+.8*fract(n.z*7.3);\n"
                    + " py*=1.+.14*g*(st-.75);\n"
                    + " px*=1.+g*(.14*max(py,0.)-.06*max(-py,0.));\n"
                    + " py*=1.+.18*g*max(-py,0.);\n"
                    + " px+=.18*g*sk*py*py;\n"
                    + " float ang=atan(py,px+1e-5);\n"
                    + " float wob=1.+g*(.05*sin(2.*ang+n.z*40.)+.035*sin(3.*ang+m.x*30.)+.02*sin(5.*ang+m.y*50.));\n"
                    + " float r=length(float2(px,py))*wob;\n"
                    + " // Light from the upper left (same for every drop).\n"
                    + " float qx=px*.906+py*.423; float qy=-px*.423+py*.906;\n"
                    + " // Lens: the surroundings, upside down and shrunk.\n"
                    + " float3 inv=blur(c+float2(-px,py)*Rr*4.);\n"
                    + " float3 body=inv;\n"
                    + " // Dark behind -> the dark part spreads wide; bright behind -> only a thin rim.\n"
                    + " float Lb=clamp((dot(blur(c),float3(.333))-.15)/.7,0.,1.);\n"
                    + " float cap=S(-.3-.35*(1.-Lb),.2,qy+.3*qx*qx);\n"
                    + " float lift=exp(-min(((qy-.38)/.12)*((qy-.38)/.12),60.))*.25;\n"
                    + " body*=1.-(.75-.55*Lb)*cap*(1.-lift);\n"
                    + " float band=S(.25+.55*Lb,.95,r)*(.15+.85*S(-.8,.1,qy));\n"
                    + " body=mix(body,.04+.15*inv,clamp(band*.95,0.,1.));\n"
                    + " // Light gathered in the lower part, in the colour of the bright sky.\n"
                    + " float br=length(float2(qx/.76,(qy+.22)/.68));\n"
                    + " float bowl=S(1.,.5,br)*S(.3,-.2,qy);\n"
                    + " body=mix(body,clamp(skyCol*1.1+.05,0.,1.),clamp(bowl*.88,0.,1.));\n"
                    + " float sx=(qx+.4)/.12, sy=(qy-.6)/.07;\n"
                    + " body=mix(body,float3(1.),exp(-min(sx*sx+sy*sy,60.))*.35);\n"
                    + " // Crisp top and sides, soft bottom edge.\n"
                    + " float w=.03+.22*S(-.1,-.8,qy);\n"
                    + " float a=S(0.,1.,clamp((1.-r)/w,0.,1.));\n"
                    + " return half4(half3(body),half(a));\n"
                    + "}\n";

    /** One raindrop: a flat disc while it lands, then a bead, or two beads becoming one. */
    private static final String DROP =
            "uniform float3 D;    // centre, radius\n"
                    + "uniform float4 E;    // sag 0..1, stretch while running, flatness, tremble\n"
                    + "uniform float3 N;    // seeds\n"
                    + "uniform float3 M;\n"
                    + "uniform float4 B;    // bead it is becoming one with: centre, radius, 1 if any\n"
                    + "half4 disc(float2 fc,float flat1){\n"
                    + " float2 p=fc-D.xy; float a=atan(p.y,p.x+1e-5);\n"
                    + " // Rim breaks into uneven fingers.\n"
                    + " float n=floor(8.+5.*N.x);\n"
                    + " float ff=flat1*flat1;\n"
                    + " float w=1.+ff*(.022*sin(n*a+N.y*40.)*(1.+.8*sin(3.*a+M.y*20.))+.018*sin((n+4.)*a+N.z*30.)+.035*sin(2.*a+M.x*9.)+.025*sin(3.*a+M.z*20.));\n"
                    + " float r=length(p)*w/D.z;\n"
                    + " float x=(r-.85)/.15;                       // -1..1 across the rolled-up rim\n"
                    + " float ring=S(1.,.55,abs(x));\n"
                    + " float up=-p.y/max(length(p),1e-3);         // 1 at the top of the disc\n"
                    + " float lit=S(-.7,.7,-x*up-.15*p.x/D.z);\n"
                    + " float3 behind=blur(fc);\n"
                    + " float3 rim=mix(behind*.28,clamp(skyCol*1.05+.05,0.,1.),lit*.8);\n"
                    + " // The film inside: almost clear, a little of the bright sky, faint ripples.\n"
                    + " float in1=S(1.,.8,r);\n"
                    + " float rip=.5+.5*sin(r*16.-flat1*7.);\n"
                    + " float3 film=mix(blur(fc+p*.35),skyCol,.25+.2*rip);\n"
                    + " float af=in1*(.22+.10*rip); float ar=ring*.85;\n"
                    + " float al=ar+af*(1.-ar);\n"
                    + " return half4(half3((rim*ar+film*af*(1.-ar))/max(al,1e-3)),half(al));\n"
                    + "}\n"
                    + "half4 main(float2 fc){\n"
                    + " float2 q=fc-D.xy; q=float2(q.x/(1.+E.w),q.y*(1.+E.w));\n"
                    + " float fl=E.z;\n"
                    + " half4 o=half4(0.);\n"
                    + " if(fl<1.){\n"
                    + "  if(B.w>.5){\n"
                    + "   float d1=length(q)/D.z,d2=length(fc-B.xy)/B.z;\n"
                    + "   float hk=.55; float hq=max(hk-abs(d1-d2),0.)/hk; float f=min(d1,d2)-hq*hq*hk*.25;\n"
                    + "   half4 dh=dropAt(D.xy+q*f/max(d1,1e-3),D.xy,D.z,E.x,N,M,E.y);\n"
                    + "   half4 dl=dropAt(B.xy+(fc-B.xy)*f/max(d2,1e-3),B.xy,B.z,.5,M,N,0.);\n"
                    + "   // One body of water: the light runs through both, no dark seam where they meet.\n"
                    + "   float w2=S(-.2,1.1,d1-d2)*.45;\n"
                    + "   o=half4(mix(dh.rgb,dl.rgb,half(w2)),max(dh.a,dl.a*half(S(-.12,.12,d1-d2))));\n"
                    + "  }else{o=dropAt(D.xy+q,D.xy,D.z,E.x,N,M,E.y);}\n"
                    + " }\n"
                    + " if(fl>0.){half4 k=disc(fc,fl);\n"
                    + "  float al=mix(float(o.a),float(k.a),fl);\n"
                    + "  o=half4(half3(mix(float3(o.rgb)*float(o.a),float3(k.rgb)*float(k.a),fl)/max(al,1e-3)),half(al));}\n"
                    + " return half4(o.rgb*o.a,o.a);\n"
                    + "}\n";

    /** The wet band behind a running drop; it dries within about a second. */
    private static final String TRAIL =
            "uniform float4 P;    // start x, start y, slope, bend seed\n"
                    + "uniform float4 Q;    // head y, speed, radius, seconds since it left the pane\n"
                    + "float bends(float y){return 2.6*sin(y*.021+P.w)+1.2*sin(y*.057+P.w*2.3)+.35*sin(y*.21+P.w*4.1);}\n"
                    + "half4 main(float2 fc){\n"
                    + " float cx=P.x+P.z*(fc.y-P.y)+bends(fc.y)-bends(P.y);\n"
                    + " float e=abs(fc.x-cx)/(.45*Q.z);\n"
                    + " float age=(Q.x-fc.y)/max(Q.y,1.)+Q.w;\n"
                    + " float life=step(fc.y,Q.x)*(1.-S(.35,1.1,age))*S(P.y-2.,P.y+12.,fc.y);\n"
                    + " if(life*step(e,1.2)<=0.){return half4(0.);}\n"
                    + " float edge=S(.45,.8,e)*S(1.1,.85,e); float wet=S(1.,.8,e);\n"
                    + " float aw=wet*life*.245, ae=edge*life*.315;\n"
                    + " float3 c=blur(fc+float2((fc.x-cx)*.6,0.))*aw;\n"
                    + " c=blur(fc)*.35*ae+c*(1.-ae);\n"
                    + " return half4(half3(c),half(ae+aw*(1.-ae)));\n"
                    + "}\n";

    // ---- 2. Usual course ----

    private BitmapShader blurShader;
    private Bitmap blur;
    private final float[] sky = {0.8f, 0.82f, 0.85f};
    private final RuntimeShader drop;
    private final RuntimeShader trail;
    private final Paint paint = new Paint(2);
    private final Paint streak = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<GlassDrops.Drop> moving = new ArrayList<>();
    private int look; // changes when the photo does: beads drawn before are drawn anew
    private final Bitmap blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    private final BitmapShader blankShader =
            new BitmapShader(this.blank, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);

    RainGlassShader() {
        this(COMMON);
    }

    /** For tests, whose older Skia spells one call in COMMON differently. */
    RainGlassShader(String common) {
        this.drop = new RuntimeShader(common + DROP);
        this.trail = new RuntimeShader(common + TRAIL);
        this.streak.setStyle(Paint.Style.STROKE);
        this.streak.setStrokeCap(Paint.Cap.ROUND);
        this.streak.setMaskFilter(new BlurMaskFilter(1.1f, BlurMaskFilter.Blur.NORMAL));
    }

    void setBackground(Bitmap bitmap) {
        this.look++;
        if (bitmap == null) {
            this.blur = null;
            this.blurShader = null;
            return;
        }
        // Shrink in halves with filtering: a cheap, smooth blur.
        Bitmap b = bitmap;
        for (int i = 0; i < 3; i++) {
            b =
                    Bitmap.createScaledBitmap(
                            b, Math.max(4, b.getWidth() / 2), Math.max(4, b.getHeight() / 2), true);
        }
        this.blur = b;
        this.blurShader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        skyColour(b);
    }

    /** Mean colour of the brightest tenth of the top 40% of the photo: the light the drops gather. */
    private void skyColour(Bitmap b) {
        int w = b.getWidth();
        int h = Math.max(2, b.getHeight() * 2 / 5);
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        int[] lum = new int[px.length];
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            lum[i] = ((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255);
        }
        int[] sorted = lum.clone();
        java.util.Arrays.sort(sorted);
        int cut = sorted[(int) (sorted.length * 0.9f)];
        float r = 0, g = 0, bl = 0;
        int n = 0;
        for (int i = 0; i < px.length; i++) {
            if (lum[i] >= cut) {
                int c = px[i];
                r += (c >> 16) & 255;
                g += (c >> 8) & 255;
                bl += c & 255;
                n++;
            }
        }
        if (n > 0) {
            sky[0] = r / n / 255f;
            sky[1] = g / n / 255f;
            sky[2] = bl / n / 255f;
        }
    }

    /** Draws the pane over 0..width x 0..height scene units (width is 400 on a phone, more on a wide screen). */
    void draw(Canvas canvas, GlassDrops pane, float opacity) {
        common(this.drop, pane);
        common(this.trail, pane);
        int alpha = Math.min(255, Math.round(Math.abs(opacity * 255.0f)));
        this.moving.clear();
        for (int i = 0; i < pane.drops.size(); i++) {
            GlassDrops.Drop d = pane.drops.get(i);
            if (d.runs) {
                trail(canvas, pane, d, alpha);
            }
            if (d.gone >= 0) {
                continue;
            }
            if (pane.still(d)) {
                canvas.drawRenderNode(kept(pane, d, alpha));
            } else if (d.into == null || d.into.partner != d) {
                // (The largest bead joining another is drawn with that one, as one body.)
                d.picture = null;
                this.moving.add(d);
            }
        }
        // Smaller ones slip in under the bead they are joining.
        this.moving.sort((a, b) -> Float.compare(pane.drawnRadius(a), pane.drawnRadius(b)));
        for (int i = 0; i < this.moving.size(); i++) {
            GlassDrops.Drop d = this.moving.get(i);
            if (pane.age(d) < 0 && !d.thrown) {
                flyingIn(canvas, pane, d, alpha);
            } else {
                bead(canvas, pane, d, alpha);
            }
        }
    }

    /** (The array form of setFloatUniform is also the one that Robolectric carries out.) */
    private static void set(RuntimeShader s, String name, float... values) {
        s.setFloatUniform(name, values);
    }

    private void common(RuntimeShader s, GlassDrops pane) {
        boolean z = this.blurShader != null;
        set(
                s,
                "blurScale",
                z ? this.blur.getWidth() / pane.width : 1.0f,
                z ? this.blur.getHeight() / pane.height : 1.0f);
        s.setInputShader("blurTex", z ? this.blurShader : this.blankShader);
        set(s, "skyCol", sky[0], sky[1], sky[2]);
    }

    private void bead(Canvas canvas, GlassDrops pane, GlassDrops.Drop d, int alpha) {
        float x = d.x;
        float y = d.y;
        if (d.thrown && pane.age(d) < 0) {
            float k = pane.thrownWay(d);
            x = d.outX + (d.x - d.outX) * k;
            y = d.outY + (d.y - d.outY) * k;
        }
        float r = pane.drawnRadius(d);
        float reach = r * 2.2f;
        RuntimeShader s = this.drop;
        set(s, "D", x, y, r);
        set(s, "N", d.seed[0], d.seed[1], d.seed[2]);
        set(s, "M", d.seed[3], d.seed[4], d.seed[5]);
        set(
                s,
                "E",
                Math.min(1f, Math.max(0f, (d.r - 1.6f) / 7f)),
                d.runs ? 0.9f * Math.min(1f, d.v / 220f) : 0f,
                pane.flatness(d),
                pane.tremble(d));
        GlassDrops.Drop p = d.partner;
        if (p != null) {
            set(s, "B", p.x, p.y, Math.max(p.r, 0.5f), 1f);
            reach += p.r * 2f + Math.abs(p.x - x) + Math.abs(p.y - y);
        } else {
            set(s, "B", 0f, 0f, 1f, 0f);
        }
        this.paint.setShader(s);
        this.paint.setAlpha(alpha);
        canvas.drawRect(x - reach, y - reach - r, x + reach, y + reach, this.paint);
    }

    /** A bead lying still is drawn once and its drawing kept, to save battery. */
    private RenderNode kept(GlassDrops pane, GlassDrops.Drop d, int alpha) {
        Kept k = (Kept) d.picture;
        if (k == null || k.look != this.look) {
            k = new Kept();
            k.look = this.look;
            int half = (int) Math.ceil(d.r * 3.2f) + 1;
            int left = Math.round(d.x) - half;
            int top = Math.round(d.y) - half;
            k.node.setPosition(left, top, left + 2 * half, top + 2 * half);
            k.node.setHasOverlappingRendering(false);
            RecordingCanvas c = k.node.beginRecording();
            try {
                c.translate(-left, -top);
                bead(c, pane, d, 255);
            } finally {
                k.node.endRecording();
            }
            d.picture = k;
        }
        k.node.setAlpha(alpha / 255f);
        return k.node;
    }

    private static final class Kept {
        final RenderNode node = new RenderNode("bead");
        int look;
    }

    private void trail(Canvas canvas, GlassDrops pane, GlassDrops.Drop d, int alpha) {
        set(this.trail, "P", d.px, d.py, d.slope, d.bend);
        set(
                this.trail,
                "Q",
                d.y,
                Math.max(d.vTrail, 60f),
                d.r,
                d.gone < 0 ? 0f : (float) (pane.time - d.gone));
        this.paint.setShader(this.trail);
        this.paint.setAlpha(alpha);
        canvas.drawRect(
                Math.min(d.x, d.px) - 25f, d.py - 5f, Math.max(d.x, d.px) + 25f, d.y, this.paint);
    }

    /** A blurred streak that ends where the raindrop is about to hit. */
    private void flyingIn(Canvas canvas, GlassDrops pane, GlassDrops.Drop d, int alpha) {
        float near = Math.max(0f, Math.min(1f, 1f + pane.age(d) / GlassDrops.FLY));
        float length = 46f * (1f - near) + 16f;
        float above = (1f - near) * 60f;
        this.streak.setStrokeWidth(d.r * 0.5f);
        this.streak.setColor(0xFFDCE8EE);
        this.streak.setAlpha(Math.round(150f * (0.35f + 0.65f * near) * alpha / 255f));
        canvas.drawLine(
                d.x + (above + length) * GlassDrops.SLANT,
                d.y - above - length,
                d.x + above * GlassDrops.SLANT,
                d.y - above,
                this.streak);
    }

    // ---- 3. Exceptions ----

    void release() {
        this.blurShader = null;
        this.blur = null;
    }
}
