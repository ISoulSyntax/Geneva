package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Chicken;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Server-only livestock module: three-block aerosol plus actual animal collision contact. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcLivestockTransmission {
    public static final String COOLDOWNS="cbc_gc_livestock_route_cooldowns";
    public static final double AIR_RADIUS=3.0;
    public static final long ROUTE_COOLDOWN=30*20L;
    public static final long STRAIN_COOLDOWN=15*20L;
    public enum Route { AIR, CONTACT }
    public enum Result { ADDED, ALREADY_PRESENT, FAILED_CHANCE, COOLDOWN, INELIGIBLE }

    private static boolean livestock(LivingEntity entity) {
        return entity instanceof Chicken || entity instanceof Sheep || entity instanceof Cow;
    }
    private static boolean sourceAllowed(LivingEntity entity) { return livestock(entity); }
    private static boolean recipientAllowed(LivingEntity entity) {
        return CbcGcTransmission.recipient(entity) && (entity instanceof ServerPlayer || livestock(entity));
    }

    @SubscribeEvent public static void entityTick(EntityTickEvent.Post event) {
        if(!(event.getEntity() instanceof LivingEntity source) || source.level().isClientSide
                || !(source.level() instanceof ServerLevel level) || !sourceAllowed(source)
                || source.tickCount%20!=0) return;
        process(source,level.getGameTime(),System.currentTimeMillis());
    }

    public static void process(LivingEntity source,long gameTime,long nowMillis) {
        if(!(source.level() instanceof ServerLevel) || !sourceAllowed(source) || !source.isAlive()) return;
        var candidates=source.level().getEntitiesOfClass(LivingEntity.class,
                CbcGcBioSpace.bounds(source).inflate(AIR_RADIUS),CbcGcLivestockTransmission::recipientAllowed);
        for(var infection:CbcGcInfections.list(source,nowMillis)) {
            int level=infection.blueprint().level("livestock_transmission");
            if(level==0 || infection.cleared()) continue;
            if(!CbcGcTransmission.contagious(infection,nowMillis)) continue;
            for(var target:candidates) {
                if(target==source || CbcGcBioSpace.distanceSquared(target,source)>AIR_RADIUS*AIR_RADIUS
                        || hasStrain(target,infection.strainId(),nowMillis)) continue;
                attempt(source,target,infection,Route.AIR,gameTime,nowMillis,target.getRandom().nextDouble());
                if(CbcGcBioSpace.contact(source,target))
                    attempt(source,target,infection,Route.CONTACT,gameTime,nowMillis,target.getRandom().nextDouble());
            }
        }
    }

    private static boolean hasStrain(LivingEntity entity,java.util.UUID strain,long now) {
        return CbcGcInfections.list(entity,now).stream().anyMatch(infection->infection.strainId().equals(strain));
    }

    /** Deterministic roll seam shared by live route checks and GameTests. */
    public static Result attempt(LivingEntity source,LivingEntity target,CbcGcInfection infection,
                                 Route route,long gameTime,long nowMillis,double roll) {
        if(source==target || !sourceAllowed(source) || !recipientAllowed(target)
                || source.level()!=target.level() || !source.isAlive() || !target.isAlive()
                || CbcGcBioSpace.distanceSquared(target,source)>AIR_RADIUS*AIR_RADIUS
                || route==Route.CONTACT && !CbcGcBioSpace.contact(source,target))
            return Result.INELIGIBLE;
        int level=infection.blueprint().level("livestock_transmission");
        if(level<1 || !CbcGcTransmission.contagious(infection,nowMillis))
            return Result.INELIGIBLE;
        if(hasStrain(target,infection.strainId(),nowMillis)) return Result.ALREADY_PRESENT;
        double protection=CbcGcBioProtection.multiplier(target,route==Route.AIR?CbcGcTransmission.Route.AIR:CbcGcTransmission.Route.CONTACT);
        if(protection==0)return Result.INELIGIBLE;

        var entityData=target.getPersistentData();
        var cooldowns=entityData.getCompound(COOLDOWNS);
        String suffix=infection.strainId().toString().replace("-","");
        String routeKey=suffix+"_"+route.name().toLowerCase(java.util.Locale.ROOT);
        String strainKey=suffix+"_any";
        long routeLast=cooldowns.getLong(routeKey),strainLast=cooldowns.getLong(strainKey);
        if(routeLast>0 && gameTime-routeLast<ROUTE_COOLDOWN
                || strainLast>0 && gameTime-strainLast<STRAIN_COOLDOWN) return Result.COOLDOWN;
        prune(cooldowns,gameTime);
        cooldowns.putLong(routeKey,gameTime);
        cooldowns.putLong(strainKey,gameTime);
        entityData.put(COOLDOWNS,cooldowns);

        // Standard AIR_TRANSMISSION/CONTACT_TRANSMISSION chance table, reused by level.
        if(roll>=level*.05*protection*CbcGcImmuneData.infectionMultiplier(target,infection.strainId())) return Result.FAILED_CHANCE;
        return CbcGcInfections.transmit(target,infection,nowMillis)==CbcGcInfections.Assignment.ADDED
                ? Result.ADDED : Result.ALREADY_PRESENT;
    }

    private static void prune(CompoundTag cooldowns,long now) {
        if(cooldowns.size()<64) return;
        for(String key:cooldowns.getAllKeys().toArray(String[]::new))
            if(now-cooldowns.getLong(key)>=ROUTE_COOLDOWN) cooldowns.remove(key);
    }

    private CbcGcLivestockTransmission() { }
}
