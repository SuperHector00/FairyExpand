import com.hellofairy.expand.PulseKt;
class CheckPulse {
 public static void main(String[] args){
 int count=0;
 for(int m=0;m<5;m++)for(int l:new int[]{1,35,100})for(int s:new int[]{1,35,100})for(int t=0;t<64000;t+=137)for(int i=0;i<3;i++){
 var p=PulseKt.pulse(m,t,i,l,s,180);
 if(p.getValue()<0||p.getValue()>l*10||p.getHue()<0||p.getHue()>359)throw new AssertionError();
 if(m==1&&p.getValue()!=PulseKt.pulse(m,t,0,l,s,180).getValue())throw new AssertionError();
 if(m==4&&!p.equals(PulseKt.pulse(1+t/(2*(9600-60*s))%3,t,i,l,s,180)))throw new AssertionError();
 count++;
 }
 for(int m:new int[]{20,21,22,23,24,25,26,27,28,39,40,41}) for(int l:new int[]{1,25,100}) for(int s:new int[]{1,50,100}){
   int lo=1001,hi=0;
   for(long t=0;t<=24000;t+=120){
    var p=PulseKt.pulse(m,t,0,l,s,300);
    if(!p.equals(PulseKt.pulse(m,t,1,l,s,300))||!p.equals(PulseKt.pulse(m,t,2,l,s,300)))throw new AssertionError();
    if(p.getValue()<0||p.getValue()>l*10||p.getHue()<0||p.getHue()>359||(m<25&&p.getHue()!=300))throw new AssertionError();
    lo=Math.min(lo,p.getValue());hi=Math.max(hi,p.getValue());count++;
   }
   if(m<25 && lo==hi)throw new AssertionError();
  }
 System.out.println(count+" muestras OK");
 }
}
