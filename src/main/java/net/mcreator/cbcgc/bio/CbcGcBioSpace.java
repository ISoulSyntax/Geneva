package net.mcreator.cbcgc.bio;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.fml.ModList;

/** Optional spatial adapter: no Sable classes are resolved in ordinary installations. */
public final class CbcGcBioSpace {
    public static boolean physics(){return ModList.get().isLoaded("sable");}
    public static Vec3 world(Level level,Vec3 point){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.world(level,point):point;}
    public static Vec3 anchor(Entity entity,Vec3 point){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.anchor(entity,point):point;}
    public static java.util.UUID owner(ServerLevel level,BlockPos pos){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.owner(level,pos):null;}
    public static double distanceSquared(Entity a,Entity b){return world(a.level(),a.position()).distanceToSqr(world(b.level(),b.position()));}
    public static AABB bounds(Entity entity){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.bounds(entity):entity.getBoundingBox();}
    public static boolean contact(Entity a,Entity b){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.contact(a,b):a.getBoundingBox().intersects(b.getBoundingBox());}
    public static java.util.List<BlockPos> waterPositions(Level level,Vec3 point) {
        return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.waterPositions(level,point):java.util.List.of(BlockPos.containing(point));
    }
    public static Vec3 inFrame(Level level,Vec3 point,BlockPos frame){return physics()?net.mcreator.cbcgc.compat.CbcGcSableBioCompat.inFrame(level,point,frame):point;}
    public static java.util.List<LivingEntity> nearby(LivingEntity entity,double radius) {
        return ((ServerLevel)entity.level()).getEntitiesOfClass(LivingEntity.class,bounds(entity).inflate(radius),e->e!=entity && e.isAlive() && !e.isSpectator());
    }
    private CbcGcBioSpace() { }
}
