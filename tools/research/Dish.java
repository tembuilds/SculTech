import java.util.*;
/** The complete rules of Pulse Culture: one dish, one pulse, five laws. No Minecraft, no randomness. */
final class Dish {
  static final int REAVER=0,STALKER=1,SONIC=2,INFESTATION=3,GRAPPLER=4;
  /** Fixed cells. MARK is a claw, prey (num = order), bell (num = beat) or corpse (num = its host) or anchor (num = the side it must be reached from: up, right, down, left). HOST num = its brood. */
  static final int FLESH=0,STONE=1,CATALYST=2,HOLLOW=3,EAR=4,MARK=5,HOST=6;
  /** Organs. 3..6 = throat facing up, right, down, left. */
  static final int NONE=0,BONE=1,CYST=2,THROAT=3;
  static final int[] COST={0,1,2,3,3,3,3};
  static final int[] DX={0,1,0,-1},DY={-1,0,1,0};
  static final int SCAR=15,NEVER=999;

  final int strand,w; final int[] fix,num; int marrow,organs/*highest allowed organ*/;
  Dish(int strand,int w){this.strand=strand;this.w=w;fix=new int[w*w];num=new int[w*w];}

  static int cost(int[] o){int s=0;for(int x:o)s+=COST[x];return s;}

  /** Reusable result of a pulse. */
  static final class Pulse {
    final int[] beat=new int[81],owner=new int[81],side=new int[81];
    final int[] touched=new int[81],touchBeat=new int[81]; int touches; // flesh cells in the order growth first reached for them (solver only)
    private final int[][] qc=new int[3][512],qo=new int[3][512],qf=new int[3][512]; private final int[] qn=new int[3]; private final int[] fresh=new int[81]; private final boolean[] seen=new boolean[81];
    private void send(int c,int o,int f,int T){int s=T%3;qc[s][qn[s]]=c;qf[s][qn[s]]=f+2&3;qo[s][qn[s]++]=o;}
    private void touch(Dish d,int c,int T){if(!seen[c]&&d.fix[c]==FLESH){seen[c]=true;touched[touches]=c;touchBeat[touches++]=T;}}

    /** Runs the whole pulse. cut: stop as soon as the law is broken for good (solver only). */
    void run(Dish d,int[] organ){
      int n=d.w*d.w;touches=0;qn[0]=qn[1]=qn[2]=0;
      for(int i=0;i<n;i++){beat[i]=-1;owner[i]=0;seen[i]=false;if(d.fix[i]==CATALYST)fresh[0]=i;}
      beat[fresh[0]]=0;reach(d,organ,fresh[0],0);
      for(int T=1,quiet=0;quiet<2;T++){
        int s=T%3,m=0;
        for(int k=0;k<qn[s];k++){int c=qc[s][k],o=qo[s][k],f=qf[s][k];
          if(beat[c]<0){beat[c]=T;owner[c]=o;side[c]=f;fresh[m++]=c;}
          else if(beat[c]==T&&(owner[c]!=o||d.strand==GRAPPLER&&d.fix[c]==MARK&&side[c]!=f))owner[c]=SCAR;}
        qn[s]=0;quiet=m==0?quiet+1:0;
        for(int k=0;k<m;k++){int c=fresh[k];if(d.fix[c]==HOST)owner[c]=d.num[c];if(owner[c]!=SCAR&&d.fix[c]!=MARK&&d.fix[c]!=EAR)reach(d,organ,c,T);}
      }
    }
    private void reach(Dish d,int[] organ,int c,int T){
      int w=d.w,x=c%w,y=c/w;
      if(organ[c]>=THROAT){int f=organ[c]-THROAT;
        while(true){x+=DX[f];y+=DY[f];if(x<0||y<0||x>=w||y>=w)return;int q=y*w+x,k=d.fix[q];
          if(k==HOLLOW)continue;if(k==STONE||k==CATALYST)return;
          touch(d,q,T);if(organ[q]==BONE)return;
          if(beat[q]<0)send(q,owner[c],f,T+(organ[q]==CYST?2:1));
          if(k!=FLESH||organ[q]>=THROAT)return;}}
      for(int f=0;f<4;f++){int X=x+DX[f],Y=y+DY[f];if(X<0||Y<0||X>=w||Y>=w)continue;int q=Y*w+X,k=d.fix[q];
        if(k==STONE||k==HOLLOW||k==CATALYST)continue;
        touch(d,q,T);if(organ[q]==BONE||beat[q]>=0)continue;
        send(q,owner[c],f,T+(organ[q]==CYST?2:1));}
    }
  }

