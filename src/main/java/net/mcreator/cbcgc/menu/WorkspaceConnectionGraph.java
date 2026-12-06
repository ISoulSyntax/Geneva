package net.mcreator.cbcgc.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.mcreator.cbcgc.bio.CbcGcPathogenModules;

/** Shared pure graph. One perimeter anchor at each end is consumed by every connection. */
public class WorkspaceConnectionGraph {
    public static final double CONNECT_DISTANCE=105,RELEASE_DISTANCE=125;
    public enum EditResult { CONNECTED, SAME_MODULE, TARGET_FULL, TOO_FAR, MISSING, ALREADY_CONNECTED }
    public static final class Edge {
        private final int a,b,slotA,slotB;
        private boolean active=true;
        private double opacity;
        private boolean manual;
        Edge(int a,int b,int slotA,int slotB){this.a=a;this.b=b;this.slotA=slotA;this.slotB=slotB;}
        public int a(){return a;}
        public int b(){return b;}
        public int slotA(){return slotA;}
        public int slotB(){return slotB;}
        public double opacity(){return opacity;}
        public boolean active(){return active;}
    }
    private record Candidate(int a,int b,double distance) { }
    private final WorkspaceRadialAnchor[][] anchors;
    private final List<Edge> edges=new ArrayList<>();
    private final boolean[][] manualSlots,blocked;
    public WorkspaceConnectionGraph(int[] capacities) {
        anchors=new WorkspaceRadialAnchor[capacities.length][];
        manualSlots=new boolean[capacities.length][];blocked=new boolean[capacities.length][capacities.length];
        for(int i=0;i<capacities.length;i++) {
            if(capacities[i]<1 || capacities[i]>3)throw new IllegalArgumentException("Invalid anchor capacity");
            anchors[i]=new WorkspaceRadialAnchor[capacities[i]];
            manualSlots[i]=new boolean[capacities[i]];
            for(int j=0;j<capacities[i];j++)anchors[i][j]=new WorkspaceRadialAnchor(rest(i,j));
        }
    }
    public static int capacity(CbcGcPathogenModules.Module module) {
        return net.mcreator.cbcgc.menu.ModuleConnectionRules.capacity(module);
    }
    public int[] activeEdges() {
        return edges.stream().filter(Edge::active).mapToInt(e->
                net.mcreator.cbcgc.menu.ModuleConnectionRules.encode(e.a,e.b)).sorted().toArray();
    }
    public int activeDegree(int module){int count=0;for(var e:edges)if(e.active && (e.a==module || e.b==module))count++;return count;}
    public int capacity(int i){return anchors[i].length;}
    public WorkspaceRadialAnchor anchor(int i,int slot){return anchors[i][slot];}
    public List<Edge> edges(){return List.copyOf(edges);}
    public int degree(int i){int n=0;for(var e:edges)if(e.a==i || e.b==i)n++;return n;}
    public Edge edgeAt(int module,int slot) {
        for(var e:edges)if(e.active && ((e.a==module && e.slotA==slot)||(e.b==module && e.slotB==slot)))return e;
        return null;
    }
    public boolean disconnect(int module,int slot) {
        manualSlots[module][slot]=true;
        var e=edgeAt(module,slot);
        if(e==null)return false;
        disconnect(e);return true;
    }
    public void disconnect(Edge edge) {
        if(!edges.contains(edge))return;
        blocked[edge.a][edge.b]=blocked[edge.b][edge.a]=true;
        manualSlots[edge.a][edge.slotA]=manualSlots[edge.b][edge.slotB]=true;
        edge.active=false;
    }
    /** Transactional retarget: an invalid choice never destroys the previous connection. */
    public EditResult connect(int source,int slot,int target,int targetSlot,
            double[] x,double[] y,boolean[] present) {
        if(source<0 || target<0 || source>=anchors.length || target>=anchors.length
                || slot<0 || slot>=capacity(source) || !present[source] || !present[target])return EditResult.MISSING;
        if(source==target)return EditResult.SAME_MODULE;
        if(Math.hypot(x[source]-x[target],y[source]-y[target])>RELEASE_DISTANCE)return EditResult.TOO_FAR;
        var old=edgeAt(source,slot);
        for(var e:edges)if(e.active && ((e.a==source && e.b==target)||(e.a==target && e.b==source)))
            return EditResult.ALREADY_CONNECTED;
        boolean[] used=new boolean[capacity(target)];
        for(var e:edges)if(e.active && e!=old) {
            if(e.a==target)used[e.slotA]=true;if(e.b==target)used[e.slotB]=true;
        }
        double direction=Math.atan2(y[source]-y[target],x[source]-x[target]);
        int destination=targetSlot>=0?targetSlot:freeSlot(target,used,direction);
        if(destination<0 || destination>=capacity(target) || used[destination])return EditResult.TARGET_FULL;
        // Fading edges on the explicitly chosen source port may be retired now;
        // never reuse a port still occupied at the target.
        if(old!=null)disconnect(old);
        edges.removeIf(e->(e.a==source && e.slotA==slot)||(e.b==source && e.slotB==slot)
                || (!e.active && ((e.a==target && e.slotA==destination)||(e.b==target && e.slotB==destination))));
        manualSlots[source][slot]=manualSlots[target][destination]=true;
        blocked[source][target]=blocked[target][source]=false;
        int a=Math.min(source,target),b=Math.max(source,target);
        var created=new Edge(a,b,source==a?slot:destination,source==a?destination:slot);
        created.manual=true;edges.add(created);
        return EditResult.CONNECTED;
    }
    public int[] components(boolean[] present) {
        int[] component=new int[anchors.length];java.util.Arrays.fill(component,-1);
        int[] queue=new int[anchors.length];
        for(int start=0;start<anchors.length;start++)if(present[start] && component[start]<0) {
            int first=0,last=0;queue[last++]=start;component[start]=start;
            while(first<last) {
                int current=queue[first++];
                for(var e:edges)if(e.active) {
                    int next=e.a==current?e.b:e.b==current?e.a:-1;
                    if(next>=0 && present[next] && component[next]<0){component[next]=start;queue[last++]=next;}
                }
            }
        }
        return component;
    }
    public static int componentColor(int component) {
        // Golden-angle spacing avoids repeating a short palette for many isolated components.
        return 0xff000000|java.awt.Color.HSBtoRGB((float)((component*.61803398875)%1),.52f,.96f)&0xffffff;
    }
    public String saveState() {
        var text=new StringBuilder();
        for(int i=0;i<anchors.length;i++) {
            for(int s=0;s<capacity(i);s++)if(manualSlots[i][s])text.append("P ").append(i).append(' ').append(s).append('\n');
            for(int j=i+1;j<anchors.length;j++)if(blocked[i][j])text.append("B ").append(i).append(' ').append(j).append('\n');
        }
        for(var e:edges)if(e.active)text.append("E ").append(e.a).append(' ').append(e.b).append(' ')
                .append(e.slotA).append(' ').append(e.slotB).append(' ').append(e.manual?1:0).append('\n');
        return text.toString();
    }
    public boolean restoreState(String state) {
        if(state==null || state.length()>65536)return false;
        var restored=new WorkspaceConnectionGraph(java.util.Arrays.stream(anchors).mapToInt(a->a.length).toArray());
        try {
            for(var line:state.split("\n")) {
                if(line.isBlank())continue;
                var parts=line.split(" ");int a=Integer.parseInt(parts[1]),b=Integer.parseInt(parts[2]);
                if(a<0 || a>=anchors.length) return false;
                switch(parts[0]) {
                    case "P" -> {
                        if(parts.length!=3 || b<0 || b>=capacity(a))return false;
                        restored.manualSlots[a][b]=true;
                    }
                    case "B" -> {
                        if(parts.length!=3 || b<=a || b>=anchors.length)return false;
                        restored.blocked[a][b]=restored.blocked[b][a]=true;
                    }
                    case "E" -> {
                        if(parts.length!=6 || b<=a || b>=anchors.length)return false;
                        int sa=Integer.parseInt(parts[3]),sb=Integer.parseInt(parts[4]),manual=Integer.parseInt(parts[5]);
                        if(sa<0 || sa>=capacity(a) || sb<0 || sb>=capacity(b) || (manual!=0 && manual!=1)
                                || restored.hasEdge(a,b) || restored.edgeAt(a,sa)!=null || restored.edgeAt(b,sb)!=null)return false;
                        var edge=new Edge(a,b,sa,sb);edge.manual=manual==1;restored.edges.add(edge);
                    }
                    default -> {return false;}
                }
            }
        } catch(IllegalArgumentException | IndexOutOfBoundsException error){return false;}
        for(var e:restored.edges)if(restored.blocked[e.a][e.b])return false;
        edges.clear();edges.addAll(restored.edges);
        for(int i=0;i<anchors.length;i++) {
            System.arraycopy(restored.manualSlots[i],0,manualSlots[i],0,capacity(i));
            System.arraycopy(restored.blocked[i],0,blocked[i],0,anchors.length);
        }
        return true;
    }
    private double rest(int i,int slot){return -Math.PI/2+Math.PI*2*slot/anchors[i].length;}
    /** Display-only step: screen size and camera must never edit authoritative topology. */
    public void animate(double[] x,double[] y,double seconds) {
        double dt=Math.max(0,Math.min(.1,seconds)),fade=1-Math.exp(-9*dt);
        for(var e:edges)e.opacity+=((e.active?1:0)-e.opacity)*fade;
        edges.removeIf(e->!e.active && e.opacity<.003);
        for(int i=0;i<anchors.length;i++)for(int s=0;s<capacity(i);s++)
            if(edgeAt(i,s)==null)anchors[i][s].track(rest(i,s),dt);
        for(var e:edges) {
            double dx=x[e.b]-x[e.a],dy=y[e.b]-y[e.a];
            anchors[e.a][e.slotA].track(Math.atan2(dy,dx),dt);
            anchors[e.b][e.slotB].track(Math.atan2(-dy,-dx),dt);
        }
    }
    public boolean acceptSnapshot(String state) {
        var next=new WorkspaceConnectionGraph(java.util.Arrays.stream(anchors).mapToInt(a->a.length).toArray());
        if(!next.restoreState(state))return false;
        for(var old:edges) {
            var replacement=next.edgeAt(old.a,old.slotA);
            if(replacement!=null && replacement.b==old.b && replacement.slotB==old.slotB)
                replacement.opacity=old.opacity;
            else {
                boolean occupied=next.edgeAt(old.a,old.slotA)!=null || next.edgeAt(old.b,old.slotB)!=null;
                if(!occupied){old.active=false;next.edges.add(old);}
            }
        }
        edges.clear();edges.addAll(next.edges);
        return true;
    }
    public void update(double[] x,double[] y,boolean[] present,double seconds) {
        if(x.length!=anchors.length || y.length!=x.length || present.length!=x.length)throw new IllegalArgumentException();
        double dt=Math.max(0,Math.min(.1,seconds)),fade=1-Math.exp(-9*dt);
        for(int i=0;i<anchors.length;i++)if(!present[i]) {
            java.util.Arrays.fill(manualSlots[i],false);
            for(int j=0;j<anchors.length;j++)blocked[i][j]=blocked[j][i]=false;
        }
        for(var e:edges) {
            double distance=Math.hypot(x[e.a]-x[e.b],y[e.a]-y[e.b]);
            boolean eligible=present[e.a] && present[e.b] && !blocked[e.a][e.b];
            e.active=eligible && distance<=(e.active?RELEASE_DISTANCE:CONNECT_DISTANCE);
            e.opacity+=((e.active?1:0)-e.opacity)*fade;
        }
        edges.removeIf(e->!e.active && e.opacity<.003);
        boolean[][] used=new boolean[anchors.length][];
        for(int i=0;i<anchors.length;i++)used[i]=new boolean[anchors[i].length];
        for(var e:edges){used[e.a][e.slotA]=true;used[e.b][e.slotB]=true;}
        var candidates=new ArrayList<Candidate>();
        for(int i=0;i<x.length;i++)if(present[i])for(int j=i+1;j<x.length;j++)if(present[j]) {
            double distance=Math.hypot(x[j]-x[i],y[j]-y[i]);
            if(distance<=CONNECT_DISTANCE && !blocked[i][j] && !hasEdge(i,j))candidates.add(new Candidate(i,j,distance));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance).thenComparingInt(Candidate::a).thenComparingInt(Candidate::b));
        for(var c:candidates) {
            double angle=Math.atan2(y[c.b]-y[c.a],x[c.b]-x[c.a]);
            boolean[] unavailableA=used[c.a].clone(),unavailableB=used[c.b].clone();
            for(int s=0;s<unavailableA.length;s++)unavailableA[s]|=manualSlots[c.a][s];
            for(int s=0;s<unavailableB.length;s++)unavailableB[s]|=manualSlots[c.b][s];
            int sa=freeSlot(c.a,unavailableA,angle),sb=freeSlot(c.b,unavailableB,angle+Math.PI);
            if(sa<0 || sb<0)continue;
            used[c.a][sa]=true;used[c.b][sb]=true;
            var e=new Edge(c.a,c.b,sa,sb);e.opacity=fade;edges.add(e);
        }
        for(int i=0;i<anchors.length;i++)for(int slot=0;slot<anchors[i].length;slot++)
            if(!used[i][slot])anchors[i][slot].track(rest(i,slot),dt);
        for(var e:edges) {
            double dx=x[e.b]-x[e.a],dy=y[e.b]-y[e.a];
            if(dx*dx+dy*dy<1e-10)continue;
            anchors[e.a][e.slotA].track(Math.atan2(dy,dx),dt);
            anchors[e.b][e.slotB].track(Math.atan2(-dy,-dx),dt);
        }
    }
    private boolean hasEdge(int a,int b){for(var e:edges)if(e.a==a && e.b==b)return true;return false;}
    private int freeSlot(int i,boolean[] used,double target) {
        int best=-1;double distance=Double.POSITIVE_INFINITY;
        for(int j=0;j<used.length;j++)if(!used[j]) {
            double d=Math.abs(WorkspaceRadialAnchor.shortestDelta(anchors[i][j].angle(),target));
            if(d<distance){best=j;distance=d;}
        }
        return best;
    }
}
