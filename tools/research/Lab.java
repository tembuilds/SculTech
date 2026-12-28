import java.util.*;
/** Solver, generator and robot players. Development tool only; the game never runs this. */
final class Lab {
  final Dish.Pulse p=new Dish.Pulse(); long nodes,cap=Long.MAX_VALUE;
  // ---------- exact solver ----------
  /** Every layout whose organs are all touched by growth is visited at most once; organs growth never touches cannot matter. */
  private int[][] tc=new int[40][],tb=new int[40][];
  int[] found; long[] byCost; int maxOrgan; boolean noCyst;
  private boolean walk(Dish d,int[] o,int from,int spent,int limit,int depth,boolean count){
    if(++nodes>cap)return true;
    p.run(d,o);int v=d.broken(p);
    if(v==0){if(count){if(irreducible(d,o)){byCost[spent]++;if(found==null)found=o.clone();}return false;}found=o.clone();return true;}
    if(spent==limit)return false;
    int m=p.touches;while(m>from&&p.touchBeat[m-1]>=v)m--;
    if(tc[depth]==null)tc[depth]=new int[81];int[] t=tc[depth];System.arraycopy(p.touched,from,t,from,Math.max(0,m-from));
    for(int k=from;k<m;k++){int c=t[k];for(int a=1;a<=maxOrgan;a++){if(noCyst&&a==2)continue;int s=spent+Dish.COST[a];if(s>limit)break;o[c]=a;if(walk(d,o,k+1,s,limit,depth+1,count))return true;}o[c]=0;}
    return false;}
  boolean irreducible(Dish d,int[] o){int[] at=new int[16];int n=0;for(int i=0;i<o.length;i++)if(o[i]!=0)at[n++]=i;
    for(int s=1;s<1<<n;s++){int[] q=o.clone();for(int i=0;i<n;i++)if((s>>i&1)!=0)q[at[i]]=0;p.run(d,q);if(d.broken(p)==0)return false;}return true;}
  /** Smallest cost that solves the dish, or -1 if none up to max, or -2 if the node cap was hit. */
  int par(Dish d,int max,int organs){maxOrgan=organs;found=null;nodes=0;for(int l=0;l<=max;l++){if(walk(d,new int[d.w*d.w],0,0,l,0,false))return found==null?-2:l;}return -1;}
  /** Irreducible solutions (no organ can be left out) per cost. */
  long[] count(Dish d,int max){byCost=new long[max+1];maxOrgan=d.organs;found=null;nodes=0;walk(d,new int[d.w*d.w],0,0,max,0,true);return byCost;}
  static double layouts(int cells,int organs,int max){double[] a=new double[max+1];a[0]=1;for(int i=0;i<cells;i++)for(int s=max;s>0;s--)for(int k=1;k<=organs;k++)if(s>=Dish.COST[k])a[s]+=a[s-Dish.COST[k]];double t=0;for(double x:a)t+=x;return t;}
  // ---------- robots ----------
  /** How wrong a pulse looks to a player who reads the numbers. */
  int err(Dish d,int[] o){p.run(d,o);if(d.broken(p)==0)return 0;int n=d.w*d.w,e=0;
    switch(d.strand){
      case Dish.REAVER->{int hi=0;for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK)hi=Math.max(hi,p.beat[i]);for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK)e+=p.beat[i]<0?12:hi-p.beat[i];}
      case Dish.STALKER->{int prev=0;for(int k=1;k<=4;k++)for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK&&d.num[i]==k){int b=p.beat[i];if(b<0){e+=12;continue;}if(b<=prev)e+=prev-b+1;prev=Math.max(prev,b);}
        for(int i=0;i<n;i++)if(d.fix[i]==Dish.EAR&&p.beat[i]>=0&&p.beat[i]<=prev)e+=prev-p.beat[i]+1;}
      case Dish.SONIC->{for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK)e+=p.beat[i]<0?12:Math.abs(p.beat[i]-d.num[i]);}
      case Dish.GRAPPLER->{for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK)e+=p.beat[i]<0?3:p.owner[i]==Dish.SCAR?1:p.side[i]==d.num[i]?0:2;}
      default->{for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK||d.fix[i]==Dish.HOST)e+=p.beat[i]<0?3:p.owner[i]==d.num[i]?0:p.owner[i]==Dish.SCAR?1:2;}}
    return Math.max(1,e);}
  static int[] free(Dish d){return java.util.stream.IntStream.range(0,d.w*d.w).filter(i->d.fix[i]==0).toArray();}
  /** Tries every single edit, takes the best. sideways: also takes equal ones. Returns edits used or -1. */
  int greedy(Dish d,Random r,boolean sideways,int max){int[] o=new int[d.w*d.w],fr=free(d);int e=err(d,o),c=0;
    for(int k=1;k<=max;k++){int best=9999,ties=0,bp=-1,bo=0;for(int q:fr){int was=o[q];for(int a=0;a<=d.organs;a++){if(a==was||c-Dish.COST[was]+Dish.COST[a]>d.marrow)continue;o[q]=a;int ne=err(d,o);if(ne<best){best=ne;ties=1;bp=q;bo=a;}else if(ne==best&&r.nextInt(++ties)==0){bp=q;bo=a;}}o[q]=was;}
      if(bp<0||best>e||!sideways&&best==e)return -1;c+=Dish.COST[bo]-Dish.COST[o[bp]];o[bp]=bo;e=best;if(e==0)return k;}
    return -1;}
  /** Nudges one random thing, pulses, keeps it if not worse, sometimes keeps a worse one. Returns pulses used or -1. */
  int tinker(Dish d,Random r,int pulses){int[] o=new int[d.w*d.w],fr=free(d);int e=err(d,o),c=0;
    for(int k=1;k<=pulses;k++){int q=fr[r.nextInt(fr.length)],was=o[q],q2=-1,a;
      if(c>0&&r.nextInt(3)>0){do q=fr[r.nextInt(fr.length)];while(o[q]==0);was=o[q];} // touch something already placed: remove or shift
      if(was!=0&&r.nextInt(3)>0){q2=fr[r.nextInt(fr.length)];if(o[q2]!=0){k--;continue;}a=0;}else{a=was!=0?0:pick(d,r);}
      if(q2<0&&c-Dish.COST[was]+Dish.COST[a]>d.marrow){k--;continue;}
      o[q]=a;if(q2>=0)o[q2]=was;int ne=err(d,o);if(ne==0)return k;
      if(ne<=e||r.nextInt(10)==0){e=ne;if(q2<0)c+=Dish.COST[a]-Dish.COST[was];}else{o[q]=was;if(q2>=0)o[q2]=0;}}
    return -1;}
  /** Like greedy, but looks at every PAIR of edits each step: a player who plans two organs ahead. Up to 6 steps. */
  boolean pairs(Dish d,Random r){int[] o=new int[d.w*d.w],fr=free(d);int e=err(d,o),c=0;
    for(int step=0;step<6;step++){int best=9999,ties=0,a1=-1,x1=0,a2=-1,x2=0;
      for(int i=0;i<fr.length;i++){int p1=fr[i],w1=o[p1];for(int a=0;a<=d.organs;a++){if(a==w1)continue;int c1=c-Dish.COST[w1]+Dish.COST[a];o[p1]=a;
        for(int j=i+1;j<fr.length;j++){int p2=fr[j],w2=o[p2];for(int b=0;b<=d.organs;b++){if(b==w2&&j>i+1)continue;if(c1-Dish.COST[w2]+Dish.COST[b]>d.marrow)continue;o[p2]=b;int ne=err(d,o);
          if(ne<best||ne==best&&r.nextInt(++ties)==0){if(ne<best)ties=1;best=ne;a1=p1;x1=a;a2=p2;x2=b;}}o[p2]=w2;}}
        o[p1]=w1;}
      if(best>=e)return false;c+=Dish.COST[x1]-Dish.COST[o[a1]]+Dish.COST[x2]-Dish.COST[o[a2]];o[a1]=x1;o[a2]=x2;e=best;if(e==0)return true;}
    return false;}
  static int pick(Dish d,Random r){int k=1+r.nextInt(Math.min(3,d.organs));return k==3?3+r.nextInt(4):k;}
  static int[] randomLayout(Dish d,int[] fr,int marrow,Random r){int[] o=new int[d.w*d.w];int left=marrow;while(left>0){int a=pick(d,r);if(Dish.COST[a]>left)continue;int q=fr[r.nextInt(fr.length)];if(o[q]!=0)continue;o[q]=a;left-=Dish.COST[a];}return o;}
  // ---------- generator ----------
  /** One row of the stage table. */
  /** minGreedy: of 20 players who always make the one change that helps most, so many must get there. That is what makes a dish fair without help. */
  record Stage(String name,int strand,int w,int stones,int marks,int ears,int chasms,int hosts,int organs,int parLo,int parHi,int slack,int minTinker,int minGreedy){}
  static final Stage[] STAGES={
    //         name          strand w st mk er ch ho or parLo parHi slack minT minGreedy
    new Stage("REAVER",      0,7,7,2,0,0,0,1, 2,2,3, 700,20),
    new Stage("STALKER",     1,7,6,2,1,0,0,1, 2,3,3, 500,20),
    new Stage("SONIC",       2,7,4,2,0,1,0,6, 4,5,3, 100,14),
    new Stage("INFESTATION", 3,7,5,3,0,0,2,2, 3,4,3, 100,14),
    new Stage("GRAPPLER",    4,7,5,4,0,0,0,6, 4,5,3, 100,14),
  };
  long effort;
  int[] why=new int[11]; int solPar; int[] sol; int tinkerWins,greedyWins;
  Dish board(Stage s,long seed){Random r=new Random(seed*0x9E3779B97F4A7C15L^s.name.hashCode());while(true){Dish d=attempt(s,r);why[0]++;if(d!=null)return d;}}
  private Dish attempt(Stage s,Random r){
    Dish d=new Dish(s.strand,s.w);d.organs=s.organs;int w=s.w,n=w*w;
    for(int l=0;l<s.chasms;l++){boolean v=l%2==0;int q=2+r.nextInt(w-4);for(int i=0;i<w;i++){d.fix[v?i*w+q:q*w+i]=Dish.HOLLOW;if(i<w-1&&r.nextInt(3)==0){q=Math.max(1,Math.min(w-2,q+(r.nextBoolean()?1:-1)));d.fix[v?i*w+q:q*w+i]=Dish.HOLLOW;}}}
    if(!put(d,Dish.CATALYST,0,2,r))return null;
    for(int i=1;i<=s.hosts;i++)if(!put(d,Dish.HOST,i,2,r))return null;
    for(int i=0;i<s.marks;i++)if(!put(d,Dish.MARK,s.strand==Dish.STALKER?i+1:s.strand==Dish.INFESTATION?1+i%s.hosts:0,2,r))return null;
    for(int i=0;i<s.ears;i++)if(!put(d,Dish.EAR,0,2,r))return null;
    for(int i=0;i<s.stones;i++)if(!put(d,Dish.STONE,0,0,r))return null;
    int[] none=new int[n];p.run(d,none);
    if(s.chasms==0){for(int i=0;i<n;i++)if(d.fix[i]!=Dish.STONE&&p.beat[i]<0)return null;}
    else{int un=0;for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK&&p.beat[i]<0)un++;if(un==0)return null;}
    if(s.strand==Dish.SONIC){ // the numbers come from a layout that exists, so a solution is certain
      int[] fr=free(d);boolean ok=false;for(int k=0;k<300&&!ok;k++){int[] o=randomLayout(d,fr,s.parHi,r);p.run(d,o);ok=true;for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK){if(p.beat[i]<3)ok=false;d.num[i]=p.beat[i];}}if(!ok){why[1]++;return null;}}
    if(s.strand==Dish.GRAPPLER){int[] fr=free(d);boolean ok=false;for(int k=0;k<60&&!ok;k++){int[] o=randomLayout(d,fr,s.parHi,r);p.run(d,o);ok=true;for(int i=0;i<n;i++)if(d.fix[i]==Dish.MARK){if(p.beat[i]<0||p.owner[i]==Dish.SCAR)ok=false;else d.num[i]=p.side[i];}}if(!ok){why[1]++;return null;}}
    if(s.strand==Dish.INFESTATION){int[] fr=free(d);boolean ok=false;for(int k=0;k<60&&!ok;k++){int[] o=randomLayout(d,fr,s.parHi,r);p.run(d,o);ok=true;int[] per=new int[4];for(int i=0;i<n;i++){if(d.fix[i]==Dish.HOST&&p.beat[i]<0)ok=false;if(d.fix[i]==Dish.MARK){int ow=p.owner[i];if(p.beat[i]<0||ow==0||ow==Dish.SCAR)ok=false;else{d.num[i]=ow;per[ow]++;}}}
        for(int h=1;h<=s.hosts;h++)if(per[h]==0)ok=false;}if(!ok){why[1]++;return null;}}
    // too easy? cheap test first
    cap=5_000_000;int par=par(d,s.parHi,s.organs);if(par==-2){why[2]++;return null;}if(par<0){why[3]++;return null;}if(par<s.parLo){why[4]++;return null;}
    d.marrow=par+s.slack;solPar=par;sol=found;
    cap=Long.MAX_VALUE;effort=nodes;
    greedyWins=0;for(int k=0;k<20;k++)if(greedy(d,r,false,30)>0)greedyWins++;if(greedyWins<s.minGreedy){why[6]++;return null;}
    tinkerWins=0;for(int k=0;k<1000;k++)if(tinker(d,r,200)>0)tinkerWins++;if(tinkerWins<s.minTinker){why[5]++;return null;}
    return d;}
  private static boolean put(Dish d,int kind,int num,int gap,Random r){int w=d.w;for(int k=0;k<200;k++){int c=r.nextInt(w*w);if(d.fix[c]!=0)continue;boolean ok=true;if(gap>0)for(int i=0;i<w*w;i++)if((d.fix[i]==2||d.fix[i]>=4)&&Math.abs(i%w-c%w)+Math.abs(i/w-c/w)<gap)ok=false;if(!ok)continue;d.fix[c]=kind;d.num[c]=num;return true;}return false;}
}
