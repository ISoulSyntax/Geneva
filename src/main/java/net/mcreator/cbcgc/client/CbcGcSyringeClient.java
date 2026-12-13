package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.mcreator.cbcgc.bio.CbcGcInjection;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@net.neoforged.fml.common.EventBusSubscriber(modid="cbc_gc",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class CbcGcSyringeClient {
    public static void skill(net.mcreator.cbcgc.network.CbcGcSyringeSkillPayload payload) {
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player!=null) player.getPersistentData().putInt(net.mcreator.cbcgc.bio.CbcGcSyringeSkill.COUNT,Math.max(0,payload.count()));
    }
    @net.neoforged.bus.api.SubscribeEvent
    public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        var player=event.getEntity();
        if(player==null || !player.level().isClientSide || !event.getItemStack().is(CbcGcModItems.SYRINGE.get())) return;
        if(CbcGcInjection.loaded(event.getItemStack()))return;
        int count=net.mcreator.cbcgc.bio.CbcGcSyringeSkill.count(player);
        event.getToolTip().add(net.minecraft.network.chat.Component.translatable("tooltip.cbc_gc.syringe.skill",
                net.mcreator.cbcgc.bio.CbcGcSyringeSkill.level(count),count,
                net.mcreator.cbcgc.bio.CbcGcSyringeSkill.nextThreshold(count),
                net.mcreator.cbcgc.bio.CbcGcSyringeSkill.damageChance(count)).withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(()->ItemProperties.register(CbcGcModItems.SYRINGE.get(),ResourceLocation.fromNamespaceAndPath("cbc_gc","blood"),
                (stack,level,entity,seed)->net.mcreator.cbcgc.bio.CbcGcSyringePathogens.filled(stack)?1:0));
    }
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register((stack,layer)-> {
            var medicine=CbcGcInjection.get(stack);
            if(medicine!=null)return layer==1 ? 0xFF000000 | medicine.color : -1;
            var dose=net.mcreator.cbcgc.bio.CbcGcImmuneDose.get(stack);
            if(dose!=null)return layer==1?(dose.vaccine()?0xff37d6b3:0xffeba441):-1;
            var blood=CbcGcSyringeItem.sample(stack);
            return layer==1 && net.mcreator.cbcgc.bio.CbcGcSyringePathogens.filled(stack) ? 0xFF000000 | (blood==null?0xA5BA39:blood.rgb()) : -1;
        },CbcGcModItems.SYRINGE.get());
    }
    private CbcGcSyringeClient() { }
}
