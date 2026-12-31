import java.util.*;
import com.hellofairy.expand.*;
class CheckOffline {
 static int[] make(int mode,int count,boolean base){
    return OfflineKt.offlineFrames(mode,List.of(0,15,30,60,90,120,135,150),List.of(),count,true,base,12,20,84);
 }
 public static void main(String[] args){
    for(int m=0;m<100;m++){
      if(m==9||m==42||(m>=91&&m<=94))continue;
      for(int count=1;count<=8;count++){
        int[] p=make(m,count,false);
        boolean changed=false;
        for(int i=0;i<4800;i++){
          int v=p[i], x=i%600;
          if(v<0||v>179&&v!=254&&v!=255)throw new AssertionError(m+" value "+v);
          if((x>=200&&x<212||x>=400&&x<420)&&v!=254)throw new AssertionError("gap");
          if(v!=p[i%600])changed=true;
        }
        if(!changed)throw new AssertionError(m+" fixed "+count);
      }
    }
    if(Arrays.equals(make(46,1,true),make(46,1,false)))throw new AssertionError("direction");
    var frames=OfflineKt.sequencePackets(37,90,new int[1600]);
    if(frames.size()!=101)throw new AssertionError("length");
    int data=0;
    for(var f:frames){
      byte[] b=f.getFirst();
      int sum=0;
      for(int i=0;i<b.length-1;i++)sum+=b[i];
      if((byte)sum!=b[b.length-1]||b.length!=4+b[2])throw new AssertionError("checksum");
      if((b[1]&255)==218&&b[3]!=1+data++/10)throw new AssertionError("index");
    }
    if(data!=80)throw new AssertionError();
    System.out.println("Offline: 752 sequences, 101 packets OK");
 }
}
