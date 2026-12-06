package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.gasmask.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.ModList;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcBioProtection {
    public static ItemStack medicalMask(LivingEntity entity) {
        var head=entity.getItemBySlot(EquipmentSlot.HEAD);
        if(head.is(CbcGcModItems.MEDICAL_MASK)) return head;
        if(ModList.get().isLoaded("curios")) return net.mcreator.cbcgc.compat.CbcGcCuriosCompat.findInHead(entity,s->s.is(CbcGcModItems.MEDICAL_MASK));
        return ItemStack.EMPTY;
    }
    public static double multiplier(LivingEntity entity,CbcGcTransmission.Route route) {
        if(route==CbcGcTransmission.Route.OBJECT)
            return CbcGcSevaSuit.isWearingFullSet(entity) || CbcGcHazmatSuit.isWearingFullSet(entity)?0:1;
        if((route==CbcGcTransmission.Route.AIR || route==CbcGcTransmission.Route.CONTACT) && CbcGcSevaSuit.protectsVapor(entity)) return 0;
        if(route!=CbcGcTransmission.Route.AIR) return 1;
        var worn=CbcGcGasMaskFilters.findWornMask(entity);
        var installed=worn.get(CbcGcModDataComponents.INSTALLED_FILTER);
        if(installed!=null && installed.filter().is(CbcGcModItems.FILTER_BIOLOGICAL)
                && installed.filter().getDamageValue()<installed.filter().getMaxDamage()) return 0;
        var mask=medicalMask(entity);
        return !mask.isEmpty() && mask.getDamageValue()<mask.getMaxDamage()?.5:1;
    }
    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post e) {
        if(!(e.getEntity() instanceof LivingEntity living) || living.level().isClientSide) return;
        var mask=medicalMask(living);
        if(!mask.isEmpty()) {
            mask.setDamageValue(mask.getDamageValue()+1);
            if(mask.getDamageValue()>=mask.getMaxDamage()) mask.shrink(1);
            if(ModList.get().isLoaded("curios")) net.mcreator.cbcgc.compat.CbcGcCuriosCompat.storeHead(living,mask);
        }
        // Existing player filter events use the same clock and cannot double-charge the cartridge.
        var worn=CbcGcGasMaskFilters.findWornMask(living);
        var filter=worn.get(CbcGcModDataComponents.INSTALLED_FILTER);
        if(filter!=null && filter.filter().is(CbcGcModItems.FILTER_BIOLOGICAL)) CbcGcGasMaskFilters.passiveTick(living);
    }
    private CbcGcBioProtection() { }
}
