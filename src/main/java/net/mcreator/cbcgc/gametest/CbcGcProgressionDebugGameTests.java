package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcProgressionDebugGameTests {
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private static CbcGcInfection infection() {
        return CbcGcInfection.create(UUID.randomUUID(),CbcGcPathogenBlueprint.parse(
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=cough:5,dormancy:1,cyclic_activity:1,latency:1").orElseThrow(),System.currentTimeMillis());
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorPhaseRemainingUsesExactOnlineBoundaries(GameTestHelper h) {
        var state=infection();long global=state.incubationMillis()+state.latencyMillis();
        h.assertTrue(CbcGcProgressionDebug.phaseRemaining(state)==state.incubationMillis(),"incubation countdown");
        var latency=state.debugElapse(state.incubationMillis());
        h.assertTrue(CbcGcProgressionDebug.phaseRemaining(latency)==state.latencyMillis(),"latency countdown");
        var rest=state.debugElapse(global+HOUR);
        h.assertTrue(CbcGcProgressionDebug.phaseRemaining(rest)==HOUR,"initial rest remaining");
        var awake=state.debugElapse(global+2*HOUR);
        h.assertTrue(CbcGcProgressionDebug.phaseRemaining(awake)==30*MINUTE,"active cycle boundary");
        var cyclic=awake.debugElapse(30*MINUTE+123);
        h.assertTrue(cyclic.resting() && CbcGcProgressionDebug.phaseRemaining(cyclic)==30*MINUTE-123,"cyclic rest remaining");
        var noCycle=CbcGcInfection.create(UUID.randomUUID(),CbcGcPathogenBlueprint.parse(
                "chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=cough:1").orElseThrow(),System.currentTimeMillis());
        h.assertTrue(CbcGcProgressionDebug.phaseRemaining(noCycle.debugElapse(HOUR))==-1,"no invented automatic cure countdown");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorCapturesActualRestWithoutAdvancingOrClearingInfection(GameTestHelper h) {
        var target=h.spawn(EntityType.COW,2,2,2);var state=infection();
        state=state.debugElapse(state.incubationMillis()+state.latencyMillis()+2*HOUR+30*MINUTE);
        var stored=new ListTag();stored.add(state.save());target.getPersistentData().put(CbcGcInfections.KEY,stored);
        var before=target.getPersistentData().get(CbcGcInfections.KEY).copy();
        var snapshot=CbcGcProgressionDebug.capture(target,System.currentTimeMillis()+100*HOUR);
        var row=snapshot.getList("Infections",Tag.TAG_COMPOUND).getCompound(0);
        h.assertTrue(row.getString("Phase").equals("dormant") && row.getDouble("ImmuneRate")==.5,"actual dormant phase with half immune rate");
        h.assertTrue(row.getLong("OnlineAgeMillis")==state.onlineAgeMillis(),"wall-clock observation cannot age infection");
        h.assertValueEqual(row.getInt("MolecularUnits"),state.molecularUnits(),"actual current burden");
        h.assertTrue(target.getPersistentData().get(CbcGcInfections.KEY).equals(before),"view cannot skip or modify progression");
        h.assertTrue(row.getIntArray("Code").length==0,"legacy unknown strain code never fabricated");
        var symptom=row.getList("Symptoms",Tag.TAG_COMPOUND).getCompound(0);
        h.assertTrue(symptom.getInt("Level")==0 && symptom.getDouble("Frequency")==0,"rest masks attacks in actual snapshot");
        h.assertTrue(symptom.getInt("StoredLevel")>=0 && symptom.getInt("Maximum")==5,"stored/original levels remain distinct");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorSeparatesImmuneClearanceFromResidualSymptoms(GameTestHelper h) {
        var code=List.of(0,1,2,3,4);
        var course=infection();
        var stored=course.debugElapse(course.incubationMillis()+course.latencyMillis()+2*HOUR).save();
        stored.putDouble("Clearance",.99999);
        var active=CbcGcInfection.load(stored).orElseThrow();
        var rising=CbcGcProgressionDebug.infectionSnapshot(active,1,code,code);
        var falling=CbcGcProgressionDebug.infectionSnapshot(active,0,code,code);
        h.assertTrue(rising.getString("ClearanceTrend").equals("rising") && rising.getDouble("LearningRate")>0
                && falling.getString("ClearanceTrend").equals("falling"),"direction depends on current immunity");
        var recovered=active.advance(System.currentTimeMillis(),20,1).state();
        var snapshot=CbcGcProgressionDebug.infectionSnapshot(recovered,1,code,code);
        h.assertTrue(recovered.cleared() && snapshot.getString("ClearanceTrend").equals("complete")
                && snapshot.getLong("PhaseRemaining")>0 && snapshot.getDouble("LearningRate")==0,
                "residual recovery is not a new immune exposure");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorRequiresPermissionHeldToolAndNearbyTarget(GameTestHelper h) {
        var viewer=FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"course-viewer"));
        var target=h.spawn(EntityType.COW,2,2,2);viewer.setPos(target.getX(),target.getY(),target.getZ());
        viewer.setGameMode(GameType.CREATIVE);
        h.assertFalse(CbcGcProgressionDebug.allowed(viewer,target),"creative without tool cannot read");
        viewer.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.PROGRESSION_DEBUG.get()));
        h.assertTrue(CbcGcProgressionDebug.allowed(viewer,target),"creative tool can inspect nearby host");
        target.setPos(target.getX()+100,target.getY(),target.getZ());
        h.assertFalse(CbcGcProgressionDebug.allowed(viewer,target),"no remote target disclosure");
        h.assertTrue(CbcGcProgressionDebug.allowed(viewer,viewer),"self inspection");
        viewer.setGameMode(GameType.SPECTATOR);
        h.assertFalse(CbcGcProgressionDebug.allowed(viewer,viewer),"spectators cannot inspect");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorPacketRoundTripKeepsFullIdsAndQuantities(GameTestHelper h) {
        var state=infection();var data=CbcGcProgressionDebug.infectionSnapshot(state,.42,List.of(0,1,2,3,4),List.of(0,5,6,7,8));
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            var original=new CbcGcProgressionDebugSnapshot(true,data);
            CbcGcProgressionDebugSnapshot.STREAM_CODEC.encode(buffer,original);
            var decoded=CbcGcProgressionDebugSnapshot.STREAM_CODEC.decode(buffer);
            h.assertTrue(decoded.open() && decoded.data().equals(data),"snapshot packet exact roundtrip");
            h.assertTrue(decoded.data().getUUID("Strain").equals(state.strainId()),"full strain id preserved");
            h.assertTrue(decoded.data().getDouble("Protection")==.42,"weighted protection not rounded");
            CbcGcProgressionDebugRequest.STREAM_CODEC.encode(buffer,new CbcGcProgressionDebugRequest(57));
            h.assertValueEqual(CbcGcProgressionDebugRequest.STREAM_CODEC.decode(buffer).targetId(),57,"refresh target roundtrip");
        }finally{buffer.release();}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectorPlayerMemoryIsSnapshotNotLearningTick(GameTestHelper h) {
        var viewer=FakePlayerFactory.get(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"course-memory"));
        var store=CbcGcImmuneData.get(h.getLevel());var memory=store.acquired(viewer.getUUID());
        var before=memory.save();var snapshot=CbcGcProgressionDebug.capture(viewer,System.currentTimeMillis());
        h.assertTrue(snapshot.getBoolean("PlayerImmunity") && snapshot.getIntArray("Innate").length==5,"actual player immune profile");
        h.assertTrue(snapshot.getCompound("Memory").equals(before) && memory.save().equals(before),"inspection does not acquire or decay pairs");
        h.assertTrue(snapshot.getList("Infections",Tag.TAG_COMPOUND).isEmpty(),"empty host stays empty");
        h.succeed();
    }
    private CbcGcProgressionDebugGameTests() {}
}
