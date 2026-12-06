package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Only the tube is dynamic. Local surface lighting is rendered separately, never as halo planes. */
public final class CbcGcUvLampRenderer implements BlockEntityRenderer<CbcGcUvLampBlockEntity> {
    private static final ModelResourceLocation TUBE=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("cbc_gc","block/uv_lamp_tube_on"));
    public CbcGcUvLampRenderer(BlockEntityRendererProvider.Context context) { }
    public static void register(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(CbcGcBlockEntities.UV_LAMP.get(),CbcGcUvLampRenderer::new); }
    public static void models(ModelEvent.RegisterAdditional event) { event.register(TUBE); }
    @Override public void render(CbcGcUvLampBlockEntity lamp,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        long now=System.currentTimeMillis();if(!CbcGcUvLampClient.running(lamp,now))return;
        float brightness=CbcGcUvLampVisuals.brightness(lamp.remainingMillis(now),now,lamp.getBlockPos().asLong());
        var state=lamp.getBlockState();pose.pushPose();pose.translate(.5,.5,.5);
        pose.mulPose(Axis.YP.rotationDegrees(-CbcGcUvLampBlock.yaw(state)));
        // Match BlockModelRotation: blockstate x/y rotations both use negative angles.
        pose.mulPose(Axis.XP.rotationDegrees(-CbcGcUvLampBlock.pitch(state)));pose.translate(-.5,-.5,-.5);
        var mc=Minecraft.getInstance();var renderer=mc.getBlockRenderer().getModelRenderer();
        renderer.renderModel(pose.last(),buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)),state,
                mc.getModelManager().getModel(TUBE),brightness,brightness,brightness,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,ModelData.EMPTY,null);
        pose.popPose();
    }
}
