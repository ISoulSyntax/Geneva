package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.bio.CbcGcSymptomModules;

/** Shared graph-puzzle rules, independent of rendering, camera and resource calculations. */
public final class ModuleConnectionRules {
    public enum Result { READY, TOO_FEW, DISCONNECTED, INVALID }
    public static final int COUNT=CbcGcPathogenModules.MVP.size(),MAX_EDGES=COUNT*3/2;
    public static int capacity(CbcGcPathogenModules.Module module) {
        if(module.category()==CbcGcPathogenModules.Category.TRANSMISSION)return 2;
        var symptom=CbcGcSymptomModules.find(module.id());
        return symptom==null?2:switch(symptom.severity()){case LIGHT->3;case MEDIUM->2;case HEAVY->1;};
    }
    public static int encode(int a,int b){return Math.min(a,b)*COUNT+Math.max(a,b);}
    public static Result validate(boolean[] present,int[] edges) {
        if(present.length!=COUNT || edges.length>MAX_EDGES)return Result.INVALID;
        int[] degree=new int[COUNT];boolean[][] adjacent=new boolean[COUNT][COUNT];
        for(int edge:edges) {
            if(edge<0 || edge>=COUNT*COUNT)return Result.INVALID;
            int a=edge/COUNT,b=edge%COUNT;
            if(a>=b || !present[a] || !present[b] || adjacent[a][b])return Result.INVALID;
            adjacent[a][b]=adjacent[b][a]=true;degree[a]++;degree[b]++;
            if(degree[a]>capacity(CbcGcPathogenModules.MVP.get(a))
                    || degree[b]>capacity(CbcGcPathogenModules.MVP.get(b)))return Result.INVALID;
        }
        int count=0,start=-1;
        for(int i=0;i<COUNT;i++)if(present[i]){count++;start=i;}
        if(count==0)return Result.TOO_FEW;
        if(count==1)return Result.READY;
        boolean[] visited=new boolean[COUNT];int[] queue=new int[COUNT];
        int first=0,last=0;queue[last++]=start;visited[start]=true;
        while(first<last) {
            int current=queue[first++];
            for(int i=0;i<COUNT;i++)if(adjacent[current][i] && !visited[i]) {
                visited[i]=true;queue[last++]=i;
            }
        }
        return last==count?Result.READY:Result.DISCONNECTED;
    }
    private ModuleConnectionRules(){ }
}
