import com.hellofairy.expand.CircuitKt;
import com.hellofairy.expand.PalettesKt;
class CheckCircuit {
 public static void main(String[] args){
  int[] plain=CircuitKt.colorMap(java.util.Collections.nCopies(8,10));
  int[] shades={0,15,30,60,90,120,135,150};
  for(int mode=43;mode<=90;mode++)for(int n:new int[]{600,575,480}){
    boolean[] seen=new boolean[n];
    for(int t=0;t<2*n;t++){
      int r=CircuitKt.spiralRate(mode,t,n,90);
      if(r<1||r>100)throw new AssertionError();
      for(int i=0;i<n;i+=3){
        int c=CircuitKt.spiralPixel(mode,t,n,i,true,shades,plain);
        if(c!=CircuitKt.spiralPixel(mode,t,n,n-1-i,false,shades,plain))throw new AssertionError();
        if(c!=254)seen[i]=true;
      }
    }
    for(int i=0;i<n;i+=3)if(!seen[i])throw new AssertionError("sin paso "+mode+" "+i);
  }
  System.out.println("48 espirales × 3 longitudes OK");
  for(int i=0;i<600;i++){
    java.util.Set<Integer> colors=new java.util.HashSet<>();
    for(int t=0;t<600;t++){
      int c=CircuitKt.mixedCode(29,i,t,shades,plain);
      if(c<0||c>=180||c!=CircuitKt.mixedCode(29,i,t+600,shades,plain))throw new AssertionError();
      colors.add(c);
    }
    if(colors.size()<30)throw new AssertionError();
  }
  System.out.println("Seda continua 360000 posiciones OK");
  for(int m=95;m<=98;m++)for(int k=1;k<=8;k++)for(int t=0;t<600;t++){
    int lit=0;
    for(int i=0;i<600;i++){
      int c=CircuitKt.rain(m,i,t,k,shades,true);
      if(c!=CircuitKt.rain(m,599-i,t+600,k,shades,false))throw new AssertionError();
      if(c!=254)lit++;
    }
    if(lit==0||lit>22*k)throw new AssertionError();
  }
  System.out.println("19200 cuadros de lluvia OK");
  for(int pattern=1;pattern<=8;pattern++){
    int changed=0;
    for(int i=0;i<600;i++)for(int t=0;t<600;t++){
      int c=CircuitKt.livingSilk(i,t,pattern,shades,plain);
      if(c<0||c>=180||c!=CircuitKt.livingSilk(i,t-600,pattern,shades,plain))throw new AssertionError();
      if(c!=CircuitKt.livingSilk(i,0,pattern,shades,plain)){
        if(pattern==2&&(i<200||i>=400)||pattern==3&&i>=200&&i<400)throw new AssertionError();
        changed++;
      }
    }
    if(changed==0)throw new AssertionError();
  }
  System.out.println("8 recorridos siempre encendidos OK");
  int[] wide=CircuitKt.colorMap(java.util.Arrays.asList(30,10,10,10,10,10,10,10));
  int[] testPal={0,15,30,60,90,120,135,150};
  for(int k=0;k<600;k++){
   if(plain[k]!=k || (wide[k]<75)!=(k<180))throw new AssertionError();
   for(int m=30;m<=33;m++)for(int t=0;t<600;t+=7)
    if(CircuitKt.mixedCode(m,k,t,testPal,plain)!=CircuitKt.waveCode(m,k,t,testPal))throw new AssertionError();
  }
  System.out.println("Proporciones y paridad de giros OK");
  for(int n=1;n<=8;n++)for(int phase=0;phase<600;phase++){
    int[] a=CircuitKt.motionFrame(18,phase,0,n);
    for(int i=0;i<600;i++){
      int d=Math.floorMod(phase-i,600);
      if(a[i]!=(d%12==0 && d/12<n?0:254))throw new AssertionError();
    }
  }
  System.out.println("En fila OK 4800 cuadros");
  for(int mode=6;mode<=9;mode++)for(int t=0;t<CircuitKt.motionLength(mode);t++){
    int[] pixels=CircuitKt.motionFrame(mode,t,60);
    int lit=0;
    for(int i=0;i<600;i++)if(pixels[i]!=254)lit++;
    int expected=mode==7?12:mode==8?(t<600?t+1:1199-t):1;
    if(lit!=expected)throw new AssertionError();
    if(mode==9 && pixels[(t<16?192:392)+t%16]!=255)throw new AssertionError();
  }
  System.out.println("Punto, estela, llenado y uniones OK");
  for(int m=14;m<=17;m++){
    int[] pal=CircuitKt.circuitPalette(null);
    int step=new int[]{2,5,-5,-2}[m-14];
    int phase=0;
    for(int n=0;n<600;n++){
      int next=CircuitKt.advance(m,phase);
      for(int i=0;i<600;i++){
        int a=CircuitKt.gradientCode(i,next,pal);
        if(a<0||a>179||a!=CircuitKt.gradientCode(Math.floorMod(i-step,600),phase,pal))throw new AssertionError();
      }
      phase=next;
    }
    if(phase!=0)throw new AssertionError();
  }
  System.out.println("4 gradientes, 1440000 posiciones OK");
  for(int k=1;k<=8;k++)for(int m=6;m<=7;m++)for(int t=0;t<600;t++){
    int lit=0;
    for(int c:CircuitKt.motionFrame(m,t,60,k))if(c!=254)lit++;
    if(lit!=k*(m==6?1:12))throw new AssertionError(k+" puntos, fase "+t+" dio "+lit);
  }
  System.out.println("9600 combinaciones de 1 a 8 puntos y estelas OK");
  java.util.Set<Integer> ids=new java.util.HashSet<>(java.util.List.of(1,19));
  for(var group:PalettesKt.getCollections())for(Integer id:group.getSecond())if(!ids.add(id))throw new AssertionError();
  if(ids.size()!=80||new java.util.HashSet<>(PalettesKt.getSceneNames()).size()!=81)throw new AssertionError();
  for(int id=1;id<=80;id++)if(!ids.contains(id)||PalettesKt.styledPalette(id).size()!=PalettesKt.scenePalette(id).length)throw new AssertionError();
  int[] pp=CircuitKt.circuitPalette(null);
  for(int t=0;t<600;t++)for(int i=0;i<600;i++)if(CircuitKt.silk(i,t,pp)!=CircuitKt.silk((i+2)%600,CircuitKt.advance(19,t),pp))throw new AssertionError();
  System.out.println("80 escenas y 360000 posiciones de seda OK");
  for(int m=30;m<=33;m++)for(int t=0;t<600;t++)for(int i=0;i<600;i++){
    int code=CircuitKt.waveCode(m,i,t,pp);
    if(code<0 || code>=180 || code!=CircuitKt.waveCode(m,i,t+600,pp))throw new AssertionError();
    if(m==32 && code!=CircuitKt.waveCode(m,600-i,t,pp))throw new AssertionError();
    if(m==33 && code!=CircuitKt.waveCode(m,(i+200)%600,t,pp))throw new AssertionError();
  }
  for(int m=34;m<=36;m++)for(int n=1;n<=8;n++)for(int t=0;t<CircuitKt.motionLength(m);t++){
    int hits=0;
    for(int i=0;i<600;i++)if(CircuitKt.chase(m,t,i,n))hits++;
    if(hits!=n*(m==36?2:1))throw new AssertionError();
  }
  System.out.println("4 giros y 3 recorridos, todos los fotogramas OK");
  int[] stars={120,255,90,120,120,120,120,120};
  for(int m=37;m<=38;m++)for(int n=1;n<=8;n++)for(int t=0;t<200;t++){
   int hot=0,fade=0;
   for(int i=0;i<600;i++){
    int c=CircuitKt.sparkle(m,i,t,n,stars);
    if(c==255)hot++;else if(c==90)fade++;else if(c!=(m==37?120:254))throw new AssertionError();
   }
   if(hot!=3*n||fade!=3*n)throw new AssertionError();
  }
  System.out.println("Destellos OK 3200 cuadros");
  int[] colors=CircuitKt.circuitPalette(null);
  int[] custom=CircuitKt.circuitPalette("0,8,15,22,30,22,15,8");
  int[] prev=CircuitKt.circuitFrame(0);
  for(int t=1;t<=600;t++){
   int[] next=CircuitKt.circuitFrame(t,colors);
   if(!java.util.Arrays.equals(next,CircuitKt.circuitFrame(t)))throw new AssertionError();
   int[] alt=CircuitKt.circuitFrame(t,custom);
   for(int j=0;j<600;j++)if(alt[j]!=custom[Math.floorMod(j-t,600)/75])throw new AssertionError();
   int changes=0;
   for(int i=0;i<600;i++){
    if(next[i]!=prev[(i+599)%600])throw new AssertionError();
    if(next[i]!=prev[i])changes++;
   }
   if(changes!=8)throw new AssertionError();
   prev=next;
  }
  if(!java.util.Arrays.equals(prev,CircuitKt.circuitFrame(0)))throw new AssertionError();
  System.out.println("600 pasos, 360000 posiciones OK");
 }
}
