package net.mcreator.cbcgc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.mcreator.cbcgc.block.CbcGcBioWorkbenchBlock;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.create.CbcGcPartialModels;
import net.mcreator.cbcgc.bio.CbcGcBioArmKinematics;
import net.mcreator.cbcgc.menu.WorkbenchReagent;
import net.mcreator.cbcgc.bio.CbcGcBioMixture;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Лаборатория с тремя шарнирными манипуляторами.
 * Каждая треть цикла: поднести колбу → наклонить → перелить → вернуть.
 * Вся кинематика привязана к серверному прогрессу, а не к gameTime: при остановке
 * вала застывают стойки, руки, захваты и струя. Балки строятся между шарнирами,
 * поэтому не отрываются при движении. Установленные пробирки видны и в покое.
 */
public class CbcGcBioWorkbenchRenderer implements BlockEntityRenderer<CbcGcBioWorkbenchBlockEntity> {
    private static final int[] DOSE_COLORS={0xfff6c553,0xff51b6fa,0xff85d94b};
    private final ItemStack emptyGlass=new ItemStack(net.mcreator.cbcgc.init.CbcGcModItems.TEST_TUBE.get());
    private final java.util.Map<WorkbenchReagent,ItemStack> visuals=new java.util.EnumMap<>(WorkbenchReagent.class);
    private final java.util.Map<CbcGcBioWorkbenchBlockEntity,CbcGcBioMixture.Mixture> finishedMixtures = new java.util.WeakHashMap<>();

    public CbcGcBioWorkbenchRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(CbcGcBioWorkbenchBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        if (!(be.getBlockState().getBlock() instanceof CbcGcBioWorkbenchBlock)) return;
        float progress = be.getAnimationProgress(partialTick);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(yaw(be.getBlockState().getValue(CbcGcBioWorkbenchBlock.FACING))));
        pose.translate(-.5,0,-.5);
        // Храним источник, не VertexConsumer: переключение RenderType может завершить
        // общий BufferBuilder. Старый consumer после этого кидает «Not building!».
        MultiBufferSource solid = buffers;
        part(be,pose,solid,light,CbcGcPartialModels.BIO_BODY);
        // Настоящее вращение заднего вала от скорости сети Create, без накопления
        // угла по FPS. При нулевой скорости угол сохраняется на BE клиентским тикером.
        pose.pushPose();
        pose.translate(.5,.5,15.51/16);
        pose.mulPose(Axis.ZP.rotationDegrees(be.getShaftAngle(partialTick)));
        part(be,pose,solid,light,CbcGcPartialModels.BIO_SHAFT);
        pose.popPose();

