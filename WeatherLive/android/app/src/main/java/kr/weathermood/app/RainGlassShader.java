package kr.weathermood.app;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RuntimeShader;
import android.graphics.Shader;

/* loaded from: classes.dex */
@TargetApi(33)
final class RainGlassShader {
    // Rain on glass, seen from the wet side: teardrops act as small lenses (the photo shows through,
    // upside down), leave a thin wet streak and a few beads behind.
    private static final String SRC = "uniform float2 R;uniform float T;uniform float A;uniform float hasBg;uniform float2 bgScale;uniform shader bg;\n"
            + "float S(float a,float b,float t){float d=b-a;if(abs(d)<1e-4)d=d<0.?-1e-4:1e-4;float x=clamp((t-a)/d,0.,1.);return x*x*(3.-2.*x);}\n"
            + "float3 N13(float p){float3 p3=fract(float3(p)*float3(.1031,.11369,.13787));p3+=dot(p3,p3.yzx+19.19);return fract(float3((p3.x+p3.y)*p3.z,(p3.x+p3.z)*p3.y,(p3.y+p3.z)*p3.x));}\n"
            + "float N(float t){return fract(sin(t*12345.564)*7658.76);}\n"
            + "float Hh(float2 p){return fract(sin(dot(p,float2(127.1,311.7)))*43758.5453);}\n"
            + "float Saw(float b,float t){return S(0.,b,t)*S(1.,b,t);}\n"
            + "float2 Layer(float2 uv,float t){\n"
            + " float2 UV=uv;uv.y+=t*.75;\n"
            + " float2 g=float2(12.,2.);\n"
            + " float2 id=floor(uv*g);\n"
            + " uv.y+=N(id.x);\n"
            + " id=floor(uv*g);\n"
            + " if(mod(id.y+floor(Hh(float2(id.x,13.))*2.),4.)>=1.)return float2(0.);\n"
            + " float3 n=N13(id.x*35.2+id.y*2376.1);\n"
            + " float2 st=fract(uv*g)-float2(.5,0.);\n"
            + " float x=n.x-.5;\n"
            + " float y=UV.y*20.;\n"
            + " x+=sin(y+sin(y))*(.5-abs(x))*(n.z-.5);\n"
            + " x*=.7;\n"
            + " float ti=fract(t+n.z);\n"
            + " y=(Saw(.85,ti)-.5)*.72+.48;\n"
            + " float px=st.x-x;float py=(st.y-y)*6.;\n"
            + " float up=max(py,0.)*S(0.,.25,py);\n"
            + " float d=length(float2(px*(1.+up*1.3),py*(1.-.28*S(0.,.3,py))));\n"
            + " float drop=S(.4,0.,d);\n"
            + " float r=sqrt(S(1.,y,st.y));\n"
            + " float front=S(-.02,.02,st.y-y);\n"
            + " float trail=S(.09*r+.012,.025*r,abs(px))*front*r;\n"
            + " float y2=fract(UV.y*10.)+(st.y-.5);\n"
            + " float bead=S(.13,0.,length(float2(px,st.y-y2)))*r*front*S(.17,.27,st.y-y);\n"
            + " return float2(drop+bead,trail);\n"
            + "}\n"
            + "float Static(float2 uv,float t){\n"
            + " uv*=40.;float2 id=floor(uv);if(mod(id.y+floor(Hh(float2(id.x,31.))*2.),4.)>=1.)return 0.;uv=fract(uv)-.5;\n"
            + " float3 n=N13(id.x*107.45+id.y*3543.654);\n"
            + " float d=length(uv-(n.xy-.5)*.7);\n"
            + " return S(.3,0.,d)*fract(n.z*10.)*Saw(.025,fract(t+n.z));\n"
            + "}\n"
            + "float2 Drops(float2 uv,float t){\n"
            + " float l0=S(-.5,1.,A)*2.;float l1=S(.25,.75,A);float l2=S(.0,.5,A);\n"
            + " float2 m1=Layer(uv,t)*l1;float2 m2=Layer(uv*1.85,t)*l2;\n"
            + " float v=Static(uv,t)*l0+m1.x+m2.x;\n"
            + " return float2(sqrt(max(v-.3,0.)/.7),max(m1.y*l0,m2.y*l1));\n"
            + "}\n"
            // Drops sit on the viewer's side of the glass: each is a small convex lens that shows the photo
            // behind it clearly and upside down, shaded darker at the top and lit along the bottom, with a
            // sky-coloured rim reflection, a dark edge and a sharp highlight.
            + "half4 main(float2 fc){\n"
            + " float2 fr=float2(fc.x,R.y-fc.y);\n"
            + " float2 uv=(fr-.5*R)/R.y*.8;\n"
            + " float t=T*.2;\n"
            + " float2 e=float2(.0012,0.);\n"
            + " float2 d=Drops(uv,t);\n"
            + " float h=d.x;\n"
            + " float2 n=float2(Drops(uv+e,t).x-h,Drops(uv+e.yx,t).x-h);\n"
            + " float mask=S(0.,.04,h);\n"
            + " float3 N3=normalize(float3(n*2.5,1.));\n"
            + " float soft=.4+.6*S(0.,.35,h);\n"
            + " float2 off=float2(N3.x,-N3.y)*-60.*soft;\n"
            + " float fres=pow(1.-N3.z,1.5)*mask;\n"
            + " float spec=pow(clamp(dot(N3,normalize(float3(-.35,.55,.75))),0.,1.),30.)*mask;\n"
            + " float glow=S(0.,-.025,n.y)*S(.02,.3,h)*mask;\n"
            + " float rim=S(.3,0.,h)*mask;\n"
            + " float ta=S(.15,.9,d.y)*(1.-mask);\n"
            + " float shade=.72+.38*S(.02,-.02,n.y);\n"
            + " float3 body=float3(.62,.67,.72)*shade;\n"
            + " if(hasBg>.5){\n"
            + "  float3 sh=bg.eval((fc+off)*bgScale).rgb;\n"
            + "  float l=dot(sh,float3(.3,.59,.11));\n"
            + "  body=mix(float3(l),sh,.8)*shade;\n"
            + " }\n"
            + " body=mix(body,float3(.82,.86,.9),clamp(fres*.9,0.,.6));\n"
            + " float3 col=float3(0.);float al=0.;\n"
            + " float a=ta*.16;col=float3(.85,.9,.95)*a;al=a;\n"
            + " a=mask*.85;col=body*a+col*(1.-a);al=a+al*(1.-a);\n"
            + " a=rim*.45;col=float3(.03,.04,.05)*a+col*(1.-a);al=a+al*(1.-a);\n"
            + " a=clamp(glow*.35,0.,1.);col=float3(1.,.98,.92)*a+col*(1.-a);al=a+al*(1.-a);\n"
            + " a=clamp(spec*1.6,0.,1.);col=float3(1.)*a+col*(1.-a);al=a+al*(1.-a);\n"
            + " return half4(half3(col),half(al));\n"
            + "}\n"
            + "";
    private BitmapShader bgShader;
    private Bitmap source;
    private final RuntimeShader shader = new RuntimeShader(SRC);
    private final Paint paint = new Paint(2);
    private final Bitmap blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
    private final BitmapShader blankShader = new BitmapShader(this.blank, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);

    RainGlassShader() {
    }

    void setBackground(Bitmap bitmap) {
        this.source = bitmap;
        this.bgShader = bitmap == null ? null : new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    }

    void draw(Canvas canvas, float height, float time, float opacity, float amount) {
        boolean z = this.bgShader != null;
        this.shader.setFloatUniform("R", 400.0f, height);
        this.shader.setFloatUniform("T", (float) ((time * ((0.8f * amount) + 0.6f)) % 5000.0d));
        this.shader.setFloatUniform("A", amount);
        this.shader.setFloatUniform("hasBg", z ? 1.0f : 0.0f);
        this.shader.setFloatUniform("bgScale", z ? this.source.getWidth() / 400.0f : 1.0f, z ? this.source.getHeight() / height : 1.0f);
        this.shader.setInputShader("bg", z ? this.bgShader : this.blankShader);
        this.paint.setShader(this.shader);
        this.paint.setAlpha(Math.min(255, Math.round(Math.abs(opacity * 255.0f))));
        canvas.drawRect(0.0f, 0.0f, 400.0f, height, this.paint);
    }

    void release() {
        this.bgShader = null;
        this.source = null;
    }
}
