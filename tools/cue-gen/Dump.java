package com.bruhsailor.plugin;
import com.bruhsailor.plugin.model.*;
import com.google.gson.*;
import java.io.PrintStream;
import java.util.*;
public class Dump {
  public static void main(String[] a) throws Exception {
    Gson gson=new Gson();
    GuideRepository g=GuideRepository.loadBundled(gson);
    JsonObject out=new JsonObject();
    for(int c=1;c<=3;c++)for(int s=1;s<=6;s++)for(int t=1;t<=60;t++){
      StepId id=StepId.of(c,s,t);
      Step st=g.findById(id).orElse(null); if(st==null)continue;
      JsonArray arr=new JsonArray();
      for(SentenceIndex.Sentence x:SentenceIndex.of(st)){JsonObject o=new JsonObject();o.addProperty("i",x.bulletIdx);o.addProperty("t",x.text);arr.add(o);}
      out.add(id.toString(),arr);
    }
    new PrintStream(System.out,true,"UTF-8").println(gson.toJson(out));
  }
}
