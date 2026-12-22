import com.hellofairy.expand.RainbowKt;
class Check {
 public static void main(String[] args) {
 int tested=0;
 for(int cycles:new int[]{1,2,4}) for(int hue:new int[]{0,180,359}) for(int offset:new int[]{0,200,400}) {
 var packets=RainbowKt.rainbow(offset,20,cycles,hue);
 if(packets.size()!=14)throw new Error();
 int i=0;
 for(var step:packets){
 byte[] b=step.getFirst();
 int sum=0;
 for(int j=0;j<b.length-1;j++)sum+=b[j];
 if((byte)sum!=b[b.length-1] || b.length!=b[2]+4)throw new Error();
 if((b[1]&255)==218)for(int j=4;j<b.length-1;j+=3){
 if(b[j]!=0 || (b[j+1]&255)!=i || (b[j+2]&255)!=((hue+(offset+i)*360*cycles/600)%360)/2)throw new Error();
 i++;tested++;
 }
 }
 if(i!=200)throw new Error();
 }
 int[] art = new int[600];
 for(int k=0;k<600;k++)art[k]=k%13==0?254:k%17==0?255:k%180;
 for(boolean reverse:new boolean[]{false,true})for(int trim:new int[]{-8,0,8})for(int off:new int[]{0,200,400}){
 int i=0;
 for(var step:RainbowKt.mappedPicture(off,6,art,reverse,trim)){
 byte[] b=step.getFirst();
 if((b[1]&255)==218)for(int j=4;j<b.length-1;j+=3){
 int expected=art[off+(reverse?199-i:i)];
 if(expected<180)expected=(expected+180+trim/2)%180;
 if((b[j+2]&255)!=expected || (b[j+1]&255)!=i)throw new Error();
 tested++;i++;
 }
 }
 if(i!=200)throw new Error();
 }
 System.out.println(tested+" pixels OK");
 }
}
