package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.damage.CbcGcDamageTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.common.damagesource.DamageContainer;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBloodTransmission {
    public static boolean pvpAllowed(LivingEntity source,LivingEntity target) {
        return !(source instanceof ServerPlayer a && target instanceof ServerPlayer b && a!=b)
                || a.server.isPvpAllowed() && a.canHarmPlayer(b);
    }
    public static void splash(LivingEntity source,LivingEntity target,boolean bleeding,long now,double roll) {
        if(source==target || source.level()!=target.level() || !pvpAllowed(source,target))return;
        for(var infection:CbcGcInfections.list(source,now)) {
            int rank=infection.blueprint().level("blood_transmission");
            if(rank<1 || !CbcGcTransmission.contagious(infection,now) || bleeding && infection.blueprint().level("bleeding")==0)continue;
            CbcGcTransmission.immediate(target,CbcGcBioTrace.from(infection,Long.MAX_VALUE),.08*rank,now,roll);
        }
    }
    @SubscribeEvent public static void damage(LivingDamageEvent.Post e) {
        var source=e.getEntity();if(!(source.level() instanceof ServerLevel world) || e.getBlockedDamage()>0
                || e.getNewDamage()<=0 && e.getReduction(DamageContainer.Reduction.ABSORPTION)<=0)return;
        long now=System.currentTimeMillis();
        if(e.getSource().is(CbcGcDamageTypes.BLEEDING)) {
            for(var player:world.getEntitiesOfClass(ServerPlayer.class,CbcGcBioSpace.bounds(source).inflate(3),p->p!=source && CbcGcBioSpace.distanceSquared(p,source)<9))
                if(CbcGcBioEnvironment.visible(world,source.getEyePosition(),player.getEyePosition(),player))splash(source,player,true,now,player.getRandom().nextDouble());
        } else if((e.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || e.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || e.getSource().is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO)) && e.getSource().getEntity() instanceof LivingEntity attacker
                && e.getSource().getDirectEntity()==attacker && CbcGcBioSpace.distanceSquared(attacker,source)<36) {
            // Blood splashes FROM the infected wounded target TO the melee attacker (players or mobs).
            splash(source,attacker,false,now,attacker.getRandom().nextDouble());
        }
    }
    private CbcGcBloodTransmission() { }
}
