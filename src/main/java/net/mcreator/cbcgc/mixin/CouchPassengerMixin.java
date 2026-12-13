package net.mcreator.cbcgc.mixin;

import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import net.mcreator.cbcgc.block.CbcGcCouchBlock;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Match the server interaction box, first-person eyes and remote player's model. */
@Mixin(value=SeatEntity.class,remap=false)
public abstract class CouchPassengerMixin {
    @Unique private boolean cbcGc$lying;

    @Inject(method="positionRider",at=@At("HEAD"),cancellable=true)
    private void cbcGc$positionPatient(Entity passenger,Entity.MoveFunction move,CallbackInfo ci) {
        if(!(passenger instanceof Player player) || player.getVehicle()!=(Object)this)return;
        var facing=CbcGcCouchBlock.facing(player);
        if(cbcGc$lying!=(facing!=null)) {
            cbcGc$lying=facing!=null;
            player.refreshDimensions();
        }
        if(facing==null)return;
        var seat=player.getVehicle().blockPosition();
        var center=Vec3.atCenterOf(seat).relative(facing,.5);
        var pillow=center.relative(facing,CbcGcCouchBlock.EYE_OFFSET);
        move.accept(player,pillow.x,pillow.y,pillow.z);
        var half=player.getBbWidth()/2;
        double x=facing.getStepX()==0?half:.97, z=facing.getStepZ()==0?half:.97;
        player.setBoundingBox(new AABB(center.x-x,center.y,center.z-z,center.x+x,center.y+player.getBbHeight(),center.z+z));
        ci.cancel();
    }

    @Inject(method="removePassenger",at=@At("TAIL"))
    private void cbcGc$restorePatient(Entity passenger,CallbackInfo ci) {
        if(cbcGc$lying) {
            cbcGc$lying=false;
            passenger.refreshDimensions();
        }
    }
}
