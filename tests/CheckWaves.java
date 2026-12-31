import com.hellofairy.expand.*;
import java.util.*;
class CheckWaves {
 public static void main(String[] args){
  for(int motion:new int[]{0,1,2,3,4,6,9,10})for(boolean rev:new boolean[]{false,true})for(int off:new int[]{0,200,400}){
    var frames=RainbowKt.mappedPicture(off,42,new int[600],rev,0,motion,85);
    if(frames.size()!=14)throw new AssertionError();
    int step=0;
    for(var pair:frames){
      byte[] frame=pair.getFirst();
      if((frame[1]&255)!=208)continue;
      if(frame[3]!=(!rev?motion:switch(motion){case 1,2->3-motion;case 3,4->7-motion;case 9,10->19-motion;default->motion;})||frame[4]!=42||frame[5]!=85||frame[6]!=new int[]{3,0,4,1}[step++])throw new AssertionError();
    }
    if(step!=4)throw new AssertionError();
  }
  int[] p={0,15,30,60,90,120,135,150};
  int[] map=CircuitKt.colorMap(Collections.nCopies(8,10));
  for(int pattern=1;pattern<=8;pattern++){
    int[] changes=new int[600];
    for(int t=0;t<600;t++)for(int i=0;i<600;i++){
      int v=CircuitKt.tide(i,t,pattern,p,map);
      if(v<0||v>=180||CircuitKt.tide(i,t-600,pattern,p,map)!=v)throw new AssertionError();
      if(v!=CircuitKt.tide(i,t+3,pattern,p,map))changes[i]++;
    }
    if(Arrays.stream(changes).min().getAsInt()==0)throw new AssertionError("static "+pattern);
  }
  for(int gap:new int[]{0,5,12,60})for(boolean base:new boolean[]{false,true}){
    int n=600-2*gap;
    for(int t=0;t<n*2;t++){
      int q=t<n?t:2*n-2-t;
      for(int j=0;j<n;j++){
        boolean lit=CircuitKt.spiralPixel(46,t,n,base?n-1-j:j,base,p,map)!=254;
        if(lit!=(j<=q))throw new AssertionError();
      }
    }
  }
  for(int n:new int[]{480,568,600})for(int variant=1;variant<=8;variant++)for(boolean base:new boolean[]{false,true}){
    for(int j=0;j<n;j++){
      Set<Integer> hues=new HashSet<>();
      for(int t=0;t<2*n;t+=7){
        int a=CircuitKt.flowSpiral(46,t,n,base?n-1-j:j,base,p,map,true,variant);
        if(variant<=4){
          int head=t<n?t:2*n-2-t;
          if((a!=254)!=(j<=head))throw new AssertionError("return");
        }else if(a==254)throw new AssertionError("dark");
        if(a!=254)hues.add(a);
      }
      if(variant>=5 && hues.size()<4)throw new AssertionError("static "+variant+" "+j);
    }
  }
  System.out.println("48 aurora runs OK");
  System.out.println("8 waves, no static pixels, 2 directions, spiral tip-return OK");
 }
}
