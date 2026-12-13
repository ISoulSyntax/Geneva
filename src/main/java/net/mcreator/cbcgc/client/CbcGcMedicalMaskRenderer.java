package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/** Match vanilla's head slot exactly, including head turns and the outer skin layer. */
final class CbcGcMedicalMaskRenderer implements ICurioRenderer {
    static void register() {
        CuriosRendererRegistry.register(CbcGcModItems.MEDICAL_MASK.get(),CbcGcMedicalMaskRenderer::new);
    }

    @Override public <T extends LivingEntity,M extends EntityModel<T>> void render(
            ItemStack stack,SlotContext slot,PoseStack pose,RenderLayerParent<T,M> parent,MultiBufferSource buffers,
            int light,float swing,float amount,float partial,float age,float yaw,float pitch) {
        if(!(parent.getModel() instanceof HeadedModel model)
                || slot.entity().getItemBySlot(EquipmentSlot.HEAD).is(CbcGcModItems.MEDICAL_MASK))return;
        pose.pushPose();
        model.getHead().translateAndRotate(pose);
        CustomHeadLayer.translateToHead(pose,false);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                slot.entity(),stack,ItemDisplayContext.HEAD,false,pose,buffers,light);
        pose.popPose();
    }
}
