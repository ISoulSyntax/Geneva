package net.mcreator.cbcgc.mixin;

import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.stream.Stream;

/** JEI 19 has no public tab-priority hook. Keep the user's order within each group. */
@Pseudo
@Mixin(targets="mezz.jei.library.recipes.RecipeCategoriesLookup",remap=false)
public abstract class JeiStationOrderMixin {
    @Shadow private IFocusGroup focusGroup;

    @Inject(method="get()Ljava/util/stream/Stream;",at=@At("RETURN"),cancellable=true)
    private void cbcGc$stationsFirst(CallbackInfoReturnable<Stream<IRecipeCategory<?>>> cir) {
        if(focusGroup.isEmpty())return;
        cir.setReturnValue(cir.getReturnValue().sorted(Comparator.comparing(
                category -> !category.getRecipeType().getUid().getNamespace().equals("cbc_gc"))));
    }
}
