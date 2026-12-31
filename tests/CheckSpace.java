import java.util.*;
import com.hellofairy.expand.*;
public class CheckSpace{
 public static void main(String[] args){
  List<byte[]> samples=new ArrayList<>();
  int w=240,h=360;
  for(int t=0;t<24;t++){
   byte[] frame=new byte[w*h];
   for(int id=0;id<600;id++){
    int pos=(120+id/10*3)*w+110+2*(id%10);
    if((SpaceKt.codeWord(id)>>(t/2)&1)==1-t%2)frame[pos]=frame[pos+1]=(byte)180;
   }
   samples.add(frame);
  }
  var found=SpaceKt.decodeViews(samples,w,h,0);
  if(found.size()!=600)throw new AssertionError(found.size());
  for(int s=0;s<4;s++)if(SpaceKt.decodeViews(samples,w,h,s).size()!=600)throw new AssertionError();
  samples.set(0,samples.get(1));
  if(!SpaceKt.decodeViews(samples,w,h,0).isEmpty())throw new AssertionError();
  for(int n=2;n<=12;n++)for(int j=0;j<n;j++){
   if(SpaceKt.sector(48,48,n)!=0)throw new AssertionError();
   for(int i=0;i<n;i++){
    Spot spot=new Spot(i,2*Math.PI*i/n,.5);
    if((SpaceKt.spaceColor(209,48,spot,n,j)==30)!=(i==j))throw new AssertionError();
   }
  }
  var tree=SpaceKt.layoutTree(new Path600(5,10),true,16,false,Collections.emptyMap());
  for(int mode=200;mode<=208;mode++){
   int delta=0;
   for(int t=0;t<60;t++)for(Spot p:tree){
    int v=SpaceKt.spaceColor(mode,t,p,6,0);
    if(v<0||v>255||v!=SpaceKt.spaceColor(mode,t+60,p,6,0))throw new AssertionError();
    if(v!=SpaceKt.spaceColor(mode,0,p,6,0))delta++;
   }
   if(delta==0)throw new AssertionError();
  }
  System.out.println("600 synthetic IDs x 4 sides, corrupt frame rejection, 2–12 sectors, 9 modes OK");
 }
}
