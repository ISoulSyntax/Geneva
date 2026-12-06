package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcTestTubeItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

/** The specimen, donor provenance and persistent vessel residue are separate components. */
public final class CbcGcTubePathogens {
    public static CbcGcBloodSample blood(ItemStack tube){return tube.get(CbcGcModDataComponents.BLOOD_SAMPLE);}
    public static java.util.List<CbcGcBioTrace> residue(ItemStack tube){return tube.getOrDefault(CbcGcModDataComponents.TUBE_RESIDUE,java.util.List.of());}
    public static boolean sample(ItemStack tube) {
        return blood(tube)!=null || tube.has(CbcGcModDataComponents.STRAIN_ID) || !tube.getOrDefault(CbcGcModDataComponents.TUBE_CONTENTS,java.util.List.of()).isEmpty();
    }
    public static boolean filled(ItemStack tube){return sample(tube) || !CbcGcTestTubeItem.fluid(tube).isEmpty();}
    public static java.util.List<CbcGcBioTrace> bloodTraces(java.util.List<CbcGcBioTrace> traces) {
        return traces.stream().filter(t->t.blueprint().level("blood_transmission")>0).toList();
    }
    /** Refuse incompatible/full mixtures instead of silently losing a real strain at the bounded codec limit. */
    public static boolean compatible(java.util.List<CbcGcBioTrace> a,java.util.List<CbcGcBioTrace> b) {
        var seen=new java.util.HashMap<java.util.UUID,String>();
        for(var list:java.util.List.of(a,b))for(var trace:list) {
            var previous=seen.putIfAbsent(trace.strain(),trace.config());
            if(previous!=null && !previous.equals(trace.config()) || seen.size()>8)return false;
        }
        return true;
    }
    public static java.util.List<CbcGcBioTrace> contents(ItemStack tube) {
        if(!filled(tube))return java.util.List.of();
        return CbcGcBioTrace.merge(java.util.List.of(),rawContents(tube),System.currentTimeMillis());
    }
    public static boolean validContents(ItemStack tube){return compatible(java.util.List.of(),rawContents(tube));}
    private static java.util.List<CbcGcBioTrace> rawContents(ItemStack tube) {
        var result=new java.util.ArrayList<>(tube.getOrDefault(CbcGcModDataComponents.TUBE_CONTENTS,java.util.List.<CbcGcBioTrace>of()));
        var id=tube.get(CbcGcModDataComponents.STRAIN_ID);var config=tube.get(CbcGcModDataComponents.PATHOGEN_CONFIG);
        if(id!=null && CbcGcPathogenBlueprint.parse(config).isPresent())try {
            result.add(new CbcGcBioTrace(java.util.UUID.fromString(id),config,Long.MAX_VALUE));
        } catch(IllegalArgumentException ignored) { }
        var fluid=CbcGcTestTubeItem.fluid(tube);
        if(!fluid.isEmpty())result.addAll(fluid.getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of()));
        result.addAll(residue(tube));return result;
    }
    public static void stain(ItemStack tube,java.util.List<CbcGcBioTrace> traces) {
        var dirty=CbcGcBioTrace.merge(residue(tube),bloodTraces(traces),System.currentTimeMillis());
        if(!dirty.isEmpty())tube.set(CbcGcModDataComponents.TUBE_RESIDUE,dirty);
    }
    public static void updateStackSize(ItemStack tube){tube.set(DataComponents.MAX_STACK_SIZE,1);}
    public static void empty(ItemStack tube) {
        stain(tube,contents(tube));
        tube.remove(CbcGcModDataComponents.BLOOD_SAMPLE);tube.remove(CbcGcModDataComponents.TUBE_CONTENTS);
        CbcGcMedicalReport.clear(tube);
        tube.remove(CbcGcModDataComponents.STRAIN_ID);tube.remove(CbcGcModDataComponents.PATHOGEN_CONFIG);tube.remove(CbcGcModDataComponents.TUBE_FLUID);
        updateStackSize(tube);
    }
    private CbcGcTubePathogens() { }
}
