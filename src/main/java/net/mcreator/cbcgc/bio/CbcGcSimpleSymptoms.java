package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Server handlers for symptoms whose active gameplay parameters are specified. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcSimpleSymptoms {
    public static void addEffect(LivingEntity entity,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,int ticks,int amplifier) {
        entity.addEffect(new MobEffectInstance(effect,ticks,amplifier,false,true,!CbcGcOrganFailure.isInvoking()));
    }
    @SubscribeEvent
    public static void onCheck(CbcGcSymptomCheckEvent event) {
        LivingEntity entity=event.entity();
        if(entity.level().isClientSide || !entity.isAlive()) return;
        for(var symptom:CbcGcSymptomModules.ALL) {
            if(symptom.id().equals("photophobia") || symptom.id().equals("bleeding")) continue;
            tryEffect(event,symptom.id(),level->debugApply(entity,symptom.id(),level));
        }
    }

    private static void tryEffect(CbcGcSymptomCheckEvent event,String id,java.util.function.IntConsumer apply) {
        int level=event.effectiveLevel(id);
        if(level<1 || CbcGcSymptomDebug.status(id,level)!=CbcGcSymptomDebug.Support.FULL) return;
        double chance=event.effectiveChance(id);
        if(chance>0 && event.entity().getRandom().nextDouble()<chance) apply.accept(level);
    }

    public static void applyBlindness(LivingEntity entity,int level) {
        if(level>=1 && level<=5)
            addEffect(entity,MobEffects.BLINDNESS,(level+1)*5*20,0);
    }

    /** Level V removes half the full food bar, not half the current food or saturation. */
    public static void applyFatigue(LivingEntity entity,int level) {
        if(level>=1 && level<=5) {
            addEffect(entity,MobEffects.WEAKNESS,(20+10*(level-1))*20,level==5?1:0);
            if(level==5 && entity instanceof net.minecraft.world.entity.player.Player player) {
                var food=player.getFoodData();
                food.setFoodLevel(Math.max(0,food.getFoodLevel()-10));
                food.setSaturation(Math.min(food.getSaturationLevel(),food.getFoodLevel()));
            }
        }
    }

    /** Force-applies only effects with specified live parameters; no probability roll. */
    public static boolean debugApply(LivingEntity entity,String id,int level) {
        if(CbcGcSymptomDebug.status(id,level)!=CbcGcSymptomDebug.Support.FULL) return false;
        level=CbcGcTreatment.symptomLevel(entity,id,level);
        if(level<=0)return false;
        switch(id) {
            case "vomiting","convulsions","unconsciousness" -> { return CbcGcAnimatedSymptoms.start(entity,id,level); }
            case "nausea" -> addEffect(entity,MobEffects.CONFUSION,(level+1)*80,0);
            case "appetite_loss" -> addEffect(entity,MobEffects.HUNGER,(level+1)*80,level==5?2:1);
            case "headache" -> {
                if(level>=2) addEffect(entity,MobEffects.WEAKNESS,(level+1)*40,level==5?1:0);
                CbcGcSensorySymptoms.start(entity,id,level);
            }
            case "cough","dizziness","chills" -> CbcGcSensorySymptoms.start(entity,id,level);
            case "tinnitus","coordination_loss" -> CbcGcSensorySymptoms.start(entity,id,level);
            case "confusion","paralysis" -> CbcGcControlSymptoms.start(entity,id,level);
            case "photophobia" -> CbcGcPhotophobia.apply(entity,level);
            case "bleeding" -> { return CbcGcThinSkin.debugStart(entity,level); }
            case "fatigue" -> applyFatigue(entity,level);
            case "muscle_weakness" -> {
                int duration=(15+5*level)*20;
                addEffect(entity,MobEffects.WEAKNESS,duration,1);
                addEffect(entity,MobEffects.MOVEMENT_SLOWDOWN,duration,1);
                addEffect(entity,MobEffects.DIG_SLOWDOWN,duration,1);
            }
            case "critical_exhaustion" -> { return CbcGcCriticalExhaustion.start(entity,level); }
            case "neurological_syndrome" -> { return CbcGcNeurologicalSymptoms.start(entity,level); }
            case "respiratory_distress" -> { return CbcGcBreathing.start(entity,level); }
            case "organ_failure" -> { return CbcGcOrganFailure.start(entity,level); }
            case "blindness" -> applyBlindness(entity,level);
            case "fever" -> {
                net.mcreator.cbcgc.diagnostic.CbcGcExaminations.fever(entity,level,(10+10*(level-1))*20);
                addEffect(entity,MobEffects.WEAKNESS,(10+10*(level-1))*20,0);
                if(level>=4) addEffect(entity,MobEffects.HUNGER,(level==4?4:5)*20,0);
            }
            default -> { return false; }
        }
        return true;
    }

    private CbcGcSimpleSymptoms() { }
}
