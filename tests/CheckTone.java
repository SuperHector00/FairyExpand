import com.hellofairy.expand.ToneKt;
class CheckTone {
 public static void main(String[] args){
  int count=0;
  for(boolean r:new boolean[]{false,true})for(int l=1;l<=100;l++){var w=ToneKt.warmWhite(l,r);if(w.getFirst()<0||w.getFirst()>36||w.getSecond()<200||w.getSecond()>1000)throw new AssertionError();if(l>1&&Math.abs(w.getSecond()-ToneKt.warmWhite(l-1,r).getSecond())>12)throw new AssertionError();}
  for(int h=0;h<360;h++)for(boolean other:new boolean[]{true,false}){
    if(ToneKt.tone(h,2,other,0,true)!=h || ToneKt.tone(h,1,other,0,false)!=h)throw new AssertionError();
    int t=ToneKt.tone(h,1,other,0,true);
    if((h==105 && t!=(other?124:105)) || (h==120 && t!=(other?140:123)) || t<0||t>359|| (h==315 && t!=(other?310:315)) || (h==180 && t!=(other?168:176)))throw new AssertionError();
    if(h==30 && t!=(other?23:45) || h==270 && t!=(other?264:286) || h==210 && t!=(other?226:210))throw new AssertionError();
    if((h==0||h==240) && t!=h)throw new AssertionError();
    if(h==150 && t!=(other?145:162))throw new AssertionError();
    if(h>0 && ToneKt.tone(h-1,1,other,0,true)>t)throw new AssertionError("orden "+h);
    for(int s:new int[]{0,240,350,999,1000}) {
      if(ToneKt.solidSaturation(h,s,1,other,true)!=((h==180 && !other && s==1000)?840:s)
         || ToneKt.solidSaturation(h,s,1,other,false)!=s || ToneKt.solidSaturation(h,s,2,other,true)!=s)throw new AssertionError();
    }
    count++;
  }
  for(int c:new int[]{180,253,254,255}) if(ToneKt.pixelTone(c,1,true,12,true)!=c)throw new AssertionError();
  for(int[] a:new int[][]{{36,350,30,610,22,230},{0,0,0,0,250,230},{214,240,214,240,250,320}}){
    for(int i=0;i<2;i++){
      var w=ToneKt.whiteMix(a[0],a[1],i==1,23);
      if(w.getFirst()!=a[2+2*i] || w.getSecond()!=a[3+2*i])throw new AssertionError();
    }
  }
  if(ToneKt.whiteMix(36,1000,true,23)!=null)throw new AssertionError();
  System.out.println("6 blancos OK");
  System.out.println(count+" tonos OK y 4 códigos especiales conservados");
 }
}
