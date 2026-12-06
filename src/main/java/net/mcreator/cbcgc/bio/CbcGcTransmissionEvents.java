package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcTransmissionEvents {
    @SubscribeEvent public static void entity(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if(!(e.getEntity() instanceof LivingEntity target) || !(target.level() instanceof ServerLevel level) || target.tickCount%20!=0 || !target.isAlive())return;
        process(target,CbcGcTransmission.clock(target),System.currentTimeMillis());
    }
    public static void process(LivingEntity target,long tick,long now) {
        if(!(target.level() instanceof ServerLevel level) || !target.isAlive())return;
        var environment=CbcGcBioEnvironment.get(level);
        var waters=CbcGcBioSpace.waterPositions(level,target.position());
        for(var water:waters)if(CbcGcBioEnvironment.isWater(level,water)) for(var infection:CbcGcInfections.list(target,now))
            if(CbcGcTransmission.contagious(infection,now) && infection.blueprint().level("water_transmission")>0)
                environment.seedWater(level,water,CbcGcBioTrace.from(infection,now+CbcGcBioConfig.waterMillis(infection.blueprint().level("water_transmission"))),now);
        for(var hand:net.minecraft.world.InteractionHand.values())CbcGcItemContamination.contaminate(target,target.getItemInHand(hand),now);
        for(var armor:target.getArmorSlots())CbcGcItemContamination.contaminate(target,armor,now);
        if(!CbcGcTransmission.recipient(target))return;
        environment.exposeAir(level,target,tick,now);
        for(var water:waters)for(var trace:environment.waterAt(level,water,now))CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.WATER,1,true,tick,now,target.getRandom().nextDouble());
        for(var hand:net.minecraft.world.InteractionHand.values())CbcGcItemContamination.expose(target,target.getItemInHand(hand),true,tick,now);
        for(var armor:target.getArmorSlots())CbcGcItemContamination.exposeArmor(target,armor,tick,now);
        double radius=CbcGcTransmission.airRadius(5);
        for(var source:CbcGcBioSpace.nearby(target,radius)) {
            boolean air=CbcGcBioSpace.distanceSquared(source,target)<=radius*radius && CbcGcBioEnvironment.visible(level,source.getEyePosition(),target.getEyePosition(),target);
            boolean contact=CbcGcBioSpace.contact(source,target);
            if(!air && !contact)continue;
            for(var infection:CbcGcInfections.list(source,now)) if(CbcGcTransmission.contagious(infection,now)) {
                var trace=CbcGcBioTrace.from(infection,now+2000);
                if(contact)CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.CONTACT,1,true,tick,now,target.getRandom().nextDouble());
                int strainRadius=CbcGcTransmission.airRadius(infection.blueprint().level("air_transmission"));
                if(air && CbcGcBioSpace.distanceSquared(source,target)<=strainRadius*strainRadius)
                    CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,true,tick,now,target.getRandom().nextDouble());
            }
        }
    }
    private CbcGcTransmissionEvents() { }
}
