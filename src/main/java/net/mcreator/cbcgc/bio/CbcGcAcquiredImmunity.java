package net.mcreator.cbcgc.bio;

import java.util.*;
import net.minecraft.nbt.*;

/** Two weighted acquired pairs, separate from immutable innate code. One persisted learning task per host. */
public final class CbcGcAcquiredImmunity {
    public record Exposure(UUID strain,long episode,List<Integer> code,int innate,double recognition) {
        public Exposure {code=List.copyOf(code);}
    }
    private static final class Pair {
        final int id;double strength;
        Pair(int id,double strength){this.id=id;this.strength=strength;}
    }
    private final List<Pair> pairs=new ArrayList<>(2);
    private final Map<UUID,Long> attempted=new HashMap<>();
    private UUID learningStrain;
    private long learningEpisode;
    private int learningPair=-1;

    public double protection(List<Integer> innate,List<Integer> code) {
        double matches=0;
        for(int id:code) {
            if(innate.contains(id))matches++;
            else for(var pair:pairs)if(pair.id==id)matches+=pair.strength;
        }
        return CbcGcProgressionRules.clamp(matches/Math.max(1,code.size()));
    }
    public List<Integer> code(List<Integer> innate) {
        var result=new ArrayList<>(innate);
        for(var pair:pairs)if(!result.contains(pair.id) && result.size()<7)result.add(pair.id);
        return List.copyOf(result);
    }
    public Map<Integer,Double> strengths() {
        var result=new LinkedHashMap<Integer,Double>();for(var pair:pairs)result.put(pair.id,pair.strength);return Map.copyOf(result);
    }
    public void death() {for(var pair:pairs)pair.strength=CbcGcProgressionRules.afterDeath(pair.strength);}
    boolean needsDecay() {
        return learningStrain!=null || !attempted.isEmpty() || pairs.stream().anyMatch(pair->pair.strength>0);
    }
    public void tick(List<Integer> innate,List<Exposure> exposures,long millis) {
        if(millis<=0)return;
        attempted.entrySet().removeIf(e->exposures.stream().noneMatch(x->x.strain().equals(e.getKey()) && x.episode()==e.getValue()));
        for(var pair:pairs)if(exposures.stream().noneMatch(x->x.code().contains(pair.id)))
            pair.strength=CbcGcProgressionRules.decay(pair.strength,millis);
        var target=exposures.stream().filter(x->x.strain().equals(learningStrain) && x.episode()==learningEpisode).findFirst().orElse(null);
        var current=pairs.stream().filter(p->p.id==learningPair).findFirst().orElse(null);
        if(target==null || current==null || current.strength>=1) {
            learningStrain=null;learningPair=-1;target=null;current=null;
            // Stable ordering, one new pair per infection episode, not repeated weakest-slot churn.
            for(var exposure:exposures.stream().sorted(Comparator.comparing(x->x.strain().toString())).toList()) {
                var existing=pairs.stream().filter(p->exposure.code().contains(p.id) && p.strength<1)
                        .min(Comparator.comparingDouble(p->p.strength)).orElse(null);
                if(existing==null && Objects.equals(attempted.get(exposure.strain()),exposure.episode()))continue;
                int candidate=exposure.code().stream().filter(id->!innate.contains(id))
                        .filter(id->pairs.stream().noneMatch(p->p.id==id)).findFirst().orElse(-1);
                if(existing==null && candidate<0)continue;
                if(existing==null) {
                    int capacity=Math.min(2,7-innate.size());
                    if(capacity<=0)continue;
                    if(pairs.size()>=capacity)pairs.remove(pairs.stream().min(Comparator.comparingDouble(p->p.strength)).orElseThrow());
                    existing=new Pair(candidate,0);pairs.add(existing);
                }
                current=existing;target=exposure;learningPair=current.id;
                learningStrain=target.strain();learningEpisode=target.episode();
                attempted.put(target.strain(),target.episode());break;
            }
        }
        if(target!=null && current!=null)current.strength=CbcGcProgressionRules.learning(current.strength,millis,target.innate(),target.recognition());
    }
    public CompoundTag save() {
        var tag=new CompoundTag();var rows=new ListTag();
        for(var pair:pairs) {var row=new CompoundTag();row.putInt("Pair",pair.id);row.putDouble("Strength",pair.strength);rows.add(row);}
        tag.put("Pairs",rows);
        if(learningStrain!=null) {
            tag.putUUID("LearningStrain",learningStrain);tag.putLong("LearningEpisode",learningEpisode);tag.putInt("LearningPair",learningPair);
        }
        var claims=new ListTag();attempted.forEach((id,episode)->{var row=new CompoundTag();row.putUUID("Strain",id);row.putLong("Episode",episode);claims.add(row);});
        tag.put("Attempted",claims);return tag;
    }
    public static CbcGcAcquiredImmunity load(CompoundTag tag,List<Integer> innate) {
        var result=new CbcGcAcquiredImmunity();var rows=tag.getList("Pairs",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(Math.max(0,7-innate.size()),Math.min(2,rows.size()));i++) {
            var row=rows.getCompound(i);int id=row.getInt("Pair");double strength=row.getDouble("Strength");
            if(id<0 || id>=CbcGcImmuneCodes.PAIR_COUNT || innate.contains(id) || !Double.isFinite(strength)
                    || strength<0 || strength>1 || result.pairs.stream().anyMatch(p->p.id==id))continue;
            result.pairs.add(new Pair(id,strength));
        }
        if(tag.hasUUID("LearningStrain") && result.pairs.stream().anyMatch(p->p.id==tag.getInt("LearningPair"))) {
            result.learningStrain=tag.getUUID("LearningStrain");result.learningEpisode=tag.getLong("LearningEpisode");
            result.learningPair=tag.getInt("LearningPair");
        }
        var claims=tag.getList("Attempted",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(CbcGcInfections.MAX_STRAINS,claims.size());i++) {
            var row=claims.getCompound(i);if(row.hasUUID("Strain"))result.attempted.put(row.getUUID("Strain"),row.getLong("Episode"));
        }
        return result;
    }
}
