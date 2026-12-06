package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.init.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.function.DoubleSupplier;

/** An accepted treatment is not a certificate of sterility. Only the server sees surviving traces. */
public final class CbcGcEquipmentDisinfection {
    public static boolean eligible(ItemStack stack) {
        return stack.is(CbcGcModItems.SYRINGE) ? !CbcGcSyringePathogens.filled(stack)
                : stack.is(CbcGcModItems.TEST_TUBE) && !CbcGcTubePathogens.filled(stack);
    }
    public static List<CbcGcBioTrace> survivors(List<CbcGcBioTrace> traces,long now,DoubleSupplier roll) {
        return CbcGcBioTrace.merge(List.of(),traces,now).stream().filter(trace -> {
            double chance=CbcGcProgressionModules.calculate(trace.blueprint().levels()).antisepticSurvivalChance();
            return chance>0 && roll.getAsDouble()<chance;
        }).toList();
    }
    /** Returns only whether the empty equipment can be treated, never whether treatment killed every strain. */
    public static boolean treat(ItemStack stack,long now,DoubleSupplier roll) {
        if(!eligible(stack) || stack.getCount()!=1)return false;
        boolean syringe=stack.is(CbcGcModItems.SYRINGE);
        var key=syringe?CbcGcModDataComponents.DIRTY_NEEDLE:CbcGcModDataComponents.TUBE_RESIDUE;
        var remaining=survivors(stack.getOrDefault(key,List.of()),now,roll);
        if(remaining.isEmpty())stack.remove(key);else stack.set(key,remaining);
        stack.set(DataComponents.MAX_STACK_SIZE,1);
        return true;
    }
    private CbcGcEquipmentDisinfection() { }
}
