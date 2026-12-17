import java.io.File;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.lang.reflect.Method;
public class Probe implements net.fabricmc.api.ClientModInitializer {
 static Object invoke(Object target,String name,Object...args){
  try{
   Class<?> cls=target instanceof Class<?> c?c:target.getClass();
   for(Method m:cls.getMethods())if(m.getName().equals(name)&&m.getParameterCount()==args.length)return m.invoke(target,args);
   throw new NoSuchMethodException(name);
  }catch(Exception ex){throw new RuntimeException(ex);}
 }
 public void onInitializeClient(){
  Thread worker=new Thread(()->{
   try {
    Class<?> mc=Class.forName("net.minecraft.class_310");
    Object game=invoke(mc,"method_1551");
    while(mc.getField("field_1724").get(game)==null)Thread.sleep(500);
    Object server=invoke(game,"method_1576");
    Object options=mc.getField("field_1690").get(game);
    options.getClass().getField("field_1842").setBoolean(options,true);
    System.out.println("PROBE_READY");
    File f=new File("actions");
    while(true){
     Thread.sleep(250);
     if(!f.exists())continue;
     var lines=java.nio.file.Files.readAllLines(f.toPath());f.delete();
     for(String l:lines){
      if(l.equals("sample")){
       for(int i=0;i<6;i++){
        Thread.sleep(1000);
        Runtime runtime=Runtime.getRuntime();
        long heap=(runtime.totalMemory()-runtime.freeMemory())/1048576;
        long gc=java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().stream()
          .mapToLong(b->b.getCollectionTime()).sum();
        System.out.println("BENCH "+invoke(game,"method_47599")+" "+invoke(game,"method_47600")
          +" "+invoke(server,"method_3830")+" "+heap+" "+gc);
       }
      }else if(l.startsWith("wait "))Thread.sleep(Long.parseLong(l.substring(5)));
      else if(l.startsWith("shot ")){
       Class<?> sc=Class.forName("net.minecraft.class_318");
       ((Executor)game).execute(()->invoke(sc,"method_22690",new File("."),l.substring(5)+".png",invoke(game,"method_1522"),(Consumer<Object>)System.out::println));
      }else if(l.equals("quit")){((Executor)game).execute(()->invoke(game,"method_1592"));return;}
      else ((Executor)server).execute(()->System.out.println(l+" = "+invoke(invoke(server,"method_3734"),"method_44252",invoke(server,"method_3739"),l)));
     }
    }
   }catch(Exception e){e.printStackTrace();}
  });
  worker.setDaemon(true);worker.start();
 }
}
