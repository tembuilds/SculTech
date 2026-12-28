import java.util.*;import java.nio.file.*;import java.util.concurrent.*;
/** Generates boards for every strand from seeds 0..n-1 and writes one line per board. args: boards threads [strand filter] */
public class Measure{
  static String enc(int[] a){StringBuilder s=new StringBuilder();for(int x:a)s.append(s.isEmpty()?"":",").append(x);return s.toString();}
  public static void main(String[] a)throws Exception{int n=Integer.parseInt(a[0]);var ex=Executors.newFixedThreadPool(Integer.parseInt(a[1]),r->{Thread t=new Thread(r);t.setPriority(1);return t;});
    Files.createDirectories(Path.of("out"));
    for(var s:Lab.STAGES){if(a.length>2&&!s.name().matches(a[2]))continue;List<Future<String>> f=new ArrayList<>();
      for(int i=0;i<n;i++){long seed=i;f.add(ex.submit(()->{Lab L=new Lab();long t=System.nanoTime();Dish d=L.board(s,seed);t=System.nanoTime()-t;return line(L,d,seed,t);}));}
      var o=Files.newBufferedWriter(Path.of("out/"+s.name()+".tsv"));for(var x:f){o.write(x.get()+"\n");o.flush();}o.close();System.out.println(s.name()+" done");}
    ex.shutdown();}
  /** seed par marrow organs tinkerWins/1000 greedy/20 ms tries fix num sol */
  static String line(Lab L,Dish d,long seed,long t){return String.join("\t",""+seed,""+L.solPar,""+d.marrow,""+d.organs,""+L.tinkerWins,""+L.greedyWins,""+t/1000000,""+L.why[0],enc(d.fix),enc(d.num),enc(L.sol));}
}
