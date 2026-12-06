package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.cbcgc.block.CbcGcFlameStandBlock;
import net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

public final class CbcGcFlameStandRenderer implements BlockEntityRenderer<CbcGcFlameStandBlockEntity> {
    public CbcGcFlameStandRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public void render(CbcGcFlameStandBlockEntity stand,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(stand.weapon().isEmpty()) return;
        pose.pushPose();
        pose.translate(.5,1.05,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-stand.getBlockState().getValue(CbcGcFlameStandBlock.FACING).toYRot()));
        pose.scale(.65F,.65F,.65F);
        Minecraft.getInstance().getItemRenderer().renderStatic(stand.weapon(),ItemDisplayContext.NONE,light,overlay,pose,buffers,stand.getLevel(),0);
        pose.popPose();
    }
    @Override public AABB getRenderBoundingBox(CbcGcFlameStandBlockEntity stand) { return new AABB(stand.getBlockPos()).inflate(1); }
}
