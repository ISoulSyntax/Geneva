package net.mcreator.cbcgc.create;

import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.block.Block;

public final class CbcGcPharmaCategory extends BasinCategory {
    private final AnimatedKinetics animation;
    public CbcGcPharmaCategory(Info<BasinRecipe> info,CbcGcPharmaStation station,Block block) {
        super(info,false);
        animation=new AnimatedKinetics() {
            @Override public void draw(GuiGraphics graphics,int x,int y) {
                var pose=graphics.pose();
                pose.pushPose();
                pose.translate(x,y,200);
                pose.mulPose(Axis.XP.rotationDegrees(-15.5F));
                pose.mulPose(Axis.YP.rotationDegrees(157.5F));
                int scale=26;
                blockElement(block.defaultBlockState()).scale(scale).render(graphics);
                float angle=getCurrentAngle();
                if(station==CbcGcPharmaStation.PRESS)pose.translate(0,scale*3*(1-Math.cos(Math.toRadians(angle)))/32,0);
                if(station==CbcGcPharmaStation.PACKER)pose.translate(scale*5*(1-Math.cos(Math.toRadians(angle)))/32,0,0);
                blockElement(CbcGcPartialModels.movingPart(station))
                        .rotateBlock(0,0,station==CbcGcPharmaStation.AUTOCLAVE || station==CbcGcPharmaStation.REACTOR?angle:0)
                        .scale(scale).render(graphics);
                pose.popPose();
            }
        };
    }
    @Override public void draw(BasinRecipe recipe,IRecipeSlotsView slots,GuiGraphics graphics,double mouseX,double mouseY) {
        super.draw(recipe,slots,graphics,mouseX,mouseY);
        animation.draw(graphics,getBackground().getWidth()/2+3,51);
    }
}
