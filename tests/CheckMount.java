import com.hellofairy.expand.*;
import java.util.*;
class CheckMount {
 public static void main(String[] args) {
   for(int a=0;a<=60;a+=5)for(int b=0;b<=60;b+=5){
     Path600 path=new Path600(a,b);
     int n=600-a-b;
     if(path.getIds().length!=n || path.seam(7)!=199 || path.seam(8)!=200+a || path.seam(23)!=399 || path.seam(24)!=400+b)throw new AssertionError();
     int[] guide=MountKt.guideFrame(path,true,16,false);
     if(guide[0]!=0||guide[200+a]!=60||guide[400+b]!=120)throw new AssertionError();
     for(int rate:new int[]{1,52,75,86,100}){
        int t=0,loops=0;
        boolean full=false,empty=false;
        do{
           if(t==n-1||t==2*n-1){
             int[] pixels=path.fill(t,12);
             for(int j=0;j<600;j++){
                boolean lit=t==n-1 && (j<200||j>=200+a&&j<400||j>=400+b);
                if(pixels[j]!=(lit?12:254))throw new AssertionError();
             }
             if(t==n-1)full=true;else empty=true;
           }
           int next=path.next(t,rate);
           if(++loops>2*n||next!=0&&(next<=t||next>t+5))throw new AssertionError();
           t=next;
        }while(t!=0);
        if(!full||!empty)throw new AssertionError();
     }
   }
   System.out.println("845 ciclos de espiral OK");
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
