package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.minecraft.world.item.ItemStack;

/** Server rules shared by preview, installation and final assembly. Never silently destroys incompatible items. */
public final class CbcGcChassisRules {
    public enum Error {
        NONE, RETRO_LIMIT, RETRO_ROUTE, RETRO_BLOOD_REQUIRED, BULLET_LIPID,
        ICOSAHEDRAL_LIMIT, DOUBLE_LOCK_ROUTE, DOUBLE_LOCK_REQUIRED, LIPID_OBJECT_LEVEL,
        LATENCY_RAPID_ONSET, MUTATION_CONFLICT;
        public String key() { return "message.cbc_gc.chassis."+name().toLowerCase(java.util.Locale.ROOT); }
    }
    public static String variant(ItemStack[] chassis,int slot) {
        if(slot<0 || slot>=chassis.length || !(chassis[slot].getItem() instanceof CbcGcChassisItem item)
                || item.getSlotType().ordinal()!=slot) return "";
        return item.getVariant();
    }
    public static int hardLimit(ItemStack[] chassis) {
        return variant(chassis,0).equals("ssrna_rt")?3:variant(chassis,1).equals("icosahedral")?5:0;
    }
    public static Error validate(ItemStack[] chassis,int[] levels,boolean complete) {
        if(CbcGcPathogenStats.level(levels,"latency")>0 && CbcGcPathogenStats.level(levels,"rapid_onset")>0)
            return Error.LATENCY_RAPID_ONSET;
        if(CbcGcPathogenStats.level(levels,"instability")>0 && CbcGcPathogenStats.level(levels,"genome_stability")>0)
            return Error.MUTATION_CONFLICT;
        String genome=variant(chassis,0),capsid=variant(chassis,1),envelope=variant(chassis,2),surface=variant(chassis,3);
        int count=0,routes=0;
        boolean foreignRetroRoute=false,foreignDoubleLockRoute=false;
        for(int i=0;i<levels.length && i<CbcGcPathogenModules.MVP.size();i++) if(levels[i]>0) {
            count++;
            var module=CbcGcPathogenModules.MVP.get(i);
            if(module.category()==CbcGcPathogenModules.Category.TRANSMISSION) {
                routes++; if(!module.id().equals("blood_transmission")) foreignRetroRoute=true;
                if(!java.util.Set.of("air_transmission","contact_transmission","water_transmission","blood_transmission")
                        .contains(module.id())) foreignDoubleLockRoute=true;
            }
        }
        if(genome.equals("ssrna_rt")) {
            if(count>3) return Error.RETRO_LIMIT;
            if(foreignRetroRoute) return Error.RETRO_ROUTE;
            if(complete && CbcGcPathogenStats.level(levels,"blood_transmission")==0) return Error.RETRO_BLOOD_REQUIRED;
        }
        if(capsid.equals("icosahedral") && count>5) return Error.ICOSAHEDRAL_LIMIT;
        if(capsid.equals("bullet") && !envelope.equals("lipid") && (complete || !envelope.isEmpty())) return Error.BULLET_LIPID;
        if(surface.equals("double_lock")) {
            if(routes>1 || foreignDoubleLockRoute) return Error.DOUBLE_LOCK_ROUTE;
            if(complete && routes==0) return Error.DOUBLE_LOCK_REQUIRED;
        }
        // Later agreement permits levels I-III for lipid object transmission, unlike the oldest total ban.
        if(envelope.equals("lipid") && CbcGcPathogenStats.level(levels,"object_transmission")>=4) return Error.LIPID_OBJECT_LEVEL;
        return Error.NONE;
    }
    private CbcGcChassisRules() { }
}