        boolean automatic=noArmTubes(be);
        for (int i=0; i<3; i++) {
            var arm = CbcGcBioArmKinematics.pose(i,progress,be.isCrafting());
            ItemStack tube = be.isCrafting()?sourceTube(be,i):be.getItem(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i);
            boolean assembling=be.isCrafting() && !be.getItem(CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT).isEmpty();
            boolean pouring=assembling && (automatic || !net.mcreator.cbcgc.item.CbcGcTestTubeItem.fluid(tube).isEmpty());
            beam(be,pose,solid,light,arm.base(),arm.shoulder(),CbcGcPartialModels.BIO_SUPPORT);
            beam(be,pose,solid,light,arm.shoulder(),arm.elbow(),CbcGcPartialModels.BIO_BEAM);
            beam(be,pose,solid,light,arm.elbow(),arm.wrist(),CbcGcPartialModels.BIO_BEAM);
            for (Vector3f joint : new Vector3f[]{arm.base(),arm.shoulder(),arm.elbow(),arm.wrist()}) {
                pose.pushPose(); translate(pose,joint);
                // Суставные крышки тоже поворачиваются вместе со своим сегментом.
                Vector3f next = joint == arm.base() ? arm.shoulder()
                        : joint == arm.shoulder() ? arm.elbow() : arm.wrist();
                if (joint != arm.wrist()) {
                    pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0,1,0),new Vector3f(next).sub(joint).normalize()));
                } else pose.mulPose(Axis.ZP.rotationDegrees(arm.tilt()));
                part(be,pose,solid,light,CbcGcPartialModels.BIO_JOINT); pose.popPose();
            }
            pose.pushPose(); translate(pose,arm.center());
            pose.mulPose(Axis.ZP.rotationDegrees(arm.tilt()));
            part(be,pose,solid,light,CbcGcPartialModels.BIO_GRIP);
            tube(be,pouring?emptyGlass:tube,pose,buffers,light,overlay);
            int color=0;
            if(pouring) {
                color=automatic?DOSE_COLORS[i]:CbcGcTestTubeClient.liquidColor(tube);
                float fill=1-CbcGcBioMixture.poured(progress,i);
                if(fill>0)mixtureContents(pose,buffers,light,overlay,color,fill,true);
            }
            pose.popPose();
            // Струя — геометрия, не частицы из render(): количество не зависит от FPS.
            if (arm.pouring() && pouring) {
                float receiverMouth = CbcGcBioArmKinematics.RECEIVER_CENTER_Y+CbcGcBioArmKinematics.TUBE_MOUTH;
                float height = arm.mouth().y-receiverMouth;
                liquid(be,pose,solid,light,arm.mouth().x,receiverMouth+height/2,arm.mouth().z,.3F,height,.3F,color);
            }
        }
        pose.pushPose(); pose.translate(.5,CbcGcBioArmKinematics.RECEIVER_CENTER_Y/16,.5);
        ItemStack receiver = be.getItem(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT);
        if (receiver.isEmpty()) receiver = be.getItem(CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT);
        if (!receiver.isEmpty() && progress>0 && (be.isCrafting() || !be.getItem(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).isEmpty())) {
            CbcGcBioMixture.Mixture mixture;
            if (be.isCrafting()) {
                finishedMixtures.remove(be);
                mixture=mixture(be,progress);
            } else mixture=finishedMixtures.computeIfAbsent(be,key->mixture(key,progress));
            // Только копия для рендера. Не создаём смесь/воду в реальном слоте.
            ItemStack glass=receiver.copy();
            glass.remove(CbcGcModDataComponents.TUBE_FLUID.get());
            glass.remove(CbcGcModDataComponents.STRAIN_ID.get());
            tube(be,glass,pose,buffers,light,overlay);
            if (mixture.fill()>0) mixtureContents(pose,buffers,light,overlay,mixture.color(),mixture.fill(),false);
        } else {
            finishedMixtures.remove(be);
            tube(be,receiver,pose,buffers,light,overlay);
        }
        pose.popPose();
        pose.popPose();
    }

    private static boolean noArmTubes(CbcGcBioWorkbenchBlockEntity be) {
        // Taking the empty glass out after completion must not recolour a paid result.
        if(be.paidArmType()!=null)return false;
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.REAGENT_COUNT;i++)
            if(!be.getItem(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i).isEmpty())return false;
        return true;
    }

    private ItemStack sourceTube(CbcGcBioWorkbenchBlockEntity be,int arm) {
        if(be.paidArmType()==null)return be.getItem(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+arm);
        var reagent=WorkbenchReagent.forType(be.paidArmType()).get(arm);
        return visuals.computeIfAbsent(reagent,WorkbenchReagent::displayTube);
    }

    private CbcGcBioMixture.Mixture mixture(CbcGcBioWorkbenchBlockEntity be,float progress) {
        if(noArmTubes(be))return CbcGcBioMixture.at(progress,DOSE_COLORS,new float[]{1,1,1});
        int[] colors=new int[3];
        float[] volumes=new float[3];
        for(int i=0;i<3;i++) {
            ItemStack tube=sourceTube(be,i);
            if(tube.isEmpty())continue;
            volumes[i]=net.mcreator.cbcgc.item.CbcGcTestTubeItem.fluid(tube).getAmount();
            colors[i]=CbcGcTestTubeClient.liquidColor(tube);
        }
        return CbcGcBioMixture.at(progress,colors,volumes);
    }

    private record LiquidVertex(float x,float y,float u,float v) {
        LiquidVertex interpolate(LiquidVertex to,float t) {
            return new LiquidVertex(x+(to.x-x)*t,y+(to.y-y)*t,u+(to.u-u)*t,v+(to.v-v)*t);
        }
    }

    /** При переливании остаток у горлышка, в приёмнике жидкость поднимается со дна. */
    private static void mixtureContents(PoseStack pose,MultiBufferSource buffers,int light,int overlay,
                                        int color,float fill,boolean inverted) {
        var sprite=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath("cbc_gc","item/test_tube_liquid"));
        float radius=(float)(Math.sqrt(.5)*.55);
        var square=java.util.List.of(
                new LiquidVertex(0,-radius,sprite.getU0(),sprite.getV1()),
                new LiquidVertex(radius,0,sprite.getU1(),sprite.getV1()),
                new LiquidVertex(0,radius,sprite.getU1(),sprite.getV0()),
                new LiquidVertex(-radius,0,sprite.getU0(),sprite.getV0()));
        float cutoff=(-5.65F+8.45F*(inverted?1-fill:fill))/16*.55F;
        var clipped=new java.util.ArrayList<LiquidVertex>();
        for(int i=0;i<square.size();i++) {
            LiquidVertex a=square.get(i), b=square.get((i+1)%square.size());
            boolean inside=(a.y<=cutoff)!=inverted, nextInside=(b.y<=cutoff)!=inverted;
            if(inside) clipped.add(a);
            if(inside!=nextInside) clipped.add(a.interpolate(b,(cutoff-a.y)/(b.y-a.y)));
        }
        if(clipped.size()<3) return;
        var consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        // Поверхности с обеих сторон плоского предмета. Маска не перекрывает ободок.
        for(int side : new int[]{-1,1}) {
            for(int i=1;i<clipped.size()-1;i++) {
                for(LiquidVertex vertex : new LiquidVertex[]{clipped.get(0),clipped.get(i),clipped.get(i+1),clipped.get(i+1)}) {
                    consumer.addVertex(pose.last(),vertex.x,vertex.y,side*.0175F)
                            .setColor(color).setUv(vertex.u,vertex.v)
                            .setOverlay(overlay).setLight(light).setNormal(pose.last(),0,0,side);
                }
            }
        }
    }

    /** Настоящий предмет: та же модель и тот же цвет содержимого, что в GUI. */
    private static void tube(CbcGcBioWorkbenchBlockEntity be,ItemStack stack,PoseStack pose,
                             MultiBufferSource buffers,int light,int overlay) {
        if (stack.isEmpty()) return;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(45));
        pose.scale(.55F,.55F,.55F);
        // FIXED наследует Y=180° от ванильной модели и зеркалит диагональ:
        // прежние +45° превращали пробирку в горизонтальную. NONE не добавляет позу.
        Minecraft.getInstance().getItemRenderer().renderStatic(stack,ItemDisplayContext.NONE,
                light,overlay,pose,buffers,be.getLevel(),0);
        pose.popPose();
    }

    private static void translate(PoseStack p, Vector3f v) { p.translate(v.x/16,v.y/16,v.z/16); }
    private static void part(CbcGcBioWorkbenchBlockEntity be,PoseStack p,MultiBufferSource out,int light,PartialModel model) {
        var buffer = CachedBuffers.partial(model,be.getBlockState()).light(light);
        buffer.renderInto(p,out.getBuffer(RenderType.solid()));
    }
    private static void beam(CbcGcBioWorkbenchBlockEntity be,PoseStack p,MultiBufferSource out,int light,
                             Vector3f a,Vector3f b,PartialModel model) {
        Vector3f delta=new Vector3f(b).sub(a);
        p.pushPose(); translate(p,a);
        p.mulPose(new Quaternionf().rotationTo(new Vector3f(0,1,0),new Vector3f(delta).normalize()));
        p.scale(1,delta.length()/16,1);
        part(be,p,out,light,model); p.popPose();
    }
    private static void liquid(CbcGcBioWorkbenchBlockEntity be,PoseStack p,MultiBufferSource out,int light,
                               float x,float y,float z,float sx,float sy,float sz,int color) {
        p.pushPose(); p.translate(x/16,y/16,z/16); p.scale(sx,sy,sz);
        var buffer = CachedBuffers.partial(CbcGcPartialModels.BIO_LIQUID,be.getBlockState()).color(color).light(light);
        buffer.renderInto(p,out.getBuffer(RenderType.solid()));
        p.popPose();
    }
    private static float yaw(Direction facing) {
        return switch(facing) { case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0; };
    }
}
