package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.network.CbcGcOrganDebugAction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Explicit real-state changes, never an untrusted client-provided NBT write. */
public final class CbcGcOrganDebug {
    public static boolean apply(ServerPlayer viewer,LivingEntity target,String id,int preset) {
        var organ=CbcGcOrganRules.System.find(id);
        if(!CbcGcProgressionDebug.allowed(viewer,target) || !CbcGcProgressionDebug.watching(viewer,target)
                || organ==null || preset<0 || preset>4)return false;
        CbcGcOrganCrises.reset(target,organ);
        var state=CbcGcOrgans.load(target.getPersistentData().getCompound(CbcGcOrgans.KEY));
        if(preset==0)state.remove(organ);else state.put(organ,CbcGcOrganEffectRules.preset(preset));
        if(state.isEmpty())target.getPersistentData().remove(CbcGcOrgans.KEY);
        else target.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(state));
        var effects=target.getPersistentData().getCompound(CbcGcOrganEffects.KEY);
        effects.putInt(organ.id,0); // Evaluate preset directly, without recovery hysteresis from the old test.
        if(organ==CbcGcOrganRules.System.RESPIRATORY){effects.putDouble("Stamina",1);effects.putBoolean("Locked",false);effects.putInt("RecoveryDelay",0);}
        target.getPersistentData().put(CbcGcOrganEffects.KEY,effects);
        CbcGcOrganEffects.apply(target,0,true);
        return true;
    }
    public static void handle(Player sender,CbcGcOrganDebugAction action) {
        if(!(sender instanceof ServerPlayer player)
                || !(player.serverLevel().getEntity(action.targetId()) instanceof LivingEntity target))return;
        var data=player.getPersistentData();long tick=player.serverLevel().getGameTime();
        if(data.contains("cbc_gc_organ_debug_tick") && tick-data.getLong("cbc_gc_organ_debug_tick")<4)return;
        if(apply(player,target,action.organ(),action.preset())) {
            data.putLong("cbc_gc_organ_debug_tick",tick);
            CbcGcProgressionDebug.publish(player,target);
        }
    }
    private CbcGcOrganDebug() {}
}
