package net.mcreator.cbcgc.gametest;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** Real loaded Sable sublevels and its assembly pipeline, not fake coordinate transforms. */
@PrefixGameTestTemplate(false)
public final class CbcGcSableBioGameTests {
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void mountedEmitterFollowsSablePositionAndRotation(GameTestHelper h) {
        try(var ship=new Ship(h,origin(h))) {
            var pos=ship.base.above();
            var state=CbcGcModBlocks.FLAME_STAND.get().defaultBlockState()
                    .setValue(net.mcreator.cbcgc.block.CbcGcFlameStandBlock.FACING,Direction.SOUTH);
            ship.level.setBlock(pos,state,3);
            var stand=(net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity)ship.level.getBlockEntity(pos);
            var owner=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            var item=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
            net.mcreator.cbcgc.item.CbcGcFlamethrowerItem.handler(item).fill(
                    new net.neoforged.neoforge.fluids.FluidStack(CbcGcModFluids.NAPALM.get(),1000),
                    net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(stand.install(owner,item),"mounted on physical block");
            ship.level.setBlock(pos.west(),Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
            for(double angle:new double[]{0,Math.PI/2}) {
                ship.move(1,0,0,angle);
                var origin=ship.global(.5,2.15,1.45);
                h.assertTrue(stand.muzzle().distanceToSqr(origin)<1e-8,"packet origin follows moving block");
                h.assertTrue(stand.direction().distanceToSqr(ship.global(.5,2.15,2.45).subtract(origin))<1e-8,
                        "orientation comes from the current pose");
                for(int n=0;n<net.mcreator.cbcgc.item.CbcGcFlamethrowerItem.WARMUP;n++)stand.tick();
                h.assertTrue(stand.firing(),"mounted emitter remains active across rotation");
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void flameImpactPlotCoordinatesAreProjectedToWorldAfterShipMovement(GameTestHelper h) {
        try(var ship=new Ship(h,origin(h).add(0,1,0))) {
            var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"uv_flame_frame"));
            for(double yaw:new double[]{0,Math.PI/2}) {
                ship.move(2,0,1,yaw);var local=ship.local(.5,.5,.5);
                var hit=new BlockHitResult(local,Direction.UP,ship.base,false);
                var actual=net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow.worldHit(player,hit);
                h.assertTrue(actual.distanceToSqr(ship.global(.5,.5,.5))<1e-8,"plot hit projected into physical world after movement/rotation");
                h.assertTrue(hit.getBlockPos().equals(ship.base) && hit.getDirection()==Direction.UP,"interaction retains original block and face");
            }
        }h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void flameRealSableRayProducesBoundedPathAtRotatedPhysicalBlock(GameTestHelper h) {
        // Keep both ends inside the fixture after the second translation and 90° turn.
        try(var ship=new Ship(h,origin(h).add(-1.5,1,0))) {
            var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"flame_ray_frame"));
            for(double angle:new double[]{0,Math.PI/2}) {
                ship.move(1,0,0,angle);
                Vec3 start=ship.global(.5,.5,-2),end=ship.global(.5,.5,2);
                var pose=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.worldPose(ship.level,0,ship.local(.5,.5,-2),new Vec3(0,0,1),4);
                h.assertTrue(pose.eye().distanceToSqr(start)<1e-8 && pose.eye().add(pose.direction().scale(4)).distanceToSqr(end)<1e-8,
                        "plot-local camera and its direction share the same world frame");
                var hit=h.getLevel().clip(new net.minecraft.world.level.ClipContext(start,end,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.ANY,player));
                h.assertTrue(hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getBlockPos().equals(ship.base),
                        "actual Sable ray hits physical block");
                Vec3 world=net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow.worldHit(player,hit);
                h.assertTrue(start.distanceToSqr(world)<16,"hit converts from plot to a nearby physical point");
                h.assertTrue(net.mcreator.cbcgc.weapon.CbcGcFlamethrower.straightPath(start,world,hit).bounded(start),
                        "actual Sable hit never freezes path as mixed coordinates");
            }
        }h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void uvLampFollowsRealMovingRotatingShipWithoutLeavingOldField(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var ship=new Ship(h,origin(h).add(0,1,0))) {
            var lampPos=ship.base;var state=CbcGcModBlocks.UV_LAMP.get().defaultBlockState()
                    .setValue(net.mcreator.cbcgc.block.CbcGcUvLampBlock.FACE,net.minecraft.world.level.block.state.properties.AttachFace.CEILING);
            h.getLevel().setBlock(lampPos.above(),Blocks.STONE.defaultBlockState(),3);h.getLevel().setBlock(lampPos,state,3);ship.refresh();
            var lamp=(net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity)h.getLevel().getBlockEntity(lampPos);h.assertTrue(lamp.charge(now),"physical lamp charges");
            var emitter=net.mcreator.cbcgc.block.CbcGcUvLampBlock.emitter(lampPos,lamp.getBlockState());var point=CbcGcBioSpace.world(h.getLevel(),emitter).add(0,-2,0);
            h.assertTrue(CbcGcUvLight.illuminated(h.getLevel(),point,0,now),"ship lamp reaches ground/world space");
            ship.move(100,0,0,Math.PI/2);h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),point,20,now),"no phantom field at old position");
            point=CbcGcBioSpace.world(h.getLevel(),emitter).add(0,-2,0);h.assertTrue(CbcGcUvLight.illuminated(h.getLevel(),point,40,now),"field follows actual moved rotated position");
        }h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void uvShipLampActuallyTreatsDepotInDifferentPhysicalFrame(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var ship=new Ship(h,origin(h).add(0,1,0))) {
            var state=CbcGcModBlocks.UV_LAMP.get().defaultBlockState().setValue(net.mcreator.cbcgc.block.CbcGcUvLampBlock.FACE,net.minecraft.world.level.block.state.properties.AttachFace.CEILING);
            h.getLevel().setBlock(ship.base.above(),Blocks.STONE.defaultBlockState(),3);h.getLevel().setBlock(ship.base,state,3);ship.refresh();
            ((net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity)h.getLevel().getBlockEntity(ship.base)).charge(now);
            var depotPos=BlockPos.containing(ship.global(.5,-3,.5));h.getLevel().setBlock(depotPos,com.simibubi.create.AllBlocks.DEPOT.getDefaultState(),3);
            var depot=(com.simibubi.create.content.logistics.depot.DepotBlockEntity)h.getLevel().getBlockEntity(depotPos);var item=new ItemStack(Items.PAPER);item.set(CbcGcModDataComponents.BIO_TRACES,java.util.List.of(trace("object_transmission:1")));depot.setHeldItem(item);
            for(int second=0;second<=30;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
            h.assertTrue(depot.getHeldItem().getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of()).isEmpty(),"real plot lamp discovers and treats world-space depot without loading unrelated plots");
            h.getLevel().removeBlock(depotPos,false);
        }h.succeed();
    }
    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    private static CbcGcBioTrace trace(String modules){return new CbcGcBioTrace(java.util.UUID.randomUUID(),BODY+modules,Long.MAX_VALUE);}
    static Vec3 origin(GameTestHelper h){return CbcGcBioSpace.world(h.getLevel(),Vec3.atLowerCornerOf(h.absolutePos(new BlockPos(3,3,3))));}
    static final class Ship implements AutoCloseable {
        final ServerLevel level;final ServerSubLevel sub;final BlockPos base;
        final java.util.List<LivingEntity> entities=new java.util.ArrayList<>();
        Ship(GameTestHelper h,Vec3 position) {
            level=h.getLevel();sub=SableTestHelper.spawnSingleBlockSubLevel(SubLevelContainer.getContainer(level),new Vector3d(position.x,position.y,position.z),Blocks.STONE.defaultBlockState());
            base=sub.getPlot().getCenterBlock();sub.logicalPose().rotationPoint().set(base.getX(),base.getY(),base.getZ());
            sub.logicalPose().position().set(position.x,position.y,position.z);refresh();
        }
        void refresh(){sub.getPlot().updateBoundingBox();sub.updateBoundingBox();sub.forceUpdateGlobalBounds();sub.updateLastPose();}
        Vec3 local(double x,double y,double z){return Vec3.atLowerCornerOf(base).add(x,y,z);}
        Vec3 global(double x,double y,double z){return sub.logicalPose().transformPosition(local(x,y,z));}
        LivingEntity cow(double x,double y,double z){
            var p=local(x,y,z);var e=cowAt(level,p);
            // Sable kicks new entities into world space on add. Exercise its local-coordinate
            // window too; the delayed physics test below separately covers normal live kicking.
            e.setPos(p.x,p.y,p.z);entities.add(e);return e;
        }
        void move(double x,double y,double z,double yaw){sub.logicalPose().position().add(x,y,z);sub.logicalPose().orientation().rotationY(yaw);refresh();}
        @Override public void close(){
            entities.forEach(Entity::discard);var container=SubLevelContainer.getContainer(level);
            if(!sub.isRemoved() && container.getSubLevel(sub.getUniqueId())==sub)SableTestHelper.removeSubLevel(container,sub);
        }
    }
    static LivingEntity cowAt(ServerLevel level,Vec3 pos) {
        var e=EntityType.COW.create(level);e.setNoAi(true);e.setNoGravity(true);e.setPos(pos.x,pos.y,pos.z);level.addFreshEntity(e);return e;
    }
    private static void infect(LivingEntity source,CbcGcBioTrace trace,long now) {
        CbcGcInfections.transmit(source,trace.infection(now),now);CbcGcInfections.debugFinishIncubation(source,now);
    }
    private static void expose(LivingEntity target,long now) {
        for(int tick=0;tick<=200;tick+=20){target.getRandom().setSeed(4096);CbcGcTransmissionEvents.process(target,tick,now);}
    }
    private static boolean dose(LivingEntity target,CbcGcBioTrace trace){return target.getPersistentData().getCompound(CbcGcTransmission.KEY).contains(trace.strain().toString());}
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void airTransmitsGroundToShipShipToGroundSameShipAndBetweenShips(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(2,0,0))) {
            for(int direction=0;direction<4;direction++) {
                LivingEntity source=direction==0?cowAt(h.getLevel(),a.global(.5,1,.5).add(-1,0,0)):a.cow(.5,1,.5);
                LivingEntity target=switch(direction){case 0->a.cow(.5,1,.5);case 1->cowAt(h.getLevel(),a.global(.5,1,.5).add(1,0,0));case 2->a.cow(1.5,1,.5);default->b.cow(.5,1,.5);};
                try {
                    var trace=trace("air_transmission:5");infect(source,trace,now);
                    h.assertTrue(CbcGcBioSpace.distanceSquared(source,target)<36,"actual physical distance is within air radius");
                    expose(target,now);
                    h.assertTrue(CbcGcTransmission.has(target,trace.strain(),now),"real ambient processing infects direction "+direction);
                } finally {source.discard();target.discard();}
            }
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void movingAndRotatingShipDoesNotLeavePhantomAirSourcesAtOldLocation(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(2,0,0))) {
            var source=a.cow(.5,1,.5);var target=b.cow(.5,1,.5);var trace=trace("air_transmission:5");infect(source,trace,now);
            CbcGcTransmissionEvents.process(target,0,now);h.assertTrue(dose(target,trace),"nearby ships exchange exposure");
            target.getPersistentData().remove(CbcGcTransmission.KEY);a.move(100,0,0,Math.PI/2);
            CbcGcTransmissionEvents.process(target,20,now);h.assertFalse(dose(target,trace),"nearby storage plots cannot transmit after ships separate; source="+source.position()+" world="+CbcGcBioSpace.world(h.getLevel(),source.position())+" target="+target.position()+" world="+CbcGcBioSpace.world(h.getLevel(),target.position())+" pose="+a.sub.logicalPose());
            var p=CbcGcBioSpace.world(h.getLevel(),source.position());var recipient=cowAt(h.getLevel(),p.add(1,0,0));
            try {CbcGcTransmissionEvents.process(recipient,40,now);h.assertTrue(dose(recipient,trace),"translated rotated source still transmits at actual new position");}
            finally {recipient.discard();}
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void realRotatedHullBlocksAirAcrossWorldAndOtherShip(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h))) {
            var source=a.cow(.5,1,.5);var trace=trace("air_transmission:5");infect(source,trace,now);
            for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.base.offset(1,y,z),Blocks.STONE.defaultBlockState(),3);
            a.move(0,0,0,Math.PI/2);var point=a.global(3,1,.5);var target=cowAt(h.getLevel(),point);
            try {
                h.assertFalse(CbcGcBioEnvironment.visible(h.getLevel(),source.getEyePosition(),target.getEyePosition(),target),"actual rotated hull blocks clip across coordinate frames; source="+source.position()+" world="+CbcGcBioSpace.world(h.getLevel(),source.position())+" target="+target.position()+" hull="+a.sub.boundingBox());
                CbcGcTransmissionEvents.process(target,0,now);h.assertFalse(dose(target,trace),"hull prevents accumulation");
                for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)h.getLevel().setBlock(a.base.offset(1,y,z),Blocks.AIR.defaultBlockState(),3);
                a.refresh();CbcGcTransmissionEvents.process(target,20,now);h.assertTrue(dose(target,trace),"removing hull opens airborne route");
            } finally {target.discard();}
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void contactBetweenDifferentShipsUsesPhysicalBoxesNotStorageCoordinates(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(.3,0,0))) {
            var source=a.cow(.5,1,.5);var target=b.cow(.5,1,.5);var trace=trace("contact_transmission:5");infect(source,trace,now);
            h.assertTrue(CbcGcBioSpace.contact(source,target),"physically intersecting entities touch across different storage plots");
            CbcGcTransmissionEvents.process(target,0,now);h.assertTrue(dose(target,trace),"actual contact route accrues exposure");
            b.move(3,0,0,Math.PI/4);target.getPersistentData().remove(CbcGcTransmission.KEY);
            h.assertFalse(CbcGcBioSpace.contact(source,target),"separated rotated entities do not touch; source="+source.position()+" bounds="+CbcGcBioSpace.bounds(source)+" target="+target.position()+" bounds="+CbcGcBioSpace.bounds(target)+" pose="+b.sub.logicalPose());
            CbcGcTransmissionEvents.process(target,20,now);h.assertFalse(dose(target,trace),"proximity alone never turns into contact");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void anchoredBioCloudMovesWithShipAndExposesGroundAndSecondShip(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(2,0,0))) {
            var trace=trace("air_transmission:5");var data=new CbcGcBioEnvironment();data.release(h.getLevel(),a.local(.5,2,.5),trace,now);
            var target=b.cow(.5,1,.5);data.exposeAir(h.getLevel(),target,0,now);h.assertTrue(dose(target,trace),"ship-anchored cloud reaches another physical object");
            target.getPersistentData().remove(CbcGcTransmission.KEY);a.move(50,0,0,Math.PI/2);
            data.exposeAir(h.getLevel(),target,20,now);h.assertFalse(dose(target,trace),"cloud does not remain at old ground position");
            var ground=cowAt(h.getLevel(),a.global(.5,1,.5).add(1,0,0));
            try {data.exposeAir(h.getLevel(),ground,40,now);h.assertTrue(dose(ground,trace),"moved cloud reaches world entity");}
            finally {ground.discard();}
            data.exposeAir(h.getLevel(),target,60,now+121000);h.assertValueEqual(data.cloudCount(),0,"movement does not refresh cloud expiration");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void shipWaterReachesWorldAndOtherShipAndSurvivesDataRoundtrip(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h))) {
            h.getLevel().setBlock(a.base,Blocks.WATER.defaultBlockState(),3);a.refresh();
            var data=CbcGcBioEnvironment.get(h.getLevel());var trace=trace("water_transmission:3");data.seedWater(h.getLevel(),a.base,trace,now);
            var target=b.cow(.5,.1,.5);var ground=cowAt(h.getLevel(),a.global(.5,.1,.5));
            try {
                CbcGcTransmissionEvents.process(target,0,now);CbcGcTransmissionEvents.process(ground,0,now);
                h.assertTrue(dose(target,trace) && dose(ground,trace),"actual world-space contact samples water in ship storage; ship="+dose(target,trace)+" ground="+dose(ground,trace)+" local="+a.base+" world="+a.global(.5,.1,.5)+" positions="+CbcGcBioSpace.waterPositions(h.getLevel(),ground.position())+" bounds="+a.sub.boundingBox());
                var earth=BlockPos.containing(a.global(.5,.1,.5));h.getLevel().setBlock(earth,Blocks.WATER.defaultBlockState(),3);
                var earthTrace=trace("water_transmission:2");data.seedWater(h.getLevel(),earth,earthTrace,now);
                CbcGcTransmissionEvents.process(target,20,now);
                h.assertTrue(dose(target,earthTrace),"ground water also reaches entity in a physical object's local frame");
                var before=data.waterAt(h.getLevel(),a.base,now);var restored=CbcGcBioEnvironment.load(data.save(new CompoundTag(),h.getLevel().registryAccess()),h.getLevel().registryAccess());
                a.move(30,0,0,Math.PI/2);
                h.assertTrue(restored.waterAt(h.getLevel(),a.base,now).equals(before),"water UUID/config/absolute deadline remain on moving rotated object after save/load");
                h.assertTrue(restored.waterAt(h.getLevel(),a.base,now+3*3600000L+1).isEmpty(),"real lifetime expires even on ship");
            } finally {ground.discard();}
        }
        h.succeed();
    }
    private static void move(ServerLevel level,BlockPos from,BlockPos to) {
        SubLevelAssemblyHelper.moveBlocks(level,new SubLevelAssemblyHelper.AssemblyTransform(from,to,0,Rotation.NONE,level),java.util.List.of(from));
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void actualSableBlockMovesCarryWaterContaminationWithoutDuplicationOrExpiryRefresh(GameTestHelper h) {
        long now=System.currentTimeMillis();var earth=BlockPos.containing(origin(h).add(-2,-1,-2));
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(3,0,0))) {
            h.getLevel().setBlock(earth,Blocks.WATER.defaultBlockState(),3);var data=CbcGcBioEnvironment.get(h.getLevel());
            data.seedWater(h.getLevel(),earth,trace("water_transmission:4"),now);var expected=data.waterAt(h.getLevel(),earth,now);
            move(h.getLevel(),earth,a.base);
            h.assertTrue(data.waterAt(h.getLevel(),earth,now).isEmpty() && data.waterAt(h.getLevel(),a.base,now).equals(expected),"earth to object moves, not copies, the actual contamination");
            move(h.getLevel(),a.base,b.base);
            h.assertTrue(data.waterAt(h.getLevel(),a.base,now).isEmpty() && data.waterAt(h.getLevel(),b.base,now).equals(expected),"object to object preserves strain and exact expiration");
            move(h.getLevel(),b.base,earth);
            h.assertTrue(data.waterAt(h.getLevel(),b.base,now).isEmpty() && data.waterAt(h.getLevel(),earth,now).equals(expected),"disassembly back to ground keeps contamination");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void realChestAssemblyRetainsItemContaminationDirtyNeedleAndContents(GameTestHelper h) {
        long now=System.currentTimeMillis();var earth=BlockPos.containing(origin(h).add(-2,-1,-2));
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(3,0,0))) {
            h.getLevel().setBlock(earth,Blocks.CHEST.defaultBlockState(),3);var chest=(ChestBlockEntity)h.getLevel().getBlockEntity(earth);
            var trace=trace("object_transmission:5,blood_transmission:3");var traces=java.util.List.of(trace);var paper=new ItemStack(Items.PAPER,13);paper.set(CbcGcModDataComponents.BIO_TRACES,traces);
            var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());syringe.set(CbcGcModDataComponents.DIRTY_NEEDLE,traces);syringe.set(CbcGcModDataComponents.SYRINGE_CONTENTS,traces);
            chest.setItem(0,paper);chest.setItem(1,syringe);
            var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
            tube.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(net.minecraft.resources.ResourceLocation.parse("minecraft:cow"),java.util.UUID.randomUUID(),"Ship donor",0xA03030,42));
            tube.set(CbcGcModDataComponents.TUBE_CONTENTS,traces);tube.set(CbcGcModDataComponents.TUBE_RESIDUE,traces);CbcGcTubePathogens.updateStackSize(tube);chest.setItem(2,tube);
            for(var dest:java.util.List.of(a.base,b.base,earth)) {
                move(h.getLevel(),chest.getBlockPos(),dest);chest=(ChestBlockEntity)h.getLevel().getBlockEntity(dest);
                h.assertTrue(chest!=null,"real chest block entity moved by Sable");
                h.assertValueEqual(chest.getItem(0).getCount(),13,"assembly cannot duplicate contaminated items");
                h.assertTrue(CbcGcItemContamination.traces(chest.getItem(0),now).equals(traces),"object traces survive earth/ship/ship/earth");
                h.assertTrue(CbcGcSyringePathogens.needle(chest.getItem(1)).equals(traces) && CbcGcSyringePathogens.contents(chest.getItem(1)).equals(traces),"assembly cannot empty or sterilize syringe");
                h.assertTrue(ItemStack.isSameItemSameComponents(chest.getItem(2),tube),"blood tube donor, contents and residual contamination survive real physical assembly/disassembly too");
            }
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void rotatedEnclosingBoxesCannotCreateFalseContact(GameTestHelper h) {
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(.5,0,.5))) {
            var left=a.cow(.5,1,.5);var right=b.cow(.5,1,.5);
            for(var e:java.util.List.of(left,right)) {
                var p=e.position();e.setBoundingBox(new AABB(p.x-2,p.y,p.z-.1,p.x+2,p.y+1,p.z+.1));
            }
            a.move(0,0,0,Math.PI/4);b.move(0,0,0,Math.PI/4);
            h.assertTrue(CbcGcBioSpace.bounds(left).intersects(CbcGcBioSpace.bounds(right)),"rotated broad-phase boxes overlap");
            h.assertFalse(CbcGcBioSpace.contact(left,right),"SAT rejects separated thin rotated boxes rather than infecting through bounding corners");
            b.move(-.45,0,-.45,Math.PI/4);
            h.assertTrue(CbcGcBioSpace.contact(left,right),"actual intersection of rotated boxes still counts");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void realBleedingAndMeleeDamageTransmitAcrossShipCoordinates(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(1,0,0))) {
            var source=a.cow(.5,1,.5);var trace=trace("blood_transmission:5,bleeding:1");infect(source,trace,now);
            var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"ship-blood"));
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);var position=a.global(2.5,1,.5);p.setPos(position.x,position.y,position.z);h.getLevel().addFreshEntity(p);
            try {
                for(int n=0;n<100 && !CbcGcTransmission.has(p,trace.strain(),now);n++) {
                    source.invulnerableTime=0;source.hurt(net.mcreator.cbcgc.damage.CbcGcDamageTypes.bleeding(h.getLevel()),.01F);
                }
                h.assertTrue(CbcGcTransmission.has(p,trace.strain(),now),"real bleeding hurt event reaches ground player within three physical blocks");
                var attacker=b.cow(.5,1,.5);
                for(int n=0;n<100 && !CbcGcTransmission.has(attacker,trace.strain(),now);n++) {
                    source.invulnerableTime=0;source.hurt(source.damageSources().mobAttack(attacker),.01F);
                }
                h.assertTrue(CbcGcTransmission.has(attacker,trace.strain(),now),"real melee damage splashes from one physical object to attacker on another");
            } finally {p.discard();}
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void livestockRouteAlsoUsesPhysicalDistanceAcrossObjects(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h));var b=new Ship(h,origin(h).add(1,0,0))) {
            var source=a.cow(.5,1,.5);var target=b.cow(.5,1,.5);var trace=trace("livestock_transmission:5");infect(source,trace,now);
            target.getRandom().setSeed(4096);CbcGcLivestockTransmission.process(source,100,now);
            h.assertTrue(CbcGcTransmission.has(target,trace.strain(),now),"registered livestock process finds another ship's animal");
            var other=b.cow(.5,1,.5);b.move(20,0,0,0);
            h.assertTrue(CbcGcLivestockTransmission.attempt(source,other,CbcGcInfections.list(source,now).getFirst(),CbcGcLivestockTransmission.Route.AIR,1000,now,0)==CbcGcLivestockTransmission.Result.INELIGIBLE,"separated ships cannot exchange livestock infection through plot coordinates");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void newObjectIdentityCannotInheritOldWaterFromReusedStorage(GameTestHelper h) {
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h))) {
            h.getLevel().setBlock(a.base,Blocks.WATER.defaultBlockState(),3);a.refresh();var data=CbcGcBioEnvironment.get(h.getLevel());
            data.seedWater(h.getLevel(),a.base,trace("water_transmission:3"),now);
            h.assertFalse(data.waterAt(h.getLevel(),a.base,now).isEmpty(),"original object owns contaminated water");
            a.sub.setUniqueId(java.util.UUID.randomUUID());
            h.assertTrue(data.waterAt(h.getLevel(),a.base,now).isEmpty(),"same block address with different object UUID cannot inherit contamination");
        }
        h.succeed();
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void contaminationAndInfectionRemainAfterRealServerAndPhysicsTicks(GameTestHelper h) {
        long now=System.currentTimeMillis();var a=new Ship(h,origin(h).add(0,8,0));
        var water=a.base.above();h.getLevel().setBlock(water,Blocks.WATER.defaultBlockState(),3);a.refresh();
        var trace=trace("air_transmission:5,water_transmission:3");var data=CbcGcBioEnvironment.get(h.getLevel());
        data.seedWater(h.getLevel(),water,trace,now);var expected=data.waterAt(h.getLevel(),water,now);
        data.release(h.getLevel(),a.local(.5,2,.5),trace,now);
        var carrier=a.cow(.5,2,.5);infect(carrier,trace,now);
        h.runAfterDelay(25,()->{
            LivingEntity target=null;
            try {
                long later=System.currentTimeMillis();
                h.assertFalse(a.sub.isRemoved(),"real physical object still exists after physics ticks");
                h.assertTrue(CbcGcTransmission.has(carrier,trace.strain(),later),"Sable's real entity kicking/ticking cannot clear infection");
                h.assertTrue(data.waterAt(h.getLevel(),water,later).equals(expected),"real block/physics ticks retain stored water trace and exact deadline");
                target=cowAt(h.getLevel(),a.global(.5,1.1,.5));
                data.exposeAir(h.getLevel(),target,CbcGcTransmission.clock(target),later);
                h.assertTrue(dose(target,trace),"anchored bioaerosol remains queryable at current physical pose after actual ticks");
            } finally {if(target!=null)target.discard();a.close();}
            h.succeed();
        });
    }
    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=80)
    public static void aeronauticsBlocksShareSableWorldAndEntityInfectionSurvivesSerialization(GameTestHelper h) {
        h.assertTrue(net.neoforged.fml.ModList.get().isLoaded("aeronautics"),"actual installed Aeronautics must be loaded, not mocked");
        long now=System.currentTimeMillis();
        try(var a=new Ship(h,origin(h))) {
            var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("aeronautics:white_envelope"));
            h.assertTrue(block!=Blocks.AIR,"real Aeronautics envelope block registered");h.getLevel().setBlock(a.base,block.defaultBlockState(),3);a.refresh();
            var entity=a.cow(.5,1,.5);var trace=trace("air_transmission:5");infect(entity,trace,now);
            var saved=entity.saveWithoutId(new CompoundTag());var copy=EntityType.COW.create(h.getLevel());copy.load(saved);
            h.assertTrue(CbcGcInfections.list(copy,now).stream().map(CbcGcInfection::save).toList().equals(CbcGcInfections.list(entity,now).stream().map(CbcGcInfection::save).toList()),"real entity NBT preserves infection, age, online timer and strain while aboard");
            a.move(20,0,0,Math.PI/3);h.assertTrue(CbcGcTransmission.has(copy,trace.strain(),now),"moving Aeronautics object does not alter saved strain");copy.discard();
        }
        h.succeed();
    }
}
