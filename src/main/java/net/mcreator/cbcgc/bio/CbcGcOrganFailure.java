package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcOrganFailure {
    private static final ThreadLocal<Boolean> INVOKING=ThreadLocal.withInitial(()->false);
    private static final class Attack { final String symptom; int remaining; Attack(String id,int ticks){symptom=id;remaining=ticks;} }
    private static final java.util.Map<LivingEntity,Attack> ACTIVE=new java.util.WeakHashMap<>();
    public static boolean isInvoking(){return INVOKING.get();}
    public static java.util.List<String> pool(int level) {
        if(level<1 || level>5) return java.util.List.of();
        return CbcGcSymptomModules.ALL.stream().filter(s->!s.id().equals("cough") && !s.id().equals("organ_failure"))
                .filter(s->!CbcGcAnimatedSymptoms.IDS.contains(s.id())) // approved organ pool still excludes animation symptoms
                .filter(s->CbcGcSymptomDebug.supports(s.id(),level)).filter(s->switch(level) {
                    case 1,2 -> s.severity()==CbcGcSymptomModules.Severity.LIGHT;
                    case 3 -> s.severity()!=CbcGcSymptomModules.Severity.HEAVY;
                    case 4 -> s.severity()==CbcGcSymptomModules.Severity.MEDIUM;
                    default -> s.severity()!=CbcGcSymptomModules.Severity.LIGHT;
                }).map(CbcGcSymptomModules.Symptom::id).toList();
    }
    public static int duration(String id,int level) {
        return switch(id) {
            case "fatigue" -> (10+10*level)*20;
            case "fever" -> level*200;
            case "blindness" -> (level+1)*100;
            case "muscle_weakness" -> (15+5*level)*20;
            case "critical_exhaustion" -> 100;
            case "neurological_syndrome" -> (5+5*level)*20;
            case "respiratory_distress" -> 1200;
            case "bleeding" -> (level<=2?4:level<=4?5:6)*20;
            case "nausea","appetite_loss" -> (level+1)*80;
            case "photophobia" -> (level+1)*20;
            default -> CbcGcSensorySymptoms.durationTicks(id,level);
        };
    }
    public static boolean start(LivingEntity entity,int level) {
        if(level<1 || level>5 || !entity.isAlive() || entity.level().isClientSide || ACTIVE.containsKey(entity)) return false;
        var options=new java.util.ArrayList<>(pool(level));
        while(!options.isEmpty()) {
            String selected=options.remove(entity.getRandom().nextInt(options.size()));
            int treated=CbcGcTreatment.symptomLevel(entity,selected,level);
            if(treated==0)return false; // A prevented attack must not reroll into another symptom.
            boolean applied;
            INVOKING.set(true);
            try { applied=CbcGcSimpleSymptoms.debugApply(entity,selected,level); }
            finally { INVOKING.remove(); }
            if(!applied) continue; // unavailable target/cooldown: retry remaining equally likely eligible symptoms
            int ticks=duration(selected,treated);
            ACTIVE.put(entity,new Attack(selected,ticks));
            entity.addEffect(new MobEffectInstance(CbcGcModMobEffects.ORGAN_FAILURE,ticks,level-1,false,false,true));
            return true;
        }
        return false;
    }
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity entity) || entity.level().isClientSide) return;
        var attack=ACTIVE.get(entity); if(attack==null) return;
        if(!entity.isAlive()) { clear(entity); return; }
        if(attack.symptom.equals("respiratory_distress")) {
            if(!CbcGcBreathing.active(entity)) clear(entity);
            else {
                var marker=entity.getEffect(CbcGcModMobEffects.ORGAN_FAILURE);
                if(marker==null || marker.getDuration()<20)
                    entity.addEffect(new MobEffectInstance(CbcGcModMobEffects.ORGAN_FAILURE,40,marker==null?0:marker.getAmplifier(),false,false,true));
            }
        } else if(--attack.remaining<=0) clear(entity);
    }
    private static void clear(LivingEntity entity) {
        ACTIVE.remove(entity); entity.removeEffect(CbcGcModMobEffects.ORGAN_FAILURE);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){clear(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){clear(e.getEntity());}
    private CbcGcOrganFailure() { }
}
