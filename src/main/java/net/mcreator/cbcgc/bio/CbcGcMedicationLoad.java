package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.CbcGcOrganRules.System;
import net.mcreator.cbcgc.bio.CbcGcTreatment.Aid;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.mcreator.cbcgc.diagnostic.CbcGcExaminations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Fictional dose equivalents. All forms share one pool per drug, independent of therapeutic timers. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcMedicationLoad {
    public static final String KEY="cbc_gc_medication_load";
    static final String STRAIN="cbc_gc_recovery_strain";
    private static final Aid[] DRUGS=java.util.Arrays.stream(Aid.values()).filter(Aid::tablet).toArray(Aid[]::new);
    private static double amount(CompoundTag tag,Aid drug) {
        double value=tag.getDouble(drug.id);
        return Double.isFinite(value)?Math.clamp(value,0,8):0;
    }
    static void take(ServerPlayer player,Aid drug) {
        var root=player.getPersistentData();
        var tag=root.getCompound(KEY);
        tag.putDouble(drug.id,Math.min(8,amount(tag,drug)+1));
        root.put(KEY,tag);
    }
    // Independent game balance profiles: fraction of the burden handled by the liver.
    private static double hepatic(Aid drug) {
        return switch(drug) {
            case PARACETAMOL,DEXTROMETHORPHAN -> .9;
            case FAVIPIRAVIR,ONDANSETRON -> .75;
            case ASPIRIN -> .4;
            case PENICILLIN,TRANEXAMIC,LAMIVUDINE -> .1;
            default -> throw new IllegalArgumentException("Not a drug: "+drug);
        };
    }
    public record Stress(double liver,double kidneys,double excess) {
        static final Stress NONE=new Stress(0,0,0);
        int severity() { return excess>=3?3:excess>=1.5?2:excess>0?1:0; }
        double forOrgan(System organ) {
            return switch(organ) {
                case LIVER -> liver;
                case KIDNEYS -> kidneys;
                default -> 0;
            };
        }
    }
    private static double overlap(CompoundTag tag) {
        return Math.min(1,Math.min(amount(tag,Aid.ASPIRIN),amount(tag,Aid.PARACETAMOL)));
    }
    static Stress stress(CompoundTag tag) {
        double total=0,liver=0,peak=0;
        for(var drug:DRUGS) {
            double load=amount(tag,drug);
            total+=load;
            liver+=load*hepatic(drug);
            peak=Math.max(peak,load);
        }
        if(total==0)return Stress.NONE;
        // Repeated doses, a mixed course and overlapping antipyretics can each contribute.
        double excess=Math.max(peak-2,total-3)+overlap(tag);
        if(excess<=0)return Stress.NONE;
        double intensity=Math.min(1,excess/3);
        return new Stress(intensity*liver/total,intensity*(total-liver)/total,excess);
    }
    private static double organRate(ServerPlayer p,System system) {
        return CbcGcOrganEffectRules.clearance(CbcGcOrganEffects.tier(p,system));
    }
    private static double perSecond(Aid drug,double liver,double kidneys,boolean infusion) {
        double share=hepatic(drug);
        return (share*liver+(1-share)*kidneys)*(infusion?1.5:1)/Math.max(120,drug.seconds);
    }
    static void advance(ServerPlayer p,int ticks,Stress stress,boolean infusion) {
        var root=p.getPersistentData();
        if(!root.contains(KEY))return;
        var tag=root.getCompound(KEY);
        double liver=organRate(p,System.LIVER),kidneys=organRate(p,System.KIDNEYS);
        boolean remaining=false;
        for(var drug:DRUGS) {
            if(!tag.contains(drug.id))continue;
            double next=amount(tag,drug)-perSecond(drug,liver,kidneys,infusion)*ticks/20;
            if(next>1e-8) {
                tag.putDouble(drug.id,next);
                remaining=true;
            } else tag.remove(drug.id);
        }
        if(!remaining)root.remove(KEY);
        if(stress.excess<=0) {
            tag.remove("Pulse");
            return;
        }
        int pulse=tag.getInt("Pulse")-ticks;
        if(pulse<=0) {
            // Brief episodes, no diagnosis message, no removal of independent effects.
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION,120,0,false,false,false));
            if(stress.severity()>=2)p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,200,0,false,false,false));
            if(stress.severity()>=3)p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN,240,1,false,false,false));
            pulse=400;
        }
        tag.putInt("Pulse",pulse);
    }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer player && event.getNewDamage()>0)
            player.getPersistentData().putInt(STRAIN,15*20);
    }
    private static double foodRate(int food) { return food>=18?1.25:food<7?.5:1; }
    private static double strainRate(int strain) { return strain>0?.25:1; }
    static double recovery(ServerPlayer player,int ticks) {
        var root=player.getPersistentData();
        int strain=root.getInt(STRAIN);
        if(strain>ticks)root.putInt(STRAIN,strain-ticks);
        else if(strain>0)root.remove(STRAIN);
        return foodRate(player.getFoodData().getFoodLevel())*strainRate(strain);
    }
    /** Only sent to the authorized progression inspector. Never run the metabolism or drain the IV here. */
    static CompoundTag snapshot(ServerPlayer player) {
        var root=player.getPersistentData();
        var loads=root.getCompound(KEY);
        var timers=root.getCompound(CbcGcTreatment.KEY);
        var care=CbcGcCouchBlock.rest(player);
        var stress=stress(loads);
        var data=new CompoundTag();
        int food=player.getFoodData().getFoodLevel(),strain=root.getInt(STRAIN);
        data.putInt("Food",food);
        data.putDouble("FoodRate",foodRate(food));
        data.putInt("StrainTicks",strain);
        data.putDouble("StrainRate",strainRate(strain));
        data.putString("Care",care.care().name().toLowerCase(java.util.Locale.ROOT));
        data.putDouble("CareRate",care.care().multiplier);
        data.putDouble("Recovery",foodRate(food)*strainRate(strain)*care.care().multiplier);
        data.putInt("BagTicks",care.stand()==null?-1:care.remainingTicks());
        data.putInt("Severity",stress.severity());
        data.putDouble("Excess",stress.excess());
        data.putDouble("LiverStress",stress.liver());
        data.putDouble("KidneyStress",stress.kidneys());
        data.putInt("Pulse",stress.excess()>0?loads.getInt("Pulse"):0);
        data.putDouble("Overlap",overlap(loads));
        double liver=organRate(player,System.LIVER),kidneys=organRate(player,System.KIDNEYS);
        data.putDouble("LiverRate",liver);
        data.putDouble("KidneyRate",kidneys);
        data.putInt("BleedExtra",CbcGcOrganEffectRules.bleedExtraSeconds(CbcGcOrganEffects.tier(player,System.LIVER)));
        data.putLong("BleedTicks",Math.max(0,root.getLong(CbcGcThinSkin.UNTIL)-player.level().getGameTime()));
        data.putInt("Temperature",CbcGcExaminations.temperatureReading(player));
        var drugs=new ListTag();
        double total=0;
        for(var drug:DRUGS) {
            double amount=amount(loads,drug);
            int timer=drug.seconds>0?Math.max(0,timers.getInt(drug.id)):0;
            if(amount==0 && timer==0)continue;
            var row=new CompoundTag();
            row.putString("Id",drug.id);
            row.putInt("Seconds",timer);
            row.putDouble("Load",amount);
            row.putDouble("PerMinute",amount==0?0:60*perSecond(drug,liver,kidneys,care.care()==CbcGcCouchBlock.Care.INFUSION));
            total+=amount;
            drugs.add(row);
        }
        data.putDouble("Total",total);
        data.put("Drugs",drugs);
        return data;
    }
    private CbcGcMedicationLoad() {}
}
