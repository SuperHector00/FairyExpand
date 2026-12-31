import java.util.*;
import com.hellofairy.expand.*;
class CheckLocal {
 public static void main(String[] args) {
   Set<Integer> ids=new TreeSet<>(List.of(1,19));
   for(var c:PalettesKt.getCollections())for(int id:c.getSecond())if(!ids.add(id))throw new AssertionError(id);
   for(int id=1;id<=80;id++)if(!ids.contains(id))throw new AssertionError(id);
   if(ids.size()!=80)throw new AssertionError();
   for(int n=1;n<=8;n++)for(boolean trail:new boolean[]{false,true}){
      int[] m=RainbowKt.localLoop(new int[]{15,254,95,255},new int[]{10,1,15,25},trail,n);
      int count=0;
      for(int i=0;i<200;i++){
          if(m[i]!=m[i+200]||m[i]!=m[i+400])throw new AssertionError();
          if(m[i]!=254 && m[(i+199)%200]==254)count++;
          if(!trail && m[i]==254)throw new AssertionError();
      }
      if(trail && count!=n)throw new AssertionError(n+" -> "+count);
   }
   System.out.println("80 únicas y patrones locales de 1 a 8 puntos OK");
 }
}
