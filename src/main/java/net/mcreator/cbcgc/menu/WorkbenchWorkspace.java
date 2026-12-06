package net.mcreator.cbcgc.menu;

import java.util.UUID;
import java.util.Arrays;
import net.mcreator.cbcgc.bio.CbcGcPathogenModules;

/** Server-owned workspace. All coordinates and distances are canonical, never GUI pixels. */
public final class WorkbenchWorkspace {
    public static final int COUNT=ModuleConnectionRules.COUNT;
    public final WorkspaceConnectionGraph graph=new WorkspaceConnectionGraph(
            CbcGcPathogenModules.MVP.stream().mapToInt(ModuleConnectionRules::capacity).toArray());
    private final double[] x=new double[COUNT],y=new double[COUNT];
    private final UUID[] owners=new UUID[COUNT];
    private final long[] expiry=new long[COUNT];
    private boolean[] present=new boolean[COUNT];
    private long revision;
    public WorkbenchWorkspace() {
        for(int i=0;i<COUNT;i++){x[i]=315+(i%8)*42;y[i]=112+(i/8)*38;}
    }
    public long revision(){return revision;}
    public double x(int i){return x[i];}
    public double y(int i){return y[i];}
    public UUID owner(int i){return owners[i];}
    public void release(UUID player) {
        for(int i=0;i<COUNT;i++)if(player.equals(owners[i])){owners[i]=null;revision++;}
    }
    public void tick(boolean[] installed,long tick,java.util.function.Predicate<UUID> watching) {
        String old=graph.saveState();
        boolean changed=!Arrays.equals(present,installed);
        present=installed.clone();
        for(int i=0;i<COUNT;i++)if(owners[i]!=null && (!present[i] || expiry[i]<tick || !watching.test(owners[i]))) {
            owners[i]=null;changed=true;
        }
        if(changed)WorkspaceCollisions.resolve(x,y,present,-1);
        graph.update(x,y,present,.05);
        if(changed || !old.equals(graph.saveState()))revision++;
    }
    public boolean begin(UUID player,int i,long tick) {
        if(!valid(i) || !present[i] || (owners[i]!=null && !player.equals(owners[i])))return false;
        release(player);owners[i]=player;expiry[i]=tick+60;revision++;return true;
    }
    public boolean move(UUID player,int i,double nx,double ny,long tick) {
        if(!valid(i) || !player.equals(owners[i]) || !present[i] || !Double.isFinite(nx) || !Double.isFinite(ny))return false;
        double[] oldX=x.clone(),oldY=y.clone();
        x[i]=Math.max(298,Math.min(624,nx));y[i]=Math.max(86,Math.min(348,ny));
        expiry[i]=tick+60;
        // Other players' held items are obstacles, never pushed by this drag.
        for(int j=0;j<COUNT;j++)if(j!=i && owners[j]!=null && present[j]
                && Math.abs(x[i]-x[j])<42 && Math.abs(y[i]-y[j])<42) {
            System.arraycopy(oldX,0,x,0,COUNT);System.arraycopy(oldY,0,y,0,COUNT);return false;
        }
        WorkspaceCollisions.resolve(x,y,present,i);
        for(int j=0;j<COUNT;j++)if(j!=i && owners[j]!=null && (x[j]!=oldX[j] || y[j]!=oldY[j])) {
            System.arraycopy(oldX,0,x,0,COUNT);System.arraycopy(oldY,0,y,0,COUNT);return false;
        }
        graph.update(x,y,present,.05);revision++;return true;
    }
    public boolean disconnect(UUID player,int i,int slot) {
        if(!editable(player,i) || slot<0 || slot>=graph.capacity(i))return false;
        var edge=graph.edgeAt(i,slot);
        if(edge!=null && (!editable(player,edge.a()) || !editable(player,edge.b())))return false;
        graph.disconnect(i,slot);revision++;return true;
    }
    public WorkspaceConnectionGraph.EditResult connect(UUID player,int i,int slot,int target,int targetSlot) {
        if(!editable(player,i) || !editable(player,target))return WorkspaceConnectionGraph.EditResult.MISSING;
        var old=slot>=0 && slot<graph.capacity(i)?graph.edgeAt(i,slot):null;
        if(old!=null && (!editable(player,old.a()) || !editable(player,old.b())))return WorkspaceConnectionGraph.EditResult.MISSING;
        var result=graph.connect(i,slot,target,targetSlot,x,y,present);
        if(result==WorkspaceConnectionGraph.EditResult.CONNECTED)revision++;
        return result;
    }
    private boolean editable(UUID player,int i){return valid(i) && present[i] && (owners[i]==null || player.equals(owners[i]));}
    private static boolean valid(int i){return i>=0 && i<COUNT;}
    public boolean busy(){for(var owner:owners)if(owner!=null)return true;return false;}
    public int[] positions() {
        int[] values=new int[COUNT*2];
        for(int i=0;i<COUNT;i++){values[i*2]=(int)Math.round(x[i]*1000);values[i*2+1]=(int)Math.round(y[i]*1000);}
        return values;
    }
    public boolean restore(int[] values,String links) {
        if(values.length!=COUNT*2)return false;
        for(int i=0;i<COUNT;i++)if(values[i*2]<298000 || values[i*2]>624000 || values[i*2+1]<86000 || values[i*2+1]>348000)return false;
        if(!graph.restoreState(links))return false;
        for(int i=0;i<COUNT;i++){x[i]=values[i*2]/1000.0;y[i]=values[i*2+1]/1000.0;}
        Arrays.fill(owners,null);Arrays.fill(expiry,0);
        revision++;return true;
    }
}
