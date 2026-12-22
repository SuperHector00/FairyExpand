import com.hellofairy.expand.*;
import java.util.*;
class CheckMount {
 public static void main(String[] args) {
   var ids=List.of("M2-A","RSL8","M2-B");
   int cases=0;
   for(String a:ids)for(String b:ids)for(String c:ids){
    var list=List.of(a,b,c);
    if(new HashSet<>(list).size()!=3)continue;
    if(!MountKt.ordered(String.join(",",list)).equals(list))throw new AssertionError();
    for(int mask=0;mask<8;mask++){
     var hits=new HashSet<String>();
     for(int i=0;i<600;i++){
       String id=list.get(i/200);
       boolean rev=(mask&(1<<ids.indexOf(id)))!=0;
       int address=MountKt.localLed(i,rev);
       if(address<0||address>199||address!=(rev?199-i%200:i%200)||!hits.add(id+":"+address))throw new AssertionError();
     }
     cases++;
    }
   }
   if(cases!=48)throw new AssertionError();
   int views=0;
   for(int turns=6;turns<=28;turns++)for(int flags=0;flags<4;flags++)for(int angle=0;angle<360;angle+=30){
     var seen=new HashSet<Integer>();
     float prev=-2;
     for(var q:MountKt.projectTree(angle,(flags&1)==1,turns,(flags&2)==1)){
       if(q.getX()<0||q.getY()<0||q.getX()>1||q.getY()>1||q.getZ()<prev||!seen.add(q.getId()))throw new AssertionError();
       prev=q.getZ();
     }
     if(seen.size()!=600)throw new AssertionError();
     views++;
   }
   System.out.println(cases+" montajes y "+views+" vistas 3D OK");
 }
}
