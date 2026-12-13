package net.mcreator.cbcgc.create;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/** Create's ingredient layout and live bowl/impeller animation, not an info page. */
public final class CbcGcFilteringCategory extends BasinCategory {
    private final AnimatedKinetics animation=new AnimatedKinetics() {
        @Override public void draw(GuiGraphics graphics,int x,int y) {
            var pose=graphics.pose();
            pose.pushPose();
            pose.translate(x,y,200);
            pose.mulPose(Axis.XP.rotationDegrees(-15.5F));
            pose.mulPose(Axis.YP.rotationDegrees(22.5F));
            int scale=23;
            blockElement(CbcGcModBlocks.FILTER_BASIN.get().defaultBlockState()).scale(scale).render(graphics);
            blockElement(CbcGcPartialModels.FILTER_BASIN_ROTOR).rotateBlock(0,getCurrentAngle()*2,0)
                    .scale(scale).render(graphics);
            blockElement(CbcGcPartialModels.FILTER_BASIN_SHAFT).rotateBlock(0,0,getCurrentAngle())
                    .scale(scale).render(graphics);
            pose.popPose();
        }
    };
    public CbcGcFilteringCategory(Info<BasinRecipe> info) { super(info,false); }
    @Override public void draw(BasinRecipe recipe,IRecipeSlotsView slots,GuiGraphics graphics,double mouseX,double mouseY) {
        super.draw(recipe,slots,graphics,mouseX,mouseY);
        animation.draw(graphics,getBackground().getWidth()/2+3,51);
    }
}
