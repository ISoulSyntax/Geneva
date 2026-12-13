package net.mcreator.cbcgc.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.block.entity.CbcGcUvLampBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.minecraft.world.entity.MobSpawnType;
import java.util.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcUvLampGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void createArmRefillsOnlySpentLampAndDoesNotConsumeOnSimulation(GameTestHelper h) {
        var level=h.getLevel();
        var lamp=lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,0);
        var point=ArmInteractionPoint.create(level,lamp.getBlockPos(),lamp.getBlockState());
        var tubes=new ItemStack(AllItems.ELECTRON_TUBE.get(),3);
        h.assertTrue(point!=null && point.isValid() && point.getSlotCount(null)==0,"lamp is a deposit-only Create target");
        h.assertTrue(!point.insert(null,new ItemStack(Items.STONE),false).isEmpty(),"wrong item not consumed");
        h.assertTrue(point.insert(null,tubes,true).getCount()==2 && !lamp.active(System.currentTimeMillis())
                && tubes.getCount()==3,"simulation reports exact capacity without charging");
        var rest=point.insert(null,tubes,false);
        h.assertTrue(rest.getCount()==2 && lamp.active(System.currentTimeMillis()),"one tube charges lamp");
        h.assertTrue(point.isValid() && point.insert(null,rest,true).getCount()==2
                && point.insert(null,rest,false).getCount()==2,"active lamp still selected but no double charge");
        lamp.refreshCharge(System.currentTimeMillis()+CbcGcUvLampBlockEntity.CHARGE_MILLIS+1);
        h.assertTrue(point.insert(null,rest,false).getCount()==1 && lamp.active(System.currentTimeMillis()),"same arm can recharge");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=120)
    public static void createArmTransfersOneTubeFromDepotPerChargeAfterLoadingTargets(GameTestHelper h) {
        var level=h.getLevel();
        var pos=new BlockPos(3,2,3);
        h.setBlock(pos,AllBlocks.MECHANICAL_ARM.getDefaultState());
        var arm=(ArmBlockEntity)level.getBlockEntity(h.absolutePos(pos));
        var source=depot(h,pos.west(2),new ItemStack(AllItems.ELECTRON_TUBE.get(),3));
        var lamp=lamp(h,pos.east(2).above(2),AttachFace.CEILING,Direction.NORTH,0);
        var take=ArmInteractionPoint.create(level,source.getBlockPos(),source.getBlockState());
        take.cycleMode();
        var deposit=ArmInteractionPoint.create(level,lamp.getBlockPos(),lamp.getBlockState());
        var points=new net.minecraft.nbt.ListTag();
        points.add(take.serialize(arm.getBlockPos()));
        points.add(deposit.serialize(arm.getBlockPos()));
        var tag=arm.saveWithoutMetadata(level.registryAccess());
        tag.put("InteractionPoints",points);
        arm.loadWithComponents(tag,level.registryAccess());
        var gear=pos.north();
        h.setBlock(gear,AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        h.setBlock(gear.below(),AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.UP));
        ((CreativeMotorBlockEntity)level.getBlockEntity(h.absolutePos(gear.below()))).generatedSpeed.setValue(256);
        for(int remaining:new int[]{2,1})h.runAfterDelay(remaining==2?50:100,()->{
            h.assertTrue(arm.getSpeed()!=0,"arm connected to motor");
            h.assertTrue(lamp.active(System.currentTimeMillis()),"lamp must charge from depot: "+arm.saveWithoutMetadata(level.registryAccess()));
            h.assertTrue(source.getHeldItem().getCount()==remaining,"no extra tube picked up while charged");
            if(remaining==2)lamp.refreshCharge(System.currentTimeMillis()+CbcGcUvLampBlockEntity.CHARGE_MILLIS+1);
            else h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void uvSuppressesSpawnsOnlyInDirectActiveField(GameTestHelper h) {
        var level=h.getLevel();
        var lamp=lamp(h,new BlockPos(3,5,3),AttachFace.CEILING,Direction.NORTH,0);
        var mob=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        mob.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3,1,3))));
        java.util.function.Predicate<MobSpawnType> denied=reason->{
            var event=new MobSpawnEvent.PositionCheck(mob,level,reason,null);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
            return event.getResult()==MobSpawnEvent.PositionCheck.Result.FAIL;
        };
        h.assertFalse(denied.test(MobSpawnType.NATURAL),"inactive");
        lamp.charge(System.currentTimeMillis());
        h.assertTrue(denied.test(MobSpawnType.NATURAL) && denied.test(MobSpawnType.SPAWNER),"lit spawn blocked");
        h.assertFalse(denied.test(MobSpawnType.SPAWN_EGG),"manual placement allowed");
        h.setBlock(new BlockPos(3,3,3),Blocks.STONE);
        h.assertFalse(denied.test(MobSpawnType.NATURAL),"solid wall blocks UV");
        lamp(h,new BlockPos(5,1,3),AttachFace.FLOOR,Direction.NORTH,System.currentTimeMillis());
        h.assertTrue(denied.test(MobSpawnType.NATURAL),"floor lamp covers nearby spawn spaces too");
        h.succeed();
    }

    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    public static CbcGcUvLampBlockEntity lamp(GameTestHelper h,BlockPos pos,AttachFace face,Direction facing,long now) {
        var state=CbcGcModBlocks.UV_LAMP.get().defaultBlockState().setValue(CbcGcUvLampBlock.FACE,face).setValue(CbcGcUvLampBlock.FACING,facing);
        h.setBlock(pos.relative(CbcGcUvLampBlock.outward(state).getOpposite()),Blocks.STONE);h.setBlock(pos,state);
        var be=(CbcGcUvLampBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));if(now>0)be.charge(now);return be;
    }
    private static CbcGcBioTrace trace(int uv) { return new CbcGcBioTrace(UUID.randomUUID(),BODY+"object_transmission:1,blood_transmission:1"+(uv>0?",uv_resistance:"+uv:""),Long.MAX_VALUE); }
    private static DepotBlockEntity depot(GameTestHelper h,BlockPos pos,ItemStack item) {
        h.setBlock(pos,AllBlocks.DEPOT.getDefaultState());var depot=(DepotBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));depot.setHeldItem(item);return depot;
    }
    private static ItemStack paper(CbcGcBioTrace trace) { var item=new ItemStack(Items.PAPER,7);item.set(CbcGcModDataComponents.BIO_TRACES,List.of(trace));item.set(DataComponents.CUSTOM_NAME,Component.literal("kept"));return item; }
    private static boolean dirty(ItemStack item) { return !item.getOrDefault(CbcGcModDataComponents.BIO_TRACES,List.of()).isEmpty(); }
    private static boolean hasKey(Component component,String key) {
        return component.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text && text.getKey().equals(key)
                || component.getSiblings().stream().anyMatch(child->hasKey(child,key));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void coloredSurfaceLightUsesRealWallOcclusionIncludingGlass(GameTestHelper h) {
        var source=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,2,2)));
        var point=Vec3.atCenterOf(h.absolutePos(new BlockPos(2,2,5)));
        var outward=new Vec3(0,0,1);var normal=new Vec3(0,0,-1);
        h.assertTrue(net.mcreator.cbcgc.client.CbcGcUvSurfaceLighting.sample(h.getLevel(),source,outward,point,normal)>0,"visible receiving surface is illuminated");
        for(var block:new Block[]{Blocks.STONE,Blocks.GLASS}) {
            h.setBlock(new BlockPos(2,2,3),block);
            h.assertTrue(net.mcreator.cbcgc.client.CbcGcUvSurfaceLighting.sample(h.getLevel(),source,outward,point,normal)==0,"solid collision blocks blue light: "+block);
        }
        h.setBlock(new BlockPos(2,2,3),Blocks.AIR);
        h.assertTrue(net.mcreator.cbcgc.client.CbcGcUvSurfaceLighting.sample(h.getLevel(),source,outward,point,normal)>0,"removing obstacle restores direct light");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void finalMinuteVisualDipsDoNotInterruptChargeAirProtectionOrDepotTreatment(GameTestHelper h) {
        long now=System.currentTimeMillis();var lamp=lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,now-1_745_000);
        var depot=depot(h,new BlockPos(3,1,3),paper(trace(0)));
        long remaining=lamp.remainingMillis(now);h.assertTrue(remaining==55_000,"fixture in final minute");
        boolean dip=false;
        for(int second=0;second<=30;second++) {
            var brightness=net.mcreator.cbcgc.client.CbcGcUvLampVisuals.brightness(lamp.remainingMillis(now+1000L*second),now+1000L*second,lamp.getBlockPos().asLong());
            dip|=brightness<1;
            CbcGcUvLight.process(h.getLevel(),second*20,now+1000L*second);
            h.assertTrue(lamp.active(now+1000L*second) && lamp.getBlockState().getValue(CbcGcUvLampBlock.LIT),"visual dip never switches lamp state");
        }
        // Sample the entire visual period independently of the once-per-second processing cadence.
        for(int t=0;t<4700;t+=10)dip|=net.mcreator.cbcgc.client.CbcGcUvLampVisuals.brightness(remaining,now+t,lamp.getBlockPos().asLong())<1;
        h.assertTrue(dip && !dirty(depot.getHeldItem()),"flickering lamp still completes uninterrupted depot cycle");
        h.assertTrue(lamp.remainingMillis(now)==remaining,"visual animation never spends/refills charge");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void installedOffConsumesOneElectronTubeEvenInCreativeAndCannotRefreshActiveCharge(GameTestHelper h) {
        var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,0);var level=h.getLevel();
        h.assertValueEqual(be.getBlockState().getLightEmission(),0,"new lamp off");h.assertFalse(be.active(System.currentTimeMillis()),"no free charge on placement");
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"uv-charge"));p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.setItemInHand(InteractionHand.MAIN_HAND,AllItems.ELECTRON_TUBE.asStack(2));var hit=new BlockHitResult(Vec3.atCenterOf(be.getBlockPos()),Direction.UP,be.getBlockPos(),false);
        var result=be.getBlockState().useItemOn(p.getMainHandItem(),level,p,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(result.consumesAction() && be.active(System.currentTimeMillis()),"actual item-on-block charge works");h.assertValueEqual(p.getMainHandItem().getCount(),1,"one real tube spent in creative too");
        h.assertValueEqual(be.getBlockState().getLightEmission(),2,"charged lamp emits vanilla light level 2");
        h.assertTrue(be.getBlockState().getValue(CbcGcUvLampBlock.LIT),"charged lamp stays active independently of vanilla light");
        long deadline=be.saveWithoutMetadata(level.registryAccess()).getLong("UvExpiresAt");
        be.getBlockState().useItemOn(p.getMainHandItem(),level,p,InteractionHand.MAIN_HAND,hit);
        h.assertTrue(p.getMainHandItem().getCount()==1 && be.saveWithoutMetadata(level.registryAccess()).getLong("UvExpiresAt")==deadline,"active lamp neither consumes another tube nor resets timer");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=80)
    public static void vanillaLampLightDisappearsAfterExpiryAndDestruction(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(var center:java.util.List.of(new BlockPos(2,2,2),new BlockPos(5,2,5)))
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++)
                h.setBlock(center.offset(x,y,z),x==0 && y==0 && z==0?Blocks.AIR:Blocks.STONE);
        var expired=lamp(h,new BlockPos(2,2,2),AttachFace.FLOOR,Direction.NORTH,now);
        var broken=lamp(h,new BlockPos(5,2,5),AttachFace.FLOOR,Direction.NORTH,now);
        var expiredPos=expired.getBlockPos();var brokenPos=broken.getBlockPos();var level=h.getLevel();
        h.runAfterDelay(8,()->{
            h.assertValueEqual(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,expiredPos),2,"charged lamp propagates light");
            h.assertValueEqual(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,brokenPos),2,"second charged lamp propagates light");
            expired.refreshCharge(now+1_800_000);
            level.removeBlock(brokenPos,false);
            h.runAfterDelay(8,()->{
                h.assertValueEqual(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,expiredPos),0,"expiry removes propagated light");
                h.assertValueEqual(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,brokenPos),0,"breaking removes propagated light");
                h.succeed();
            });
        });
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void realTimeChargeSurvivesSaveAndOfflineExpiryTurnsLightAndEffectOff(GameTestHelper h) {
        long now=System.currentTimeMillis();var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,now);
        var saved=be.saveWithoutMetadata(h.getLevel().registryAccess());h.assertTrue(saved.getLong("UvExpiresAt")==now+1_800_000,"exact thirty real minutes");
        be.loadWithComponents(saved,h.getLevel().registryAccess());h.assertTrue(be.remainingMillis(now+600_000)==1_200_000,"reload does not refill charge");
        be.refreshCharge(now+1_800_000);h.assertFalse(be.active(now+1_800_000),"exact expiry excludes effect");h.assertValueEqual(be.getBlockState().getLightEmission(),0,"expired lamp dark");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void gogglesShowRequirementOrRemainingTimeAndPacketsCarryClockReference(GameTestHelper h) {
        var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,0);var lines=new ArrayList<Component>();be.addToGoggleTooltip(lines,false);
        h.assertTrue(lines.size()==2 && hasKey(lines.get(1),"goggles.cbc_gc.uv_lamp.required"),"off overlay asks for electron tube");
        h.assertTrue(lines.getFirst().getString().startsWith("    "),"standard Create padding leaves space for overlay icon");
        be.charge(System.currentTimeMillis());lines.clear();be.addToGoggleTooltip(lines,false);
        h.assertTrue(hasKey(lines.get(1),"goggles.cbc_gc.uv_lamp.remaining"),"charged overlay displays time, not cleanliness");
        h.assertTrue(CbcGcUvLampBlockEntity.formatRemaining(1_800_000).equals("30:00") && CbcGcUvLampBlockEntity.formatRemaining(1001).equals("00:02"),"rounded-up mm:ss");
        var tag=be.getUpdateTag(h.getLevel().registryAccess());h.assertTrue(tag.contains("UvServerNow") && tag.getLong("UvExpiresAt")>tag.getLong("UvServerNow"),"relative client timer can compensate clock skew");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void everySurfaceAndYawHasThinMatchingShapeAndSupportRequirement(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(4,4,4));
        for(var face:AttachFace.values())for(var facing:Direction.Plane.HORIZONTAL) {
            var state=CbcGcModBlocks.UV_LAMP.get().defaultBlockState().setValue(CbcGcUvLampBlock.FACE,face).setValue(CbcGcUvLampBlock.FACING,facing);
            var normal=CbcGcUvLampBlock.outward(state);var support=pos.relative(normal.getOpposite());h.getLevel().setBlock(support,Blocks.STONE.defaultBlockState(),3);
            h.assertTrue(state.canSurvive(h.getLevel(),pos),"supported on "+face+"/"+facing);
            var shape=state.getShape(h.getLevel(),pos,CollisionContext.empty()).bounds();var axis=normal.getAxis();
            double thickness=axis==Direction.Axis.X?shape.getXsize():axis==Direction.Axis.Y?shape.getYsize():shape.getZsize();
            h.assertTrue(thickness<=.250001 && thickness>=.24999,"shape thickness4/16, not full cube");
            h.getLevel().setBlock(support,Blocks.AIR.defaultBlockState(),3);h.assertFalse(state.canSurvive(h.getLevel(),pos),"requires its mounting face");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void directHemisphereRangeAndSolidOcclusionNotVanillaLightLevelControlUv(GameTestHelper h) {
        long now=System.currentTimeMillis();var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,now);var origin=CbcGcUvLampBlock.emitter(be.getBlockPos(),be.getBlockState());
        h.setBlock(new BlockPos(3,6,3),Blocks.AIR); // Open only this fixture's automatic barrier roof for the six-block ray.
        h.assertTrue(CbcGcUvLight.illuminated(h.getLevel(),origin.add(0,5.9,0),0,now),"front within six blocks");
        h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),origin.add(0,6.1,0),0,now),"outside range");h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),origin.add(0,-.1,0),0,now),"no UV behind the housing");
        h.setBlock(new BlockPos(3,3,3),Blocks.STONE);h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),origin.add(0,4.9,0),20,now),"wall blocks direct radiation even if room still has visible light");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void airDoseHalvedOnlyOnceWithoutChangingRollChanceContactOrDecay(GameTestHelper h) {
        long now=System.currentTimeMillis();lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,now);lamp(h,new BlockPos(4,4,3),AttachFace.CEILING,Direction.NORTH,now);
        var target=h.spawn(net.minecraft.world.entity.EntityType.COW,3,2,3);var trace=new CbcGcBioTrace(UUID.randomUUID(),BODY+"air_transmission:1,contact_transmission:1",Long.MAX_VALUE);
        h.assertTrue(CbcGcUvLight.airMultiplier(target,0,now)==.5,"overlapping lamps do not multiply dose reductions");
        CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,false,0,now,0);
        var state=target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString());h.assertTrue(state.getDouble("dose")==5,"air accrues five instead of ten");
        CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.AIR,1,false,20,now,0);state=target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(trace.strain().toString());
        h.assertTrue(state.getDouble("dose")==9,"one per second decay unchanged");h.assertTrue(CbcGcTransmission.chance(CbcGcTransmission.Route.AIR,1)==.15,"no second chance nerf");
        var contact=new CbcGcBioTrace(UUID.randomUUID(),trace.config(),Long.MAX_VALUE);CbcGcTransmission.dose(target,contact,CbcGcTransmission.Route.CONTACT,1,false,40,now,0);
        h.assertTrue(target.getPersistentData().getCompound(CbcGcTransmission.KEY).getCompound(contact.strain().toString()).getDouble("dose")==10,"contact dose unaffected");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void depotNeedsFullThirtySecondsAndKeepsCountNameAndTransportedItemReference(GameTestHelper h) {
        long now=System.currentTimeMillis();lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,now);var item=paper(trace(0));var depot=depot(h,new BlockPos(3,1,3),item);var held=depot.getHeldItem();
        for(int second=0;second<30;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        h.assertTrue(dirty(depot.getHeldItem()),"not treated at29seconds");CbcGcUvLight.process(h.getLevel(),600,now+30_000);
        h.assertFalse(dirty(depot.getHeldItem()),"one completed cycle removes non-resistant surface contamination");
        h.assertTrue(depot.getHeldItem()==held && held.getCount()==7 && held.getHoverName().equals(Component.literal("kept")),"no replacement of Create transport state or item quantity/name");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void blockingLightRestartsContinuousCycleRatherThanPausingIt(GameTestHelper h) {
        long now=System.currentTimeMillis();lamp(h,new BlockPos(3,5,3),AttachFace.CEILING,Direction.NORTH,now);var depot=depot(h,new BlockPos(3,1,3),paper(trace(0)));
        for(int second=0;second<15;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        h.setBlock(new BlockPos(3,3,3),Blocks.STONE);CbcGcUvLight.process(h.getLevel(),300,now+15_000);h.setBlock(new BlockPos(3,3,3),Blocks.AIR);
        for(int second=16;second<46;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        h.assertTrue(dirty(depot.getHeldItem()),"old fifteen seconds not banked");CbcGcUvLight.process(h.getLevel(),920,now+46_000);h.assertFalse(dirty(depot.getHeldItem()),"new uninterrupted thirty seconds completed");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void swappingIdenticalItemOnDepotRestartsItsCycle(GameTestHelper h) {
        long now=System.currentTimeMillis();lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,now);var depot=depot(h,new BlockPos(3,1,3),paper(trace(0)));
        for(int second=0;second<20;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        depot.setHeldItem(depot.getHeldItem().copy());for(int second=20;second<50;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        h.assertTrue(dirty(depot.getHeldItem()),"same components cannot inherit time of a removed item");CbcGcUvLight.process(h.getLevel(),1000,now+50_000);h.assertFalse(dirty(depot.getHeldItem()),"replacement gets its own full cycle");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void uvSurvivalLevelsExactAndChemicalResistanceDoesNotReplaceUvResistance(GameTestHelper h) {
        long now=System.currentTimeMillis();
        for(int level=0;level<=5;level++) {
            var trace=trace(level);var a=paper(trace);CbcGcUvDisinfection.treat(a,now,()->0);
            h.assertTrue(dirty(a)==(level>0),"zero resistance always removed; positive resistance can survive");
            double boundary=level*.05;var b=paper(trace);CbcGcUvDisinfection.treat(b,now,()->boundary);h.assertFalse(dirty(b),"at exact boundary removed");
        }
        var chemical=new CbcGcBioTrace(UUID.randomUUID(),BODY+"antiseptic_resistance:5",Long.MAX_VALUE);var item=paper(chemical);CbcGcUvDisinfection.treat(item,now,()->0);h.assertFalse(dirty(item),"chemical resistance is not UV protection");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void emptyEquipmentResiduesAreTreatedButSealedBiologicalContentsStayIntact(GameTestHelper h) {
        long now=System.currentTimeMillis();var trace=trace(0);
        for(boolean tube:new boolean[]{false,true}) {
            var item=new ItemStack(tube?CbcGcModItems.TEST_TUBE.get():CbcGcModItems.SYRINGE.get());var key=tube?CbcGcModDataComponents.TUBE_RESIDUE:CbcGcModDataComponents.DIRTY_NEEDLE;
            item.set(key,List.of(trace));CbcGcUvDisinfection.treat(item,now,()->0);h.assertTrue(item.getOrDefault(key,List.of()).isEmpty(),"empty equipment cleaned");
            item.set(key,List.of(trace));item.set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("cow"),UUID.randomUUID(),"donor",0xA03030,1));
            var before=item.copy();CbcGcUvDisinfection.treat(item,now,()->0);h.assertTrue(ItemStack.isSameItemSameComponents(item,before),"no curing/sterilizing sealed specimens");
        }h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void overlappingLampsDoNotAccelerateDepotCyclesAndRepeatedTreatmentNeedsAnotherFullCycle(GameTestHelper h) {
        long now=System.currentTimeMillis();lamp(h,new BlockPos(3,4,3),AttachFace.CEILING,Direction.NORTH,now);lamp(h,new BlockPos(4,4,3),AttachFace.CEILING,Direction.NORTH,now);var depot=depot(h,new BlockPos(3,1,3),paper(trace(0)));
        for(int second=0;second<30;second++)CbcGcUvLight.process(h.getLevel(),second*20,now+second*1000L);
        h.assertTrue(dirty(depot.getHeldItem()),"two lamps still require thirty seconds");CbcGcUvLight.process(h.getLevel(),600,now+30_000);h.assertFalse(dirty(depot.getHeldItem()),"cycle completed once");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void unloadedAndRemovedLampsLeaveNoFieldAndQueriesNeverLoadFarChunks(GameTestHelper h) {
        long now=System.currentTimeMillis();var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,now);var point=CbcGcUvLampBlock.emitter(be.getBlockPos(),be.getBlockState()).add(0,1,0);
        h.assertTrue(CbcGcUvLight.illuminated(h.getLevel(),point,0,now),"initially active");be.onChunkUnloaded();h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),point,20,now),"unload unregisters");
        be.onLoad();h.assertTrue(CbcGcUvLight.illuminated(h.getLevel(),point,40,now),"reload registers remaining charge");h.getLevel().removeBlock(be.getBlockPos(),false);h.assertFalse(CbcGcUvLight.illuminated(h.getLevel(),point,60,now),"broken lamp no phantom field");
        var far=new BlockPos(20_000_000,60,20_000_000);h.assertFalse(h.getLevel().hasChunkAt(far),"far chunk starts unloaded");CbcGcUvLight.illuminated(h.getLevel(),Vec3.atCenterOf(far),80,now);h.assertFalse(h.getLevel().hasChunkAt(far),"query never force-loads");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void newRecipeLootAndPickaxeTagAreRegisteredWithoutPreservingFreeChargeInDrops(GameTestHelper h) {
        long now=System.currentTimeMillis();var be=lamp(h,new BlockPos(3,1,3),AttachFace.FLOOR,Direction.NORTH,now);
        h.assertTrue(h.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cbc_gc","uv_lamp")).orElseThrow().value().getResultItem(h.getLevel().registryAccess()).is(CbcGcModItems.UV_LAMP),"housing recipe registered");
        h.assertTrue(be.getBlockState().is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),"pickaxe tag added");
        var drops=Block.getDrops(be.getBlockState(),h.getLevel(),be.getBlockPos(),be);h.assertTrue(drops.size()==1 && drops.getFirst().is(CbcGcModItems.UV_LAMP) && !drops.getFirst().has(DataComponents.BLOCK_ENTITY_DATA),"charged lamp drops plain uncharged block item");h.succeed();
    }
}
