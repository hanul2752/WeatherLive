import java.util.Random;
public class Props { public static void main(String[] a) throws Exception {
 float[][] seeds=new float[256][32]; Random r=new Random(Long.parseLong(a[1]));
 for(float[] s:seeds) for(int k=0;k<32;k++) s[k]=r.nextFloat();
 LeafFlight f=new LeafFlight(); f.advance(0f,12,400f,867f,a[0].equals("leaves"),1f,seeds);
 java.lang.reflect.Field b=LeafFlight.class.getDeclaredField("beta"),h=LeafFlight.class.getDeclaredField("half"); b.setAccessible(true);h.setAccessible(true);
 float[] B=(float[])b.get(f),H=(float[])h.get(f); for(int i=0;i<12;i++) System.out.println(i+","+B[i]+","+H[i]); } }
