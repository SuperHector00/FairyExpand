package com.hellofairy.expand;
import java.util.*;
public class CheckSaved {
 public static void main(String[] args)throws Exception{
   java.lang.reflect.Method decode=Class.forName("com.hellofairy.expand.MainActivityKt").getDeclaredMethod("decodeLook",String.class);
   decode.setAccessible(true);
   for(int i:new int[]{0,1,2,3,4,5,6,7,8,10,11,12,13,14,15,16,17,18,19,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,43,90,91,92,93,94,95,96,97,98,99,101,155,180}){
    Look original=new Look("Luz",i,35,Arrays.asList(0,15,30,60,90,120,135,150),false,1,Collections.nCopies(8,10));
    String before=original.encode();
    Look copy=original.copy("Sueño · azul 🌙",i,82,Arrays.asList(0,8,15,22,30,22,15,8),true,7,Arrays.asList(1,2,3,4,5,6,7,30));
    if(!copy.equals(decode.invoke(null,copy.encode())) || !before.equals(original.encode()) || !original.equals(decode.invoke(null,before)))throw new AssertionError();
   }
   System.out.println("49 copias y originales OK");
 }
}
