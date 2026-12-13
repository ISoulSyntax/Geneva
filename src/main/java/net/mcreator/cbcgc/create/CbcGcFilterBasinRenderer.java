package net.mcreator.cbcgc.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.core.Direction;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.fluids.FluidStack;

/** Native Create model buffers and fluid rendering, with a bottom-mounted horizontal impeller. */
public final class CbcGcFilterBasinRenderer implements BlockEntityRenderer<CbcGcFilterBasinBlockEntity> {
    public CbcGcFilterBasinRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public void render(CbcGcFilterBasinBlockEntity basin,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light,int overlay) {
        float angle=basin.rotorAngle(partial)*(float)Math.PI/180F;
        CachedBuffers.partial(CbcGcPartialModels.FILTER_BASIN_ROTOR,basin.getBlockState())
                .rotateCentered(angle,Direction.UP).light(light).renderInto(pose,buffers.getBuffer(RenderType.solid()));
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(CbcGcRearDrive.degrees(basin.getBlockState())));
        pose.translate(-.5,-.5,-.5);
        CachedBuffers.partial(CbcGcPartialModels.FILTER_BASIN_SHAFT,basin.getBlockState())
                .rotateCentered(angle,Direction.SOUTH).light(light).renderInto(pose,buffers.getBuffer(RenderType.solid()));
        pose.popPose();
        var filter=basin.installedFilter();
        if(!filter.isEmpty()) {
            pose.pushPose();
            // Both tanks meet at x=.5: the cartridge stands in the YZ plane.
            pose.translate(.5,7/16D,.5);
            pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.scale(.75F,.5F,.75F);
            Minecraft.getInstance().getItemRenderer().renderStatic(filter,ItemDisplayContext.NONE,
                    light,overlay,pose,buffers,basin.getLevel(),0);
            pose.popPose();
        }
        fluid(basin.input.getFluid(),2/16F,8/16F,pose,buffers,light);
        fluid(basin.output.getFluid(),8/16F,14/16F,pose,buffers,light);
    }
    private static void fluid(FluidStack fluid,float x0,float x1,PoseStack pose,MultiBufferSource buffers,int light) {
        if(fluid.isEmpty())return;
        float top=3.5F/16+6.5F/16*Math.min(1,fluid.getAmount()/(float)CbcGcFilterBasinBlockEntity.CAPACITY);
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(fluid,x0,3.5F/16,2/16F,x1,top,14/16F,
                buffers,pose,light,false,true);
    }
}
