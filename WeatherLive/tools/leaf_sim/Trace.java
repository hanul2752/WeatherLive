import java.io.PrintWriter; import java.util.Random;
public class Trace { public static void main(String[] a) throws Exception {
 float[][] seeds=new float[256][32]; Random r=new Random(Long.parseLong(System.getProperty("seed","7")));
 for(float[] s:seeds) for(int k=0;k<32;k++) s[k]=r.nextFloat();
 boolean leaves=a[1].equals("leaves"); LeafFlight f=new LeafFlight(); Sample s=new Sample();
 try(PrintWriter out=new PrintWriter(a[0])){ out.println("t,i,x,y,angle,scaleY,gen");
 for(int k=0;k<=7200;k++){ float t=k/30f; f.advance(t,12,400f,867f,leaves,1f,seeds);
  for(int i=0;i<12;i++){ f.place(i,s); out.println(t+","+i+","+s.x+","+s.y+","+s.angle+","+s.scaleY+","+s.generation);} } } } }
