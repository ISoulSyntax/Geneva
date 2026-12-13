package net.mcreator.cbcgc.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.mcreator.cbcgc.block.entity.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;

/** Machine coordinates in model pixels, viewed from the north, like generate_diagnostic_assets.py. */
public final class CbcGcLabRenderer implements BlockEntityRenderer<CbcGcLabBlockEntity> {
    private final ItemRenderer items;
    public CbcGcLabRenderer(BlockEntityRendererProvider.Context context) { items=context.getItemRenderer(); }

    @Override public void render(CbcGcLabBlockEntity be,float partial,PoseStack pose,
                                 MultiBufferSource buffers,int light,int overlay) {
        var state=be.getBlockState();
        pose.pushPose();
        pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(CbcGcRearDrive.degrees(state)));
        pose.translate(-.5,-.5,-.5);
        var solid=buffers.getBuffer(RenderType.solid());
        CachedBuffers.partial(CbcGcPartialModels.REFERENCE_SHAFT,state)
                .rotateCentered((float)Math.toRadians(be.shaft(partial)),Direction.SOUTH).light(light).renderInto(pose,solid);
        float angle=be.tool(partial);
        double stroke=.5-.5*Math.cos(Math.toRadians(angle));
        pose.pushPose();
        PartialModel part;
        if(be instanceof CbcGcBloodAnalyzerBlockEntity) {
            part=CbcGcPartialModels.CENTRIFUGE;
            pose.translate(.5,0,9/16d);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(-.5,0,-9/16d);
        } else if(be instanceof CbcGcMedicalAnalyzerBlockEntity) {
            part=CbcGcPartialModels.MICROSCOPE;
            pose.translate(0,-stroke/16,0);
        } else if(be instanceof CbcGcMolecularAnalyzerBlockEntity) {
            part=CbcGcPartialModels.OPTICAL_HEAD;
            pose.translate(7*stroke/16,0,0);
        } else if(be instanceof CbcGcImmuneStationBlockEntity) {
            part=CbcGcPartialModels.AMPOULE_PRESS;
            pose.translate(0,-2*stroke/16,0);
        } else {
            part=CbcGcPartialModels.FLASK;
            pose.translate(.68*Math.sin(Math.toRadians(angle))/16,0,0);
        }
        CachedBuffers.partial(part,state).light(light).renderInto(pose,solid);
        pose.popPose();
        int slots=be.getContainerSize();
        for(int i=0;i<slots;i++) {
            var stack=be.display(i);
            if(stack.isEmpty())continue;
            boolean tube=stack.is(CbcGcModItems.TEST_TUBE);
            boolean vial=stack.is(CbcGcModItems.SAFE_REFERENCE);
            boolean page=stack.is(Items.PAPER);
            float size=tube?5.4f:vial?4.7f:slots==5?3.15f:3.85f;
            pose.pushPose();
            pose.translate((slots==5?14.2-3.1*i:14-4*i)/16,(tube?6.95:vial?6.45:page?4.96:5.72)/16,2.12/16);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            if(tube)pose.mulPose(Axis.ZP.rotationDegrees(45));
            if(page)pose.mulPose(Axis.XP.rotationDegrees(-65));
            pose.scale(size/16,size/16,size/16);
            items.renderStatic(stack,ItemDisplayContext.NONE,light,overlay,pose,buffers,be.getLevel(),0);
            pose.popPose();
        }
        pose.popPose();
    }
}
