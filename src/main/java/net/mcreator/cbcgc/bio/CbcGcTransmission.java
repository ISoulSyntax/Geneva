package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Shared bounded exposure state. Blood hits/injections are explicit per-event rolls, not ambient exposure. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcTransmission {
    public enum Route {
        AIR("air_transmission"),CONTACT("contact_transmission"),OBJECT("object_transmission"),WATER("water_transmission");
        public final String module; Route(String module){this.module=module;}
    }
    public enum Result { ADDED,LOW_DOSE,FAILED_CHANCE,COOLDOWN,PROTECTED,INELIGIBLE,ALREADY_PRESENT,FULL }
    public static final String KEY="cbc_gc_bio_exposure";
    public static double chance(Route route,int level){return route==Route.AIR?(5+10*level)/100.0:level*.05;}
    public static int cooldownTicks(Route route){return route==Route.AIR?300:600;}
    public static int airRadius(int level){return CbcGcBioConfig.airRadius()+Math.max(0,Math.min(5,level)-3);}
    public static boolean recipient(LivingEntity target) {
        return target.isAlive() && !target.isSpectator() && (!(target instanceof ServerPlayer p)
                || !p.isCreative() && CbcGcBioConfig.transmitPlayers());
    }
    public static boolean contagious(CbcGcInfection infection,long now) {
        if(infection.cleared())return false;
        var phase=infection.snapshot(now).phase();return phase==CbcGcDiseaseCourse.Phase.LATENT
                || phase==CbcGcDiseaseCourse.Phase.ACTIVE || phase==CbcGcDiseaseCourse.Phase.DORMANT;
    }
    public static boolean has(LivingEntity target,java.util.UUID strain,long now) {
        return CbcGcInfections.list(target,now).stream().anyMatch(i->i.strainId().equals(strain));
    }
    public static long clock(LivingEntity entity){return ((ServerLevel)entity.level()).getServer().overworld().getGameTime();}
    public static Result immediate(LivingEntity target,CbcGcBioTrace trace,double chance,long now,double roll) {
        return immediate(target,trace,chance,now,roll,"direct");
    }
    private static Result immediate(LivingEntity target,CbcGcBioTrace trace,double chance,long now,double roll,String route) {
        if(!(target.level() instanceof ServerLevel l) || !l.getServer().isSameThread() || !recipient(target)
                || !trace.alive(now) || !Double.isFinite(roll) || roll<0 || roll>=1 || !Double.isFinite(chance) || chance<0 || chance>1) return Result.INELIGIBLE;
        if(has(target,trace.strain(),now)) return Result.ALREADY_PRESENT;
        chance *= CbcGcImmuneData.infectionMultiplier(target,trace.strain());
        Result outcome;
        if(roll>=chance)outcome=Result.FAILED_CHANCE;
        else {
            var result=CbcGcInfections.transmit(target,trace.infection(now),now);
            if(result==CbcGcInfections.Assignment.ADDED) {
                var data=target.getPersistentData().getCompound(KEY);data.remove(trace.strain().toString());target.getPersistentData().put(KEY,data);
                outcome=Result.ADDED;
            }
            else outcome=result==CbcGcInfections.Assignment.FULL?Result.FULL:Result.ALREADY_PRESENT;
        }
        CbcGcTransmissionDebug.roll(target,trace,route,chance,roll,outcome);
        return outcome;
    }
    public static Result dose(LivingEntity target,CbcGcBioTrace trace,Route route,double concentration,boolean canRoll,long tick,long now,double roll) {
        if(!(target.level() instanceof ServerLevel l) || !l.getServer().isSameThread() || !recipient(target)
                || !trace.alive(now) || !Double.isFinite(concentration) || concentration<=0 || !Double.isFinite(roll) || roll<0 || roll>=1) return Result.INELIGIBLE;
        int level=trace.blueprint().level(route.module); if(level<1) return Result.INELIGIBLE;
        if(has(target,trace.strain(),now)) return Result.ALREADY_PRESENT;
        double protection=CbcGcBioProtection.multiplier(target,route);
        if(protection==0) return Result.PROTECTED; // no exposure accrues behind sealed protection
        if(route==Route.AIR)concentration*=CbcGcUvLight.airMultiplier(target,tick,now);
        var all=target.getPersistentData().getCompound(KEY);
        for(String key:all.getAllKeys().toArray(String[]::new)) {
            var old=all.getCompound(key);
            if(tick-old.getLong("time")>7200 || !Double.isFinite(old.getDouble("dose"))) all.remove(key);
        }
        String key=trace.strain().toString();
        if(!all.contains(key) && all.size()>=8) return Result.FULL;
        var state=all.getCompound(key);
        double dose=Math.max(0,Math.min(100,state.getDouble("dose"))-Math.max(0,tick-state.getLong("time"))/20.0);
        long second=tick/20;
        if(!state.contains("dose_second") || state.getLong("dose_second")!=second) {
            dose=Math.min(100,dose+Math.min(1,concentration)*10); state.putLong("dose_second",second);
        }
        state.putDouble("dose",dose);state.putLong("time",tick);
        String last="route_"+route.name();
        Result result=Result.LOW_DOSE;
        if(canRoll && dose>=100) {
            long interval=cooldownTicks(route);
            if(state.contains(last) && tick-state.getLong(last)<interval || state.contains("any") && tick-state.getLong("any")<300) result=Result.COOLDOWN;
            else {
                state.putLong(last,tick);state.putLong("any",tick);
                result=immediate(target,trace,chance(route,level)*protection,now,roll,route.module);
                if(result==Result.ADDED) state.putDouble("dose",0);
            }
        }
        all.put(key,state);target.getPersistentData().put(KEY,all);return result;
    }
    @SubscribeEvent public static void clone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone e) {
        if(e.getOriginal().getPersistentData().contains(KEY)) e.getEntity().getPersistentData().put(KEY,e.getOriginal().getPersistentData().getCompound(KEY).copy());
        if(e.getOriginal().getPersistentData().contains("cbc_gc_bio_armor_attempts"))e.getEntity().getPersistentData().put("cbc_gc_bio_armor_attempts",e.getOriginal().getPersistentData().getCompound("cbc_gc_bio_armor_attempts").copy());
    }
    private CbcGcTransmission() { }
}
