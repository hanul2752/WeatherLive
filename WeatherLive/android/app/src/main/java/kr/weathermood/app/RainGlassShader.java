package kr.weathermood.app;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;

@TargetApi(33)
final class RainGlassShader {
    // Rain on a window, seen from the wet side. Each drop is a small lens: it shows the scene
    // around
    // it upside down and shrunk, its top and sides darken (more when the scene behind is dark), and
    // light from the sky above gathers in its lower part. Small drops are round; bigger ones sag
    // under gravity. Now and then a raindrop lands on a big drop, joins it and makes it heavy
    // enough
    // to run down, each at its own speed, jerks and slant; some follow an old path. It takes up the
    // drops in
    // its path (for a moment the two hang together like a peanut) and leaves a faint wet band that
    // dries within about a second. blurTex is the wallpaper photo shrunk to 1/8; skyCol its bright
    // sky colour.
    private static final String SRC =
            "uniform float2 R;uniform float T;uniform float A;\n"
                    + "uniform shader blurTex;uniform float2 blurScale;\n"
                    + "uniform float3 skyCol;\n"
                    + "float S(float a,float b,float t){float d=b-a;d=(step(0.,d)*2.-1.)*max(abs(d),1e-4);float x=clamp((t-a)/d,0.,1.);return x*x*(3.-2.*x);}\n"
                    + "float3 N13(float p){float3 p3=fract(float3(p)*float3(.1031,.11369,.13787));p3+=dot(p3,p3.yzx+19.19);return fract(float3((p3.x+p3.y)*p3.z,(p3.x+p3.z)*p3.y,(p3.y+p3.z)*p3.x));}\n"
                    + "float3 blur(float2 p){return blurTex.eval(p*blurScale).rgb;}\n"
                    + "// Normalised distance from point p to the edge of this layer's drop in p's cell (1 = on the edge); 9 if no drop.\n"
                    + "float rAt(float2 p,float cell,float rmin,float rmax,float pres,float salt){\n"
                    + " float2 id=floor(p/cell);\n"
                    + " float3 n=N13(id.x*127.1+id.y*311.7+salt);\n"
                    + " float3 m=N13(id.x*269.5+id.y*183.3+salt*1.7);\n"
                    + " float Rf=mix(rmin,rmax,n.x);\n"
                    + " float2 c=(id+.5)*cell+(m.xy-.5)*(1.-2.6*Rf)*cell;\n"
                    + " float on=step(1.-pres,fract(n.z*53.1));\n"
                    + " return mix(9.,length(p-c)/(Rf*cell),on);\n"
                    + "}\n"
                    + "// ---- Sliding drops. A big drop sits on the glass, gathering water. A raindrop flies in and\n"
                    + "// lands next to it; the two join (peanut for a moment) and now it is heavy enough: it runs down,\n"
                    + "// each its own speed, number of jerks and slant, faster as it gathers water, takes up the drops in\n"
                    + "// its path and leaves a wet band that dries. Some later drops follow an old path, faster.\n"
                    + "const float CW=45.;\n"
                    + "float H1(float x){return fract(sin(x*127.1)*43758.5453);}\n"
                    + "float vn(float x){float i=floor(x);return mix(H1(i),H1(i+1.),S(0.,1.,fract(x)))-.5;}\n"
                    + "float wig(float y,float h){return 5.*vn(y*.03+h*31.)+2.*vn(y*.12+h*7.)+.6*vn(y*.5+h*3.);}\n"
                    + "// Slide of column cid now. P = start x, start y, slant, path seed.\n"
                    + "// Q = head y, shown (0 = no drop, then grows to 1), moving (1/0), speed (units/s).\n"
                    + "// X = seconds since it left the screen, y where this path began, 1 once it has started,\n"
                    + "//     seconds relative to letting go (negative before).\n"
                    + "void slide(float cid,out float4 P,out float4 Q,out float4 X){\n"
                    + " float h=fract(sin(cid*91.7)*4375.85);\n"
                    + " float P0=8.+3.*h;\n"
                    + " float u=T/P0+h*7.;\n"
                    + " float cy=floor(u); float t=fract(u)*P0;\n"
                    + " float3 q=N13(cid*13.1+cy*7.7); float3 r=N13(cid*5.3+cy*3.9); float3 j=N13(cid*8.7+cy*1.3);\n"
                    + " // Now and then it follows the last path.\n"
                    + " float fol=step(.62,r.x);\n"
                    + " float cp=cy-fol;\n"
                    + " float3 pq=N13(cid*13.1+cp*7.7); float3 pr=N13(cid*5.3+cp*3.9);\n"
                    + " float x0=(cid+.5)*CW+(pq.z-.5)*.5*CW;\n"
                    + " float sl=(pr.z-.5)*.08;\n"
                    + " float y0=-20.+pq.y*R.y*.6;\n"
                    + " float on=step(.22,q.x);\n"
                    + " float t0=2.+r.y*2.;\n"
                    + " float dur=(1.1+r.z*1.7)*mix(1.,.6,fol);\n"
                    + " float yEnd=R.y+40.;\n"
                    + " float s=clamp((t-t0)/dur,0.,1.);\n"
                    + " float pg=pow(s,1.35);\n"
                    + " float nj=2.+floor(j.x*4.); float am=.35+.55*j.z;\n"
                    + " pg=pg-sin(pg*6.2832*nj)/(6.2832*nj)*am;\n"
                    + " float head=y0+pg*(yEnd-y0);\n"
                    + " // It forms slowly (water gathering), waits, is hit, then runs.\n"
                    + " float shown=on*S(t0-3.2,t0-1.4,t)*step(t,t0+dur);\n"
                    + " float moving=on*step(t0,t)*step(t,t0+dur);\n"
                    + " P=float4(x0,y0,sl,x0+cp*.37);\n"
                    + " Q=float4(head,shown,moving,(yEnd-y0)/dur);\n"
                    + " X=float4(t-t0-dur,y0,on*step(t0,t),t-t0);\n"
                    + "}\n"
                    + "float pathX(float y,float4 P){return P.x+P.z*(y-P.y)+wig(y,P.w);}\n"
                    + "// Seconds since the slide passed height y (large if it has not reached it).\n"
                    + "float ageAt(float y,float4 P,float4 Q,float4 X){\n"
                    + " return mix(99.,(Q.x-y)/max(Q.w,1.)+max(X.x,0.),step(P.y,y)*step(y,Q.x)*X.z);\n"
                    + "}\n"
                    + "// Sliding (head) drop of a column: xy = centre, z = radius, w = 1 while shown.\n"
                    + "float4 headOf(float cid,float4 P,float4 Q,float4 X){\n"
                    + " float3 n=N13(cid*3.3+11.);\n"
                    + " float grow=1.+.25*clamp((Q.x-X.y)/R.y,0.,1.);\n"
                    + " // Grows while forming, then once more when the raindrop that lands on it has joined it.\n"
                    + " float sz=mix(.45,.8,Q.y)+.2*S(-.35,-.05,X.w);\n"
                    + " return float4(pathX(Q.x,P),Q.x,(10.5+2.5*n.x)*grow*sz,step(.01,Q.y));\n"
                    + "}\n"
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
                    + " float lift=exp(-((qy-.38)/.12)*((qy-.38)/.12))*.25;\n"
                    + " body*=1.-(.75-.55*Lb)*cap*(1.-lift);\n"
                    + " float band=S(.25+.55*Lb,.95,r)*(.15+.85*S(-.8,.1,qy));\n"
                    + " body=mix(body,.04+.15*inv,clamp(band*.95,0.,1.));\n"
                    + " // Light gathered in the lower part, in the colour of the bright sky.\n"
                    + " float br=length(float2(qx/.76,(qy+.22)/.68));\n"
                    + " float bowl=S(1.,.5,br)*S(.3,-.2,qy);\n"
                    + " body=mix(body,clamp(skyCol*1.1+.05,0.,1.),clamp(bowl*.88,0.,1.));\n"
                    + " float sx=(qx+.4)/.12, sy=(qy-.6)/.07;\n"
                    + " body=mix(body,float3(1.),exp(-(sx*sx+sy*sy))*.35);\n"
                    + " // Crisp top and sides, soft bottom edge.\n"
                    + " float w=.03+.22*S(-.1,-.8,qy);\n"
                    + " float a=S(0.,1.,clamp((1.-r)/w,0.,1.));\n"
                    + " return half4(half3(body),half(a));\n"
                    + "}\n"
                    + "// Drop of one layer in the cell holding p (screen space): xy = centre, z = radius (0 if none).\n"
                    + "float3 dropIn(float2 p,float cell,float rmin,float rmax,float pres,float salt,float2 sh){\n"
                    + " float2 id=floor((p+sh)/cell);\n"
                    + " float3 n=N13(id.x*127.1+id.y*311.7+salt);\n"
                    + " float3 m=N13(id.x*269.5+id.y*183.3+salt*1.7);\n"
                    + " float Rf=mix(rmin,rmax,n.x);\n"
                    + " float2 c=(id+.5)*cell+(m.xy-.5)*(1.-2.6*Rf)*cell-sh;\n"
                    + " return float3(c,Rf*cell*step(1.-pres,fract(n.z*53.1)));\n"
                    + "}\n"
                    + "// One drop per cell. Returns colour (rgb) and coverage (a).\n"
                    + "half4 drop(float2 fc,float cell,float rmin,float rmax,float gmin,float gmax,float pres,float salt,float2 sh,float k){\n"
                    + " float2 id=floor(fc/cell);\n"
                    + " float3 n=N13(id.x*127.1+id.y*311.7+salt);\n"
                    + " float3 m=N13(id.x*269.5+id.y*183.3+salt*1.7);\n"
                    + " float Rf=mix(rmin,rmax,n.x);\n"
                    + " float Rr=Rf*cell;\n"
                    + " float2 c=(id+.5)*cell+(m.xy-.5)*(1.-2.6*Rf)*cell;\n"
                    + " // Drops touching a bigger drop have run into it and joined it: they are gone.\n"
                    + " float2 cw=c-sh;\n"
                    + " float near=step(1.-pres,fract(n.z*53.1));\n"
                    + " // Most cells hold no drop: skip the rest there.\n"
                    + " if(near<=0.){return half4(0.);}\n"
                    + " if(cell<20.){near*=step(1.25+Rr/(40.*.27),rAt(cw+float2(11.3,7.1),40.,.22,.32,.41*k,3.));}\n"
                    + " if(cell<10.){near*=step(1.3+Rr/(17.*.24),rAt(cw+float2(3.7,1.9),17.,.18,.3,.3*k,2.));}\n"
                    + " // Drops a sliding drop has taken up (they settle again after a few seconds) or is touching now.\n"
                    + " float c0=floor(cw.x/CW);\n"
                    + " for(int i=-1;i<=1;i++){\n"
                    + "  float4 P; float4 Q; float4 X; slide(c0+float(i),P,Q,X);\n"
                    + "  float dx=abs(cw.x-pathX(cw.y,P));\n"
                    + "  near*=1.-step(dx,13.)*(1.-S(2.,4.,ageAt(cw.y,P,Q,X)));\n"
                    + "  float4 hd=headOf(c0+float(i),P,Q,X);\n"
                    + "  near*=1.-hd.w*step(length(cw-hd.xy),hd.z+Rr);\n"
                    + " }\n"
                    + " if(near<=0.){return half4(0.);}\n"
                    + " half4 d=dropAt(fc,c,Rr,mix(gmin,gmax,n.y),n,m,0.);\n"
                    + " return half4(d.rgb,d.a*near);\n"
                    + "}\n"
                    + "half4 main(float2 fc){\n"
                    + " float k=max(.05,.1+1.18*(A-.15));\n"
                    + " half4 o=half4(0.);\n"
                    + " half4 d=drop(fc,9.,.13,.2,0.,0.,.22*k,1.,float2(0.),k);\n"
                    + " o=half4(d.rgb*d.a,d.a);\n"
                    + " d=drop(fc+float2(3.7,1.9),17.,.18,.3,.2,.6,.3*k,2.,float2(3.7,1.9),k);\n"
                    + " o=half4(d.rgb*d.a+o.rgb*(1.-d.a),d.a+o.a*(1.-d.a));\n"
                    + " d=drop(fc+float2(11.3,7.1),40.,.22,.32,.75,1.,.41*k,3.,float2(11.3,7.1),k);\n"
                    + " o=half4(d.rgb*d.a+o.rgb*(1.-d.a),d.a+o.a*(1.-d.a));\n"
                    + " // Sliding drops and their trails (a column's slide can drift into its neighbours).\n"
                    + " float c0=floor(fc.x/CW);\n"
                    + " for(int i=-1;i<=1;i++){\n"
                    + "  float cid=c0+float(i);\n"
                    + "  float4 P; float4 Q; float4 X; slide(cid,P,Q,X);\n"
                    + "  float4 hd=headOf(cid,P,Q,X);\n"
                    + "  float Rh=hd.z;\n"
                    + "  // Trail: a wet band about 0.45 of the drop's width, faint dark edges, drying from the top.\n"
                    + "  float hw=.45*Rh;\n"
                    + "  float pxp=pathX(fc.y,P);\n"
                    + "  float e=abs(fc.x-pxp)/hw;\n"
                    + "  float age=ageAt(fc.y,P,Q,X);\n"
                    + "  float life=X.z*(1.-S(.35,1.1,age))*S(P.y-2.,P.y+12.,fc.y);\n"
                    + "  if(life*step(e,1.2)>0.){\n"
                    + "   float edge=S(.45,.8,e)*S(1.1,.85,e);\n"
                    + "   float wet=S(1.,.8,e);\n"
                    + "   float3 inside=blur(fc+float2((fc.x-pxp)*.6,0.));\n"
                    + "   float aw=wet*life*.245; float ae=edge*life*.315;\n"
                    + "   o=half4(inside*aw+o.rgb*(1.-aw),aw+o.a*(1.-aw));\n"
                    + "   float3 ec=blur(fc)*.35;\n"
                    + "   o=half4(ec*ae+o.rgb*(1.-ae),ae+o.a*(1.-ae));\n"
                    + "  }\n"
                    + "  float2 hc=hd.xy;\n"
                    + "  if(hd.w*step(length(fc-hc),Rh*3.)>0.){\n"
                    + "   float3 n=N13(cid*3.3+11.); float3 m=N13(cid*5.9+2.);\n"
                    + "   // The drop it is running into: for a moment the two hang together like a peanut, then become one.\n"
                    + "   float2 bp=hc+float2(0.,Rh*.9);\n"
                    + "   float3 L=dropIn(bp,9.,.13,.2,.22*k,1.,float2(0.));\n"
                    + "   float3 Lm=dropIn(bp,17.,.18,.3,.3*k,2.,float2(3.7,1.9));\n"
                    + "   L=mix(L,Lm,step(.1,Lm.z));\n"
                    + "   float3 Lb=dropIn(bp,40.,.22,.32,.41*k,3.,float2(11.3,7.1));\n"
                    + "   L=mix(L,Lb,step(.1,Lb.z));\n"
                    + "   float dd=length(L.xy-hc);\n"
                    + "   float touch=step(.1,L.z)*step(dd,Rh+L.z)*step(hc.y,L.y);\n"
                    + "   // Just before it lets go a raindrop lands beside it (from above, a little to one side) and is drawn in.\n"
                    + "   float3 ir=N13(cid*4.1+floor(T/(8.+3.*fract(sin(cid*91.7)*4375.85))+fract(sin(cid*91.7)*4375.85)*7.)*2.7);\n"
                    + "   float hit=step(-.45,X.w)*step(X.w,-.05)*Q.y;\n"
                    + "   float Ri=(4.5+2.*ir.x)*S(-.45,-.41,X.w)*(1.-S(-.2,-.06,X.w));\n"
                    + "   float ia=-1.5708+(ir.y-.5)*2.2;\n"
                    + "   float idist=(Rh+Ri*.8)*(1.-S(-.38,-.08,X.w));\n"
                    + "   float2 ic=hc+float2(cos(ia),sin(ia))*idist;\n"
                    + "   L=mix(L,float3(ic,max(Ri,.5)),hit);\n"
                    + "   dd=mix(dd,idist,hit);\n"
                    + "   touch=max(touch,hit);\n"
                    + "   float R2=max(L.z*mix(.7,1.,clamp((dd-Rh*.3)/(L.z+.7*Rh),0.,1.)),.5);\n"
                    + "   float d1=length(fc-hc)/Rh, d2=length(fc-L.xy)/R2+(1.-touch)*50.;\n"
                    + "   float hk=.55; float hq=max(hk-abs(d1-d2),0.)/hk;\n"
                    + "   float f=min(d1,d2)-hq*hq*hk*.25;\n"
                    + "   // Drawn out upward only while running.\n"
                    + "   half4 dh=dropAt(hc+(fc-hc)*f/max(d1,1e-3),hc,Rh,1.,n,m,.9*Q.z);\n"
                    + "   float3 n2=N13(L.x*1.7+L.y*3.1); float3 m2=N13(L.x*2.9+L.y*.7);\n"
                    + "   half4 dl=dropAt(L.xy+(fc-L.xy)*f/max(d2,1e-3),L.xy,R2,.5,n2,m2,0.);\n"
                    + "   float wl=touch*S(-.12,.12,d1-d2);\n"
                    + "   dh=mix(dh,dl,half(wl));\n"
                    + "   float da=float(dh.a);\n"
                    + "   o=half4(dh.rgb*half(da)+o.rgb*half(1.-da),half(da)+o.a*half(1.-da));\n"
                    + "  }\n"
                    + " }\n"
                    + " return o;\n"
                    + "}\n";
    private BitmapShader blurShader;
    private Bitmap blur;
    private final float[] sky = {0.8f, 0.82f, 0.85f};
    private final RuntimeShader shader = new RuntimeShader(SRC);
    private final Paint paint = new Paint(2);
    private final Bitmap blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    private final BitmapShader blankShader =
            new BitmapShader(this.blank, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);

    RainGlassShader() {}

    void setBackground(Bitmap bitmap) {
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

    /** Draws the glass over 0..width x 0..height scene units (width is 400 on a phone, more on a wide screen). */
    void draw(Canvas canvas, float width, float height, float time, float opacity, float amount) {
        boolean z = this.blurShader != null;
        this.shader.setFloatUniform("R", width, height);
        this.shader.setFloatUniform("T", (float) ((time * ((0.8f * amount) + 0.6f)) % 5000.0d));
        this.shader.setFloatUniform("A", amount);
        this.shader.setFloatUniform(
                "blurScale",
                z ? this.blur.getWidth() / width : 1.0f,
                z ? this.blur.getHeight() / height : 1.0f);
        this.shader.setInputShader("blurTex", z ? this.blurShader : this.blankShader);
        this.shader.setFloatUniform("skyCol", sky[0], sky[1], sky[2]);
        this.paint.setShader(this.shader);
        this.paint.setAlpha(Math.min(255, Math.round(Math.abs(opacity * 255.0f))));
        canvas.drawRect(0.0f, 0.0f, width, height, this.paint);
    }

    void release() {
        this.blurShader = null;
        this.blur = null;
    }
}
