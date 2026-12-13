package net.mcreator.cbcgc.bio;

import java.util.*;
import net.minecraft.nbt.*;

/** Per-player, server-only online clocks. No compatibility code is stored here. */
final class CbcGcImmunization {
    private static final long MINUTE=60_000L, VACCINE=720*MINUTE, FULL=240*MINUTE;
    private static final int[] MINUTES={0,10,20,40,80,240};
    private final Map<Integer,Long> vaccines=new LinkedHashMap<>();
    private final Map<UUID,Course> sera=new HashMap<>();
    private record Course(int rank,long remaining,long cure) {}

    void vaccinate(int pair) {
        vaccines.remove(pair);
        if(vaccines.size()==2) vaccines.remove(vaccines.keySet().iterator().next());
        vaccines.put(pair,VACCINE);
    }
    Set<Integer> pairs(){return Collections.unmodifiableSet(vaccines.keySet());}
    Map<Integer,Long> timers(){return Collections.unmodifiableMap(vaccines);}
    boolean empty(){return vaccines.isEmpty() && sera.isEmpty();}
    void death(){sera.clear();}
    boolean suppresses(UUID target){return sera.containsKey(target);}

    // Rank 5 is reserved for an exact match, including four out of four.
    void apply(UUID target,int rank) {
        var old=sera.get(target);
        if(rank<=0 || old!=null && old.rank()>rank)return;
        long cure=rank<5?0:old!=null && old.rank()==5?old.cure():5*MINUTE;
        sera.put(target,new Course(rank,MINUTES[rank]*MINUTE,cure));
    }
    double shield(UUID target,List<Integer> code,Map<UUID,List<Integer>> catalog) {
        var own=sera.get(target);
        int best=own==null?0:own.rank()==5?100:10*own.rank();
        for(var entry:sera.entrySet()) {
            var course=entry.getValue();
            if(course.rank()!=5 || course.remaining()<=FULL-30*MINUTE || target.equals(entry.getKey()))continue;
            int shared=0;
            for(int pair:catalog.getOrDefault(entry.getKey(),List.of()))if(code.contains(pair))shared++;
            best=Math.max(best,Math.min(60,shared*10));
        }
        return best/100d;
    }
    Set<UUID> advance(long millis) {
        vaccines.replaceAll((id,left)->left-millis);
        vaccines.values().removeIf(left->left<=0);
        Set<UUID> cured=new HashSet<>();
        sera.replaceAll((id,c)->{
            if(c.cure()>0 && c.cure()<=millis)cured.add(id);
            return new Course(c.rank(),c.remaining()-millis,Math.max(0,c.cure()-millis));
        });
        sera.values().removeIf(c->c.remaining()<=0);
        return cured;
    }
    CompoundTag save() {
        var tag=new CompoundTag();
        var slots=new ListTag();
        vaccines.forEach((id,left)->{
            var row=new CompoundTag();row.putInt("Pair",id);row.putLong("Left",left);slots.add(row);
        });
        tag.put("Slots",slots);
        var courses=new ListTag();
        sera.forEach((id,c)->{
            var row=new CompoundTag();row.putUUID("Target",id);row.putInt("Rank",c.rank());
            row.putLong("Left",c.remaining());row.putLong("Cure",c.cure());courses.add(row);
        });
        tag.put("Courses",courses);
        return tag;
    }
    static CbcGcImmunization load(CompoundTag tag,List<Integer> innate,Set<UUID> targets) {
        var result=new CbcGcImmunization();
        var slots=tag.getList("Slots",Tag.TAG_COMPOUND);
        for(int i=0;i<slots.size() && result.vaccines.size()<2;i++) {
            var row=slots.getCompound(i);int id=row.getInt("Pair");long left=row.getLong("Left");
            if(row.contains("Pair",Tag.TAG_INT) && id>=0 && id<25 && !innate.contains(id) && left>0 && left<=VACCINE)
                result.vaccines.putIfAbsent(id,left);
        }
        var courses=tag.getList("Courses",Tag.TAG_COMPOUND);
        for(int i=0;i<courses.size();i++) {
            var row=courses.getCompound(i);int rank=row.getInt("Rank");
            long left=row.getLong("Left"),cure=row.getLong("Cure");
            if(!row.hasUUID("Target") || !targets.contains(row.getUUID("Target")) || rank<1 || rank>5
                    || left<=0 || left>MINUTES[rank]*MINUTE || cure<0 || cure>Math.min(left,5*MINUTE))continue;
            result.sera.put(row.getUUID("Target"),new Course(rank,left,rank==5?cure:0));
        }
        return result;
    }
}
