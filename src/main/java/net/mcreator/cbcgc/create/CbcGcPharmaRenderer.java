package net.mcreator.cbcgc.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.Direction;

public final class CbcGcPharmaRenderer implements BlockEntityRenderer<CbcGcPharmaBlockEntity> {
    public CbcGcPharmaRenderer(BlockEntityRendererProvider.Context context) {}

    static void animate(PoseStack pose,CbcGcPharmaStation station,float angle) {
        double stroke=(1-Math.cos(Math.toRadians(angle)))/2;
        switch(station) {
            case PRESS -> pose.translate(0,-3*stroke/16,0);
            case PACKER -> pose.translate(5*stroke/16,0,0);
            case AUTOCLAVE, REACTOR -> {
                pose.translate(.5,.5,0);
                pose.mulPose(Axis.ZP.rotationDegrees(angle));
                pose.translate(-.5,-.5,0);
            }
        }
    }
    @Override public void render(CbcGcPharmaBlockEntity be,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light,int overlay) {
        var state=be.getBlockState();
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(CbcGcRearDrive.degrees(state)));
        pose.translate(-.5,-.5,-.5);
        CachedBuffers.partial(CbcGcPartialModels.FILTER_BASIN_SHAFT,state)
                .rotateCentered((float)Math.toRadians(be.angle(partial)),Direction.SOUTH)
                .light(light).renderInto(pose,buffers.getBuffer(RenderType.solid()));
        animate(pose,be.station,be.working()?be.angle(partial):0);
        CachedBuffers.partial(CbcGcPartialModels.movingPart(be.station),state)
                .light(light).renderInto(pose,buffers.getBuffer(RenderType.solid()));
        pose.popPose();
    }
}
