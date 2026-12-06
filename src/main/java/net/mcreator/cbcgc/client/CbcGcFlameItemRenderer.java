package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.mcreator.cbcgc.create.CbcGcPartialModels;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Живой прибор на оружии: бумажные шкалы, подвижные стрелки и реальные показания. */
public final class CbcGcFlameItemRenderer extends BlockEntityWithoutLevelRenderer {
    public CbcGcFlameItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,
                             MultiBufferSource buffers,int light,int overlay) {
        part(CbcGcPartialModels.FLAMETHROWER_BODY,pose,buffers,light,0xFFFFFF);
        pose.pushPose();
        // Совпадает с origin/rotation панели в generate_flamethrower_assets.py.
        pose.translate(8/16F,11.8/16,9.5/16);
        pose.mulPose(Axis.XP.rotationDegrees(-45));
        needle(pose,buffers,15.1F,CbcGcFlamethrowerItem.fuelNeedleAngle(stack),0x26312B);
        needle(pose,buffers,12.9F,CbcGcFlamethrowerItem.heatNeedleAngle(stack),0x9E3023);
        text(pose,buffers,CbcGcFlamethrowerItem.fuel(stack)+" mB",14.75F,0xFF243229);
        int percent=Math.round(CbcGcFlamethrowerItem.heat(stack)*100F/CbcGcFlamethrowerItem.MAX_HEAT);
        text(pose,buffers,percent+"%",12.55F,percent>=75 ? 0xFFAC3025 : 0xFF243229);
        pose.popPose();
    }

    private static void needle(PoseStack pose,MultiBufferSource buffers,float y,float angle,int color) {
        pose.pushPose();
        pose.translate(0,(y-11.8F)/16,.28/16);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        part(CbcGcPartialModels.FLAMETHROWER_NEEDLE,pose,buffers,0xF000F0,color);
        pose.popPose();
    }

    private static void text(PoseStack pose,MultiBufferSource buffers,String text,float y,int color) {
        pose.pushPose();
        pose.translate(0,(y-11.8F)/16,.32/16);
        pose.scale(.002F,-.002F,.002F);
        Font font=Minecraft.getInstance().font;
        font.drawInBatch(text,-font.width(text)/2F,0,color,false,pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0,0xF000F0);
        pose.popPose();
    }

    private static void part(PartialModel model,PoseStack pose,MultiBufferSource buffers,int light,int color) {
        // Получаем consumer после CachedBuffers: переключение слоёв не оставляет
        // старый VertexConsumer между текстом и моделью.
        var buffer=CachedBuffers.partial(model,Blocks.AIR.defaultBlockState()).light(light).color(color);
        buffer.renderInto(pose,buffers.getBuffer(RenderType.solid()));
    }
}
