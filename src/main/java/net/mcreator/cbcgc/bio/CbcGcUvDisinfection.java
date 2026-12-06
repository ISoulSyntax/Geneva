package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import java.util.function.DoubleSupplier;

/** Surface treatment only: never erases the blood/pathogen contents of a sealed sample. */
public final class CbcGcUvDisinfection {
    public static double survivalChance(int level) { return Math.max(0,Math.min(5,level))*.05; }
    public static void treat(ItemStack item,long now,DoubleSupplier roll) {
        var decisions=new HashMap<UUID,Boolean>();
        filter(item,CbcGcModDataComponents.BIO_TRACES.get(),now,roll,decisions);
        if(item.is(net.mcreator.cbcgc.init.CbcGcModItems.SYRINGE) && !CbcGcSyringePathogens.filled(item))filter(item,CbcGcModDataComponents.DIRTY_NEEDLE.get(),now,roll,decisions);
        if(item.is(net.mcreator.cbcgc.init.CbcGcModItems.TEST_TUBE) && !CbcGcTubePathogens.filled(item))filter(item,CbcGcModDataComponents.TUBE_RESIDUE.get(),now,roll,decisions);
    }
    private static void filter(ItemStack item,net.minecraft.core.component.DataComponentType<List<CbcGcBioTrace>> key,long now,DoubleSupplier roll,Map<UUID,Boolean> decisions) {
        var traces=item.get(key);if(traces==null)return;
        var survivors=CbcGcBioTrace.merge(List.of(),traces,now).stream().filter(trace->decisions.computeIfAbsent(trace.strain(),id->{
            double chance=survivalChance(trace.blueprint().level("uv_resistance"));return chance>0 && roll.getAsDouble()<chance;
        })).toList();
        if(survivors.isEmpty())item.remove(key);else item.set(key,survivors);
    }
    private CbcGcUvDisinfection() { }
}
