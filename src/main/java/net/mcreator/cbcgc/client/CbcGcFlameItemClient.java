package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Двуручная поза собственного оружия, без изменений чужих моделей игрока. */
public final class CbcGcFlameItemClient {
    private static final HumanoidModel.ArmPose POSE=HumanoidModel.ArmPose.CROSSBOW_HOLD;
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private CbcGcFlameItemRenderer renderer;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if(renderer==null) renderer=new CbcGcFlameItemRenderer();
                return renderer;
            }
            @Override public HumanoidModel.ArmPose getArmPose(LivingEntity entity,InteractionHand hand,ItemStack stack) {
                return hand==InteractionHand.MAIN_HAND && entity.getOffhandItem().isEmpty() ? POSE : HumanoidModel.ArmPose.ITEM;
            }
        },CbcGcModItems.FLAMETHROWER.get());
    }
    private CbcGcFlameItemClient() { }
}
