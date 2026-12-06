package net.mcreator.cbcgc.weapon;

import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Permission/attribution context, never spawned or ticked. FakePlayer's blanket PvP veto is not a turret rule. */
public final class CbcGcFlameStandActor extends FakePlayer {
    public CbcGcFlameStandActor(ServerLevel level,GameProfile owner) { super(level,owner); }
    public boolean isOwner(Player target) { return getUUID().equals(target.getUUID()); }
    @Override public boolean canHarmPlayer(Player target) {
        if(isOwner(target)) return true;
        if(!serverLevel().getServer().isPvpAllowed()) return false;
        var team=getTeam();
        // Same rules as Player.canHarmPlayer, without FakePlayer's unconditional false.
        return team==null || !team.isAlliedTo(target.getTeam()) || team.isAllowFriendlyFire();
    }
}
