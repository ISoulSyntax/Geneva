package net.mcreator.cbcgc.init;

import com.mojang.math.Axis;
import com.simibubi.create.compat.jei.category.animations.AnimatedKinetics;
import mezz.jei.api.*;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.create.CbcGcPartialModels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Interactive formulas are the same objects the server uses to debit the table. */
@JeiPlugin
public final class CbcGcImmuneJei implements IModPlugin {
    private static final RecipeType<CbcGcImmuneFormula> TYPE=RecipeType.create("cbc_gc","immune_station",CbcGcImmuneFormula.class);
    @Override public ResourceLocation getPluginUid(){return ResourceLocation.fromNamespaceAndPath("cbc_gc","immune_jei");}
    @Override public void registerExtraIngredients(IExtraIngredientRegistration r) {
        r.addExtraItemStacks(java.util.List.of(CbcGcModItems.SERUM_AMPOULE.get().getDefaultInstance(),
                CbcGcModItems.VACCINE_AMPOULE.get().getDefaultInstance()));
    }
    @Override public void registerCategories(IRecipeCategoryRegistration r) {
        r.addRecipeCategories(new Category(r.getJeiHelpers().getGuiHelper().createDrawableItemLike(CbcGcModBlocks.IMMUNE_STATION.get())));
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration r){r.addRecipeCatalyst(CbcGcModBlocks.IMMUNE_STATION.get(),TYPE);}
    @Override public void registerRecipes(IRecipeRegistration r){
        r.addRecipes(TYPE,java.util.stream.IntStream.range(-1,25).mapToObj(CbcGcImmuneFormula::new).toList());
    }
    private static final class Category implements IRecipeCategory<CbcGcImmuneFormula> {
        private final IDrawable icon;
        Category(IDrawable icon){this.icon=icon;}
        public RecipeType<CbcGcImmuneFormula> getRecipeType(){return TYPE;}
        public Component getTitle(){return Component.translatable("block.cbc_gc.immune_station");}
        public IDrawable getIcon(){return icon;}
        public int getWidth(){return 174;}
        public int getHeight(){return 99;}
        public void setRecipe(IRecipeLayoutBuilder builder,CbcGcImmuneFormula recipe,IFocusGroup focus) {
            for(int i=0;i<5;i++){
                var stack=recipe.ingredient(i);
                if(stack.isEmpty())continue;
                if(i==0)stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.translatable("item.cbc_gc.medical_report"));
                builder.addSlot(i==4?RecipeIngredientRole.OUTPUT:i==0?RecipeIngredientRole.CATALYST:RecipeIngredientRole.INPUT,
                        i==4?150:4+20*i,31).setStandardSlotBackground().addItemStack(stack);
            }
        }
        private final AnimatedKinetics press=new AnimatedKinetics(){
            public void draw(GuiGraphics g,int x,int y) {
                var pose=g.pose();pose.pushPose();pose.translate(x,y,200);
                pose.mulPose(Axis.XP.rotationDegrees(-18));pose.mulPose(Axis.YP.rotationDegrees(155));
                blockElement(CbcGcModBlocks.IMMUNE_STATION.get().defaultBlockState()).scale(32).render(g);
                pose.translate(0,2*(1-Math.cos(Math.toRadians(getCurrentAngle()))),0);
                blockElement(CbcGcPartialModels.AMPOULE_PRESS).scale(32).render(g);
                pose.popPose();
            }
        };
        public void draw(CbcGcImmuneFormula recipe,IRecipeSlotsView slots,GuiGraphics g,double mx,double my) {
            var font=Minecraft.getInstance().font;
            var title=recipe.vaccine()?Component.translatable("lab.cbc_gc.vaccine_pair",CbcGcImmuneCodes.pairName(recipe.pair()))
                    :Component.translatable("lab.cbc_gc.serum");
            g.drawString(font,title,5,5,0xff34323b,false);
            g.drawString(font,recipe.ticks()/1200+":00",141,5,0xff34323b,false);
            g.drawString(font,"256 RPM",127,16,0xff554939,false);
            press.draw(g,115,41);
            g.drawWordWrap(font,Component.translatable(recipe.vaccine()?"lab.cbc_gc.jei_vaccine":"lab.cbc_gc.jei_serum"),4,65,166,0xff383444);
        }
    }
}
