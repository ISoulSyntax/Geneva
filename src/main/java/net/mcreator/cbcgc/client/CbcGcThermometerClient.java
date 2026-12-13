package net.mcreator.cbcgc.client;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** An attached item, not a held item or HUD. No measurement timer or completion cue is rendered. */
@EventBusSubscriber(modid=CbcGcMod.MODID,value=Dist.CLIENT)
public final class CbcGcThermometerClient {
    private static final Map<Integer,UUID> WORN=new HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static boolean useLatched;
    private static void world() {
        var level=Minecraft.getInstance().level;
        if(world!=level){WORN.clear();world=level;useLatched=false;}
    }
    public static void accept(CbcGcThermometerWearPayload p) {
        world();
        if(p.wearing())WORN.put(p.entity(),p.player());
        else WORN.remove(p.entity(),p.player());
    }
    public static boolean wearing(Player p){return p!=null && p.getUUID().equals(WORN.get(p.getId()));}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        world();if(!Minecraft.getInstance().options.keyUse.isDown())useLatched=false;
    }
    @SubscribeEvent public static void interaction(InputEvent.InteractionKeyMappingTriggered event) {
        var mc=Minecraft.getInstance();
        if(!event.isUseItem() || mc.screen!=null || mc.player==null || !mc.player.isShiftKeyDown())return;
        if(wearing(mc.player)) {
            if(!useLatched)PacketDistributor.sendToServer(new CbcGcThermometerRemovePayload());
            event.setCanceled(true);event.setSwingHand(false);
        } else if(!mc.player.getItemInHand(event.getHand()).is(CbcGcModItems.THERMOMETER)) {
            return;
        } else if(useLatched) {
            // Holding RMB after retrieval must not place the just-returned instrument back under the arm.
            event.setCanceled(true);event.setSwingHand(false);
        }
        // Also latch the initial placement so holding the same click does not immediately retrieve it.
        useLatched=true;
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) {
        var mc=Minecraft.getInstance();
        if(event.getHand()!=InteractionHand.MAIN_HAND || !wearing(mc.player) || mc.player.isInvisible())return;
        var pose=event.getPoseStack();pose.pushPose();
        int side=mc.player.getMainArm()==HumanoidArm.RIGHT?1:-1;
        pose.translate(side*.355,-.536,-.85);
        pose.mulPose(Axis.ZP.rotationDegrees(-side*10));
        pose.scale(-.27f*side,.27f,.27f);
        draw(pose,event.getMultiBufferSource(),event.getPackedLight(),mc.player.getId());
        pose.popPose();
    }
    private static void draw(PoseStack pose,MultiBufferSource buffers,int light,int seed) {
        var mc=Minecraft.getInstance();
        mc.getItemRenderer().renderStatic(new ItemStack(CbcGcModItems.THERMOMETER.get()),ItemDisplayContext.NONE,
                light,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,seed);
    }
    /** Both the ordinary player layer and the couch's headless first-person model use this seam. */
    static void underarm(PlayerModel<AbstractClientPlayer> model,AbstractClientPlayer player,
                         PoseStack pose,MultiBufferSource buffers,int light) {
        if(!wearing(player) || player.isInvisible())return;
        int side=player.getMainArm()==HumanoidArm.RIGHT?-1:1;
        pose.pushPose();
        model.body.translateAndRotate(pose);
        // The red tip is tucked under the sleeve; the scale faces the patient.
        pose.translate(side*.293,.326,-.213);
        pose.mulPose(Axis.YP.rotationDegrees(75*side));
        pose.mulPose(Axis.ZP.rotationDegrees(-18*side));
        pose.scale(.265f*side,.265f,.265f);
        draw(pose,buffers,light,player.getId());
        pose.popPose();
    }
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for(var skin:event.getSkins()) {
            PlayerRenderer renderer=event.getSkin(skin);
            if(renderer!=null)renderer.addLayer(new UnderarmLayer(renderer));
        }
    }
    private static final class UnderarmLayer extends RenderLayer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>> {
        UnderarmLayer(PlayerRenderer renderer){super(renderer);}
        @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
                float swing,float swingAmount,float partial,float age,float yaw,float pitch) {
            underarm(getParentModel(),player,pose,buffers,light);
        }
    }
    private CbcGcThermometerClient(){}
}
