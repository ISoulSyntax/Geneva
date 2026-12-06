package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.mcreator.cbcgc.network.CbcGcBreathingInputPayload;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcAdvancedSymptomGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"advanced-symptom"));
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        return player;
    }
    private static void near(GameTestHelper h,double actual,double expected,String message) {
        h.assertTrue(Math.abs(actual-expected)<.001,message+" actual="+actual+" expected="+expected);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void muscleWeaknessHasAllThreeLevelTwoEffectsAtEveryLevel(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var target=h.spawn(EntityType.COW,2,2,2);
            h.assertTrue(CbcGcSymptomDebug.apply(target,"muscle_weakness",level),"complete muscle weakness applies");
            for(var effect:java.util.List.of(MobEffects.WEAKNESS,MobEffects.MOVEMENT_SLOWDOWN,MobEffects.DIG_SLOWDOWN)) {
                var instance=target.getEffect(effect);
                h.assertTrue(instance!=null && instance.getAmplifier()==1 && instance.getDuration()==(15+5*level)*20,
                        "all three effects are II and last 20/25/30/35/40 seconds");
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void exhaustionHasTenArmorBypassingHitsButPreservesGoldHeartsAndResistance(GameTestHelper h) {
        double[] totals={5,10,10,15,20};
        for(int level=1;level<=5;level++) for(boolean resist:new boolean[]{false,true}) {
            var target=h.spawn(EntityType.COW,2,2,2);
            target.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.NETHERITE_CHESTPLATE));
            target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,2000,19)); target.setAbsorptionAmount(80);
            if(resist) target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,2000,0));
            h.assertTrue(CbcGcCriticalExhaustion.start(target,level),"exhaustion starts");
            h.assertFalse(CbcGcCriticalExhaustion.start(target,level),"repeated attack cannot stack/reset hits");
            for(int tick=1;tick<=100;tick++) {
                CbcGcCriticalExhaustion.tick(target);
                near(h,target.getAbsorptionAmount(),80-(tick/10)*CbcGcCriticalExhaustion.damage(level)*(resist?.8:1),"exact half-second damage schedule");
            }
            near(h,target.getAbsorptionAmount(),80-totals[level-1]*(resist?.8:1),"total damage scale before absorption");
            near(h,target.getHealth(),target.getMaxHealth(),"gold hearts absorb exhaustion before normal hearts");
            h.assertFalse(CbcGcCriticalExhaustion.active(target),"attack ends after five seconds");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breathingRoundUsesApprovedZonesAndRejectsSpamAndStalePasses(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            near(h,CbcGcBreathing.zone(level),new double[]{.32,.28,.24,.20,.16}[level-1],"green zone reduced by twenty percent");
            near(h,((66-6*level)/1.21)/CbcGcBreathing.period(level),1.5,"runner is exactly fifty percent faster than the previous 1.21 speed");
            var round=new CbcGcBreathing.Round(1,level);
            h.assertFalse(round.press(1),"stale or future pass cannot resolve current pass");
            for(int success=0;success<CbcGcBreathing.required(level);success++) {
                while(!round.inZone()) h.assertFalse(round.advance(),"runner reaches green zone without a miss");
                int cycle=round.cycle,phase=round.tick;
                h.assertFalse(round.press(cycle),"press in green zone is not damage");
                h.assertValueEqual(round.tick,phase,"space never resets runner position");
                h.assertValueEqual(round.cycle,cycle,"space never skips a pass or reverses direction");
                h.assertValueEqual(round.successes,success+1,"successes accumulate");
                round.press(cycle);
                h.assertValueEqual(round.successes,success+1,"duplicate/stale pass cannot add success");
                if(!round.done()) while(round.cycle==cycle)
                    h.assertFalse(round.advance(),"successful pass continues to the opposite edge without damage");
            }
            h.assertTrue(round.done(),"requires 4/6/8/10/12 successes");
            var miss=new CbcGcBreathing.Round(2,level);
            h.assertTrue(miss.press(0),"early press outside zone causes one miss");
            miss.press(0); h.assertValueEqual(miss.misses,1,"replayed packet does not deal repeated damage");
            miss.paused=true;
            for(int tick=0;tick<100;tick++) miss.advance();
            h.assertValueEqual(miss.elapsed,0,"GUI/stun pause does not advance or punish the player");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breathingBouncesContinuouslyAndMissesOnlyOnceInEitherDirection(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var round=new CbcGcBreathing.Round(100,level);
            int damage=0;
            for(int pass=0;pass<4;pass++) {
                double previous=CbcGcBreathing.position(level,round.cycle,round.tick);
                int hits=0;
                while(round.cycle==pass) {
                    int oldCycle=round.cycle;
                    if(round.advance()) { hits++; damage++; }
                    double position=CbcGcBreathing.position(level,round.cycle,round.tick);
                    h.assertTrue(position>=0 && position<=1,"runner always remains inside the bar");
                    h.assertTrue(Math.abs(position-previous)<=CbcGcBreathing.STEP_UNITS/(double)CbcGcBreathing.passUnits(level)+.000001,"bounce cannot teleport runner");
                    if(round.cycle==oldCycle)
                        h.assertTrue((pass&1)==0?position>previous:position<previous,"direction alternates after hitting an edge");
                    previous=position;
                }
                h.assertValueEqual(hits,1,"missing green zone causes exactly one hit for each directional pass");
            }
            h.assertValueEqual(round.misses,damage,"each missed crossing is recorded once");
            near(h,CbcGcBreathing.position(level,0,CbcGcBreathing.passUnits(level)),1,"right edge is reached exactly");
            near(h,CbcGcBreathing.position(level,1,CbcGcBreathing.passUnits(level)),0,"left edge is reached exactly");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breathingServerValidatesSessionPauseAndActualTiming(GameTestHelper h) {
        var player=player(h);
        player.setSprinting(true);
        h.assertTrue(CbcGcBreathing.start(player,3),"starts full minigame");
        h.assertFalse(player.isSprinting(),"starting breathing stops an existing sprint immediately");
        h.assertFalse(CbcGcBreathing.start(player,5),"repeat cannot replace active session");
        var round=CbcGcBreathing.round(player);
        CbcGcBreathing.input(player,new CbcGcBreathingInputPayload(round.session+1,0,0));
        h.assertValueEqual(round.successes,0,"forged session ignored");
        CbcGcBreathing.input(player,new CbcGcBreathingInputPayload(round.session,0,1));
        player.setSprinting(true);
        CbcGcBreathing.tick(player); h.assertValueEqual(round.tick,0,"server honors UI pause");
        h.assertFalse(player.isSprinting(),"sprint stays blocked for the whole session, including GUI pause");
        CbcGcBreathing.input(player,new CbcGcBreathingInputPayload(round.session,0,2));
        while(!round.inZone()) CbcGcBreathing.tick(player);
        CbcGcBreathing.input(player,new CbcGcBreathingInputPayload(round.session,round.cycle,0));
        h.assertValueEqual(round.successes,1,"server awards success only in its own green zone");
        CbcGcBreathing.stop(player);
        h.assertFalse(CbcGcBreathing.active(player),"stop restores jumping");
        player.setSprinting(true); CbcGcBreathing.tick(player);
        h.assertTrue(player.isSprinting(),"normal sprint is restored after the session ends");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breathingOutOfZoneInputCountsImmediatelyButNeverTwicePerPass(GameTestHelper h) {
        for(int level=1;level<=5;level++) for(int cycle=0;cycle<2;cycle++) {
            for(int phase:new int[]{0,1,CbcGcBreathing.passUnits(level)-1}) {
                var round=new CbcGcBreathing.Round(101,level); round.cycle=cycle; round.tick=phase;
                h.assertTrue(round.press(cycle),"out-of-zone input counts at either edge, including first tick and reverse pass");
                for(int spam=0;spam<100;spam++) h.assertFalse(round.press(cycle),"duplicate input never deals more damage");
                h.assertValueEqual(round.misses,1,"exactly one failed result per pass");
                h.assertValueEqual(round.tick,phase,"failed input does not reset or teleport the runner");
                int missed=0;
                while(round.cycle==cycle) if(round.advance()) missed++;
                h.assertValueEqual(missed,0,"already failed pass cannot also cause automatic damage");
            }
            var late=new CbcGcBreathing.Round(102,level); late.cycle=cycle;
            while(!late.resolved) late.advance();
            h.assertFalse(late.press(cycle),"late input after automatic miss cannot duplicate the penalty");
            h.assertValueEqual(late.misses,1,"late press retains the existing miss");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organFailurePoolMatchesEveryApprovedSeverityAndNeverRecurses(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var pool=CbcGcOrganFailure.pool(level);
            h.assertFalse(pool.isEmpty(),"each organ level has a complete eligible pool");
            for(String id:pool) {
                h.assertFalse(java.util.Set.of("cough","organ_failure","vomiting","convulsions","unconsciousness").contains(id),"no recursion/cough/incomplete animations");
                var severity=CbcGcSymptomModules.find(id).severity();
                h.assertTrue(switch(level) {
                    case 1,2 -> severity==CbcGcSymptomModules.Severity.LIGHT;
                    case 3 -> severity!=CbcGcSymptomModules.Severity.HEAVY;
                    case 4 -> severity==CbcGcSymptomModules.Severity.MEDIUM;
                    default -> severity!=CbcGcSymptomModules.Severity.LIGHT;
                },"pool follows approved severity by organ level");
                h.assertTrue(CbcGcOrganFailure.duration(id,level)>0,"child has complete natural lifetime");
            }
            var target=player(h);
            h.assertTrue(CbcGcOrganFailure.start(target,level),"organ attack applies its full child");
            h.assertTrue(target.hasEffect(CbcGcModMobEffects.ORGAN_FAILURE),"organ failure has its own visible icon");
            for(var effect:target.getActiveEffects()) if(!effect.is(CbcGcModMobEffects.ORGAN_FAILURE))
                h.assertFalse(effect.showIcon(),"invoked debuffs do not display child HUD icons");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void neurologicalSwapsPreserveAllStacksAndOnlyDropWholeHotbarStacks(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var target=player(h); var inventory=target.getInventory();
            inventory.setItem(36,new ItemStack(Items.DIAMOND_BOOTS)); inventory.setItem(39,new ItemStack(Items.DIAMOND_HELMET));
            inventory.setItem(40,new ItemStack(Items.GOLD_INGOT,17));
            for(int slot=0;slot<36;slot++) inventory.setItem(slot,new ItemStack(Items.COPPER_INGOT,slot+1));
            int expected=0;
            for(int slot=0;slot<9;slot++) expected+=slot+1;
            int before=0; for(int slot=0;slot<inventory.getContainerSize();slot++) before+=inventory.getItem(slot).getCount();
            h.assertTrue(CbcGcNeurologicalSymptoms.start(target,level),"neuro starts complete attack");
            int afterDrop=0,emptyHotbar=0;
            for(int slot=0;slot<inventory.getContainerSize();slot++) afterDrop+=inventory.getItem(slot).getCount();
            for(int slot=0;slot<9;slot++) if(inventory.getItem(slot).isEmpty()) emptyHotbar++;
            h.assertValueEqual(emptyHotbar,level+1,"drops 2/3/4/5/6 whole occupied hotbar stacks");
            h.assertTrue(before-afterDrop>=1 && before-afterDrop<=expected,"only hotbar contents were removed from inventory");
            for(int tick=0;tick<CbcGcNeurologicalSymptoms.shakeTicks(level);tick++) CbcGcNeurologicalSymptoms.tick(target);
            int after=0; for(int slot=0;slot<inventory.getContainerSize();slot++) {
                after+=inventory.getItem(slot).getCount();
                h.assertTrue(CbcGcNeurologicalSymptoms.fits(target,slot,inventory.getItem(slot)),"armor slots never receive invalid items");
            }
            h.assertValueEqual(after,afterDrop,"all twenty exchanges preserve item counts");
            int dropped=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    target.getBoundingBox().inflate(6),item->item.getOwner()==target).stream().mapToInt(item->item.getItem().getCount()).sum();
            h.assertValueEqual(after+dropped,before,"inventory plus actual dropped world entities conserves all items");
            h.assertFalse(CbcGcNeurologicalSymptoms.active(target),"swaps and strong shake end after 3-4 seconds");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void neurologicalCancelledWorldSpawnCannotDeleteOrDuplicateItems(GameTestHelper h) {
        var target=player(h);
        target.getInventory().setItem(0,new ItemStack(Items.DIAMOND,37));
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> protection=event->{
            if(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item && item.getOwner()==target) event.setCanceled(true);
        };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(protection);
        try { CbcGcNeurologicalSymptoms.dropHotbar(target,6); }
        finally { bus.unregister(protection); }
        h.assertValueEqual(target.getInventory().getItem(0).getCount(),37,"cancelled world spawn leaves full original stack intact");
        h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,target.getBoundingBox().inflate(6),item->item.getOwner()==target).isEmpty(),
                "no duplicate spawned entity survives cancellation");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void breathingMissesOncePerPassAndTerminatesAtFailureLimit(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var round=new CbcGcBreathing.Round(10,level);
            int hits=0;
            while(!round.done()) if(round.advance()) hits++;
            h.assertValueEqual(hits,12,"unattended game applies exactly twelve misses, not per-tick damage");
            h.assertValueEqual(round.successes,0,"misses cannot create successes");
            h.assertFalse(round.advance(),"finished session never deals another hit");
            near(h,CbcGcBreathing.damage(level),level<=2?1:level<=4?2:3,"approved hearts converted to health points");
        }
        var state=new net.mcreator.cbcgc.network.CbcGcBreathingStatePayload(123,5,9,18,11,3);
        var input=new CbcGcBreathingInputPayload(123,9,0);
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            net.mcreator.cbcgc.network.CbcGcBreathingStatePayload.STREAM_CODEC.encode(buffer,state);
            h.assertTrue(net.mcreator.cbcgc.network.CbcGcBreathingStatePayload.STREAM_CODEC.decode(buffer).equals(state),"state packet preserves all timing/session fields");
            CbcGcBreathingInputPayload.STREAM_CODEC.encode(buffer,input);
            h.assertTrue(CbcGcBreathingInputPayload.STREAM_CODEC.decode(buffer).equals(input),"input packet does not include trusted success/damage values");
        } finally { buffer.release(); }
        h.succeed();
    }
    private CbcGcAdvancedSymptomGameTests() { }
}