  /** 0 = law fulfilled; else the first beat at which it was broken for good, NEVER if something simply was not reached. */
  int broken(Pulse p){int n=w*w,bad=NEVER+1;
    switch(strand){
      case REAVER->{int lo=NEVER,hi=0;boolean all=true;for(int i=0;i<n;i++)if(fix[i]==MARK){int b=p.beat[i];if(b<0)all=false;else{lo=Math.min(lo,b);hi=Math.max(hi,b);}}return all&&lo==hi?0:lo;}
      case STALKER->{int[] at={0,-1,-1,-1,-1};int m=0;for(int i=0;i<n;i++)if(fix[i]==MARK){at[num[i]]=p.beat[i]<0?NEVER:p.beat[i];m=Math.max(m,num[i]);}
        for(int k=2;k<=m;k++)if(at[k]<=at[k-1])bad=Math.min(bad,at[k]);if(at[m]==NEVER)bad=Math.min(bad,NEVER);
        for(int i=0;i<n;i++)if(fix[i]==EAR&&p.beat[i]>=0){boolean ok=true;for(int k=1;k<=m;k++)ok&=at[k]<p.beat[i];if(!ok)bad=Math.min(bad,p.beat[i]);}}
      case SONIC->{for(int i=0;i<n;i++)if(fix[i]==MARK&&p.beat[i]!=num[i])bad=Math.min(bad,p.beat[i]<0?num[i]:Math.min(num[i],p.beat[i]));}
      case GRAPPLER->{for(int i=0;i<n;i++)if(fix[i]==MARK){if(p.beat[i]<0)bad=Math.min(bad,NEVER);else if(p.owner[i]==SCAR||p.side[i]!=num[i])bad=Math.min(bad,p.beat[i]);}}
      default->{for(int i=0;i<n;i++)if(fix[i]==MARK||fix[i]==HOST){if(p.beat[i]<0)bad=Math.min(bad,NEVER);else if(p.owner[i]!=num[i])bad=Math.min(bad,p.beat[i]);}}
    }
    return bad>NEVER?0:bad;}

  String draw(int[] o){StringBuilder s=new StringBuilder();for(int y=0;y<w;y++){for(int x=0;x<w;x++)s.append(String.format("%4s",glyph(y*w+x,o)));s.append('\n');}return s.toString();}
  private String glyph(int c,int[] o){return switch(fix[c]){case STONE->"#";case CATALYST->"@";case HOLLOW->"~";case EAR->"e";
      case MARK->switch(strand){case REAVER->"Cl";case STALKER->"P"+num[c];case SONIC->"b"+num[c];case GRAPPLER->"a"+"^>v<".charAt(num[c]);default->"c"+num[c];};case HOST->"H"+num[c];
      default->switch(o[c]){case 0->".";case BONE->"X";case CYST->"o";default->""+"^>v<".charAt(o[c]-THROAT);};};}
  String beats(int[] o){Pulse p=new Pulse();p.run(this,o);StringBuilder s=new StringBuilder();for(int y=0;y<w;y++){for(int x=0;x<w;x++){int c=y*w+x;
      String q=fix[c]==STONE?"#":fix[c]==HOLLOW?"~":o[c]==BONE?"X":p.beat[c]<0?"-":p.owner[c]==SCAR?"x"+p.beat[c]:strand==INFESTATION?p.beat[c]+""+" ab c".charAt(p.owner[c]):""+p.beat[c];s.append(String.format("%4s",q.trim()));}s.append('\n');}return s.toString();}
}
