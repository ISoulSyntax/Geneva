package net.mcreator.cbcgc.diagnostic;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Same landing trigger as tubes: normal ItemEntity physics, then one server-owned impact. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcThermometerImpact {
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(event.getEntity() instanceof ItemEntity item && item.level() instanceof ServerLevel level)
            shatterOnLanding(level,item);
    }
    public static boolean shatterOnLanding(ServerLevel level,ItemEntity item) {
        if(!item.isAlive() || !item.onGround() || !item.getItem().is(CbcGcModItems.THERMOMETER))return false;
        int count=item.getItem().getCount();
        item.discard(); // Retire first, so repeated callbacks cannot produce additional shards.
        level.playSound(null,item.getX(),item.getY(),item.getZ(),SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.7f,1.3f);
        level.sendParticles(ParticleTypes.CRIT,item.getX(),item.getY()+.08,item.getZ(),6,.12,.06,.12,.04);
        level.addFreshEntity(new ItemEntity(level,item.getX(),item.getY()+.05,item.getZ(),
                new ItemStack(CbcGcModItems.THERMOMETER_SHARDS.get(),count)));
        return true;
    }
    private CbcGcThermometerImpact(){}
}
