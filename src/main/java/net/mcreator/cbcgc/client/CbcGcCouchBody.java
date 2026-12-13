package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.*;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.*;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

/** Render the camera player's body in world space, without changing the shared player renderer. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcCouchBody implements RenderLayerParent<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
    private static final EnumMap<PlayerSkin.Model,CbcGcCouchBody> BODIES=new EnumMap<>(PlayerSkin.Model.class);
    private static int lastSeat=-1;
    private final PlayerModel<AbstractClientPlayer> model;
    private final HumanoidArmorLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>,HumanoidArmorModel<AbstractClientPlayer>> armor;
    private final ItemInHandLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> items;

    public static void layers(EntityRenderersEvent.AddLayers event) {
        for(var type:PlayerSkin.Model.values())
            BODIES.put(type,new CbcGcCouchBody(event.getContext(),type==PlayerSkin.Model.SLIM));
    }
    private CbcGcCouchBody(EntityRendererProvider.Context context,boolean slim) {
        model=new PlayerModel<>(context.bakeLayer(slim?ModelLayers.PLAYER_SLIM:ModelLayers.PLAYER),slim);
        model.head.visible=model.hat.visible=false;
        armor=new HumanoidArmorLayer<>(this,
                new HumanoidArmorModel<>(context.bakeLayer(slim?ModelLayers.PLAYER_SLIM_INNER_ARMOR:ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(slim?ModelLayers.PLAYER_SLIM_OUTER_ARMOR:ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()) {
            @Override protected void setPartVisibility(HumanoidArmorModel<AbstractClientPlayer> part,EquipmentSlot slot) {
                if(slot==EquipmentSlot.HEAD)part.setAllVisible(false);
                else super.setPartVisibility(part,slot);
            }
        };
        items=new ItemInHandLayer<>(this,context.getItemInHandRenderer());
    }
    @Override public PlayerModel<AbstractClientPlayer> getModel() { return model; }
    @Override public ResourceLocation getTextureLocation(AbstractClientPlayer player) { return player.getSkin().texture(); }

    public static void align(PoseStack pose,Direction facing) {
        // Local +Z points toward the pillow. Keep the heels just inside the foot end.
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0,.13,-.96-CbcGcCouchBlock.EYE_OFFSET);
        pose.mulPose(Axis.XP.rotationDegrees(87));
    }
    @SubscribeEvent public static void entered(ClientTickEvent.Post event) {
        var player=Minecraft.getInstance().player;
        var facing=player==null?null:CbcGcCouchBlock.facing(player);
        if(facing==null) { lastSeat=-1;return; }
        int seat=player.getVehicle().getId();
        if(lastSeat==seat)return;
        lastSeat=seat;
        // Start looking down the couch. The player remains free to look around afterwards.
        player.yRotO=facing.getOpposite().toYRot();
        player.setYRot(player.yRotO);
        player.xRotO=18;
        player.setXRot(player.xRotO);
    }
    private static Direction view(Minecraft mc) {
        var player=mc.player;
        if(player==null || mc.getCameraEntity()!=player || !mc.options.getCameraType().isFirstPerson()
                || !player.isAlive() || player.isSpectator() || player.isInvisible() || BODIES.isEmpty())return null;
        return CbcGcCouchBlock.facing(player);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void hand(RenderHandEvent event) {
        if(view(Minecraft.getInstance())!=null)event.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || event.getCamera().isDetached())return;
        var mc=Minecraft.getInstance();
        var facing=view(mc);
        if(facing==null || event.getCamera().getEntity()!=mc.player || CbcGcShaderCompat.shadowPass())return;
        var player=mc.player;
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var offset=player.getPosition(partial).subtract(event.getCamera().getPosition());
        var pose=event.getPoseStack();
        pose.pushPose();
        try {
            pose.translate(offset.x,offset.y,offset.z);
            float scale=player.getScale();
            pose.scale(scale,scale,scale);
            align(pose,facing);
            pose.scale(-.9375F,-.9375F,.9375F);
            pose.translate(0,-1.501,0);
            BODIES.get(player.getSkin().model()).draw(player,pose,mc.renderBuffers().bufferSource(),
                    mc.getEntityRenderDispatcher().getPackedLightCoords(player,partial),partial);
        } finally { pose.popPose(); }
    }
    private void draw(AbstractClientPlayer player,PoseStack pose,MultiBufferSource.BufferSource buffers,int light,float partial) {
        // EntityModel defaults to baby proportions until a LivingEntityRenderer initializes it.
        model.young=player.isBaby();
        model.jacket.visible=player.isModelPartShown(PlayerModelPart.JACKET);
        model.leftSleeve.visible=player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE);
        model.rightSleeve.visible=player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE);
        model.leftPants.visible=player.isModelPartShown(PlayerModelPart.LEFT_PANTS_LEG);
        model.rightPants.visible=player.isModelPartShown(PlayerModelPart.RIGHT_PANTS_LEG);
        float age=player.tickCount+partial;
        model.prepareMobModel(player,0,0,partial);
        model.setupAnim(player,0,0,age,0,0);
        var type=model.renderType(getTextureLocation(player));
        model.renderToBuffer(pose,buffers.getBuffer(type),light,LivingEntityRenderer.getOverlayCoords(player,0));
        buffers.endBatch(type);
        armor.render(pose,buffers,light,player,0,0,partial,age,0,0);
        CbcGcThermometerClient.underarm(model,player,pose,buffers,light);
        items.render(pose,buffers,light,player,0,0,partial,age,0,0);
    }
}
