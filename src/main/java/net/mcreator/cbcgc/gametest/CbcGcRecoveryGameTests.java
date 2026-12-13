package net.mcreator.cbcgc.gametest;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.bio.CbcGcOrganRules.System;
import net.mcreator.cbcgc.bio.CbcGcTreatment.Aid;
import net.mcreator.cbcgc.block.*;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcTreatmentItem;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcRecoveryGameTests {
    private static ServerPlayer patient(GameTestHelper h) {
        var player=new FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"recovery"));
        player.setGameMode(GameType.SURVIVAL);
        player.getFoodData().setFoodLevel(14);
        return player;
    }
    private static void advance(ServerPlayer p,int seconds) {
        for(int i=0;i<seconds;i++) {
            CbcGcOrgans.tick(p,List.of(),20);
            CbcGcOrganEffects.apply(p,20,false);
            CbcGcTreatment.second(p);
        }
    }
    private static double load(ServerPlayer p,Aid drug) {
        return p.getPersistentData().getCompound(CbcGcMedicationLoad.KEY).getDouble(drug.id);
    }
    private static CbcGcOrganRules.State organ(ServerPlayer p,System system) {
        return CbcGcOrgans.load(p.getPersistentData().getCompound(CbcGcOrgans.KEY))
                .getOrDefault(system,CbcGcOrganRules.State.HEALTHY);
    }
    private static void injury(ServerPlayer p,System system) {
        p.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(Map.of(system,new CbcGcOrganRules.State(0,.6))));
        CbcGcOrganEffects.apply(p,0,false);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void capsuleBlisterTabletAndInjectionShareOneBurden(GameTestHelper h) {
        var p=patient(h);
        var drug=Aid.TRANEXAMIC;
        for(String suffix:List.of("_capsule","_capsule_blister","_tablet")) {
            var stack=new ItemStack(CbcGcModItems.PHARMACY.get(drug.id+suffix).get());
            p.setItemInHand(InteractionHand.MAIN_HAND,stack);
            stack.getItem().use(p.level(),p,InteractionHand.MAIN_HAND);
            h.assertValueEqual(CbcGcTreatmentItem.remaining(stack),suffix.endsWith("blister")?7:0,"one dose spent");
        }
        CbcGcInjection.TRANEXAMIC.apply(p);
        CbcGcOrgans.tick(p,List.of(),0);
        h.assertTrue(load(p,drug)==4 && organ(p,System.KIDNEYS).healthy(),"no offline catchup");
        advance(p,1);
        h.assertTrue(p.hasEffect(MobEffects.CONFUSION) && p.hasEffect(MobEffects.WEAKNESS),"overdose episodes");
        h.assertTrue(organ(p,System.KIDNEYS).damage()>organ(p,System.LIVER).damage(),"kidney-heavy load");
        var treatment=CbcGcProgressionDebug.capture(p,java.lang.System.currentTimeMillis()).getCompound("Treatment");
        h.assertTrue(treatment.getDouble("KidneyStress")>treatment.getDouble("LiverStress")
                && treatment.getInt("Severity")==2 && treatment.getInt("Pulse")==400
                && treatment.getDouble("Total")==load(p,drug),"inspector reflects actual mixed dose burden");
        var clone=patient(h);
        CbcGcInfections.transferOnClone(p,clone,true,java.lang.System.currentTimeMillis());
        h.assertTrue(load(clone,drug)>3 && load(p,drug)==0 && CbcGcTreatment.active(clone,drug),"no reset on clone");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void medicationBurdenClearsAndDamageRecoversWithoutSleep(GameTestHelper h) {
        var p=patient(h);
        for(int i=0;i<3;i++)CbcGcTreatment.use(p,Aid.PARACETAMOL);
        advance(p,30);
        h.assertTrue(organ(p,System.LIVER).damage()>organ(p,System.KIDNEYS).damage(),"liver-heavy load");
        advance(p,160);
        double damage=organ(p,System.LIVER).damage();
        h.assertTrue(damage>0 && !CbcGcTreatment.active(p,Aid.PARACETAMOL) && load(p,Aid.PARACETAMOL)>0,
                "residual exposure outlasts the therapeutic timer");
        advance(p,360);
        h.assertFalse(p.getPersistentData().contains(CbcGcMedicationLoad.KEY),"pool cleared");
        h.assertTrue(organ(p,System.LIVER).damage()<damage,"repair after excess clears");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void organImpairmentChangesClearanceBleedingAndNaturalRecovery(GameTestHelper h) {
        var liver=patient(h);
        var kidneys=patient(h);
        injury(liver,System.LIVER);
        injury(kidneys,System.KIDNEYS);
        for(var p:List.of(liver,kidneys)) {
            CbcGcTreatment.use(p,Aid.PARACETAMOL);
            CbcGcTreatment.use(p,Aid.LAMIVUDINE);
            advance(p,30);
            CbcGcThinSkin.debugStart(p,3);
        }
        h.assertTrue(load(liver,Aid.PARACETAMOL)>load(kidneys,Aid.PARACETAMOL)
                && load(liver,Aid.LAMIVUDINE)<load(kidneys,Aid.LAMIVUDINE),"organ-specific clearance");
        h.assertTrue(liver.getPersistentData().getLong(CbcGcThinSkin.UNTIL)>kidneys.getPersistentData().getLong(CbcGcThinSkin.UNTIL),
                "longer new bleed");
        h.assertTrue(CbcGcOrganEffects.regeneration(kidneys,1)<CbcGcOrganEffects.regeneration(liver,1),"natural regeneration");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void onlyAppliedDamageTemporarilySlowsRecovery(GameTestHelper h) {
        var p=patient(h);
        injury(p,System.KIDNEYS);
        var source=p.damageSources().generic();
        var damage=new net.neoforged.neoforge.common.damagesource.DamageContainer(source,1);
        CbcGcMedicationLoad.hurt(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(p,damage));
        advance(p,15);
        double after=organ(p,System.KIDNEYS).damage();
        advance(p,15);
        double normal=after-organ(p,System.KIDNEYS).damage();
        h.assertTrue(.6>after && normal>3*(.6-after),"temporary slowdown");
        p.getFoodData().setFoodLevel(20);
        p.setSprinting(true);
        after=organ(p,System.KIDNEYS).damage();
        advance(p,15);
        h.assertTrue(after-organ(p,System.KIDNEYS).damage()>normal,"food helps even while sprinting");
        h.succeed();
    }
    private static ServerPlayer couchPatient(GameTestHelper h) {
        var level=h.getLevel();
        // FakePlayer.startRiding always returns false. Exercise ServerPlayer and the real Create seat.
        var p=new ServerPlayer(level.getServer(),level,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"couch"),
                net.minecraft.server.level.ClientInformation.createDefault());
        p.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        p.setGameMode(GameType.SURVIVAL);
        p.getFoodData().setFoodLevel(14);
        return p;
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void dualCrisisStabilizesOnOneCouchAndSharesOneBag(GameTestHelper h) {
        var p=couchPatient(h);
        var level=h.getLevel();
        var foot=h.absolutePos(new BlockPos(3,2,4));
        var stand=foot.north().above();
        p.setPos(Vec3.atCenterOf(foot.east()));
        var couch=CbcGcModBlocks.MEDICAL_COUCH.get().defaultBlockState();
        level.setBlockAndUpdate(foot,couch);
        couch.getBlock().setPlacedBy(level,foot,couch,p,new ItemStack(CbcGcModItems.MEDICAL_COUCH.get()));
        level.setBlockAndUpdate(stand,CbcGcModBlocks.IV_DRIP.get().defaultBlockState());
        var full=CbcGcOrganEffectRules.preset(4);
        p.getPersistentData().put(CbcGcOrgans.KEY,CbcGcOrgans.save(Map.of(System.LIVER,full,System.KIDNEYS,full)));
        advance(p,2);
        h.assertTrue(CbcGcOrganEffects.regeneration(p,1)==0 && !CbcGcTreatment.use(p,Aid.CARDIAC),"food and wrong kit cannot end crisis");
        var hit=new BlockHitResult(Vec3.atCenterOf(foot),Direction.UP,foot,false);
        couch.useWithoutItem(level,p,hit);
        advance(p,90);
        var snapshot=CbcGcOrganCrises.snapshot(p);
        for(var id:List.of("liver","kidneys")) {
            var row=snapshot.getCompound(id);
            h.assertTrue(row.getBoolean("Resting") && row.getDouble("Progress")==.5 && row.getInt("Elapsed")==40,
                    "halfway, damage clock paused "+id);
        }
        var seat=p.getVehicle();
        p.stopRiding();
        seat.discard();
        advance(p,1);
        h.assertTrue(CbcGcOrganCrises.snapshot(p).getCompound("liver").getDouble("Progress")==.5,"no progress away from couch");
        couch.useWithoutItem(level,p,hit);
        var bag=CbcGcCouchBlock.rest(p).stand();
        h.assertTrue(bag!=null && bag.refill(),"IV connected");
        advance(p,29);
        h.assertTrue(organ(p,System.KIDNEYS).damage()==1 && CbcGcOrganCrises.active(p,System.LIVER),"not stabilized early");
        advance(p,1);
        for(var system:List.of(System.LIVER,System.KIDNEYS)) {
            h.assertTrue(!CbcGcOrganCrises.active(p,system) && organ(p,system).damage()==.95
                    && CbcGcOrganCrises.snapshot(p).getCompound(system.id).getInt("Cooldown")>0,"stabilized with residual injury "+system);
        }
        h.assertTrue(bag.remainingTicks()==90*20 && CbcGcOrganEffects.regeneration(p,1)>0,"one charge per patient, natural healing restored");
        advance(p,1);
        h.assertTrue(organ(p,System.LIVER).damage()<.95,"passive repair resumes");
        p.stopRiding();
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void couchMatchesPatientEyesBoxAndSideRailInEachDirection(GameTestHelper h) {
        var level=h.getLevel();
        var p=couchPatient(h);
        float eye=p.getEyeHeight(),height=p.getBbHeight();
        var foot=h.absolutePos(new BlockPos(4,2,4));
        for(var direction:Direction.Plane.HORIZONTAL) {
            var head=foot.relative(direction);
            var stand=head.above();
            var couch=CbcGcModBlocks.MEDICAL_COUCH.get().defaultBlockState().setValue(CbcGcCouchBlock.FACING,direction);
            level.setBlockAndUpdate(foot,couch);
            couch.getBlock().setPlacedBy(level,foot,couch,p,new ItemStack(CbcGcModItems.MEDICAL_COUCH.get()));
            p.setPos(Vec3.atCenterOf(foot.relative(direction.getClockWise())));
            p.setYRot(direction.getOpposite().toYRot());
            var hit=new BlockHitResult(Vec3.atCenterOf(head),Direction.UP,head,false);
            var item=new ItemStack(CbcGcModItems.IV_DRIP.get());
            var context=new net.minecraft.world.item.context.BlockPlaceContext(p,InteractionHand.MAIN_HAND,item,hit);
            var state=CbcGcModBlocks.IV_DRIP.get().getStateForPlacement(context);
            h.assertTrue(state!=null && state.getValue(CbcGcDripBlock.FACING)==direction,"mount follows pillow "+direction);
            var box=state.getShape(level,stand).bounds();
            var side=Vec3.atLowerCornerOf(direction.getCounterClockWise().getNormal());
            h.assertTrue(box.getCenter().subtract(.5,.5,.5).dot(side)>.3,"side rail "+direction);
            // Simulate a stand from an older world with default north orientation and a partial charge.
            level.setBlockAndUpdate(stand,state.setValue(CbcGcDripBlock.FACING,Direction.NORTH));
            var be=(net.mcreator.cbcgc.block.entity.CbcGcDripBlockEntity)level.getBlockEntity(stand);
            be.refill();
            be.supply(20);
            be.onLoad();
            h.assertTrue(be.remainingTicks()==2380 && level.getBlockState(stand).getValue(CbcGcDripBlock.FACING)==direction,
                    "preserve old charge and align "+direction);
            couch.useWithoutItem(level,p,hit.withPosition(foot));
            h.assertTrue(CbcGcCouchBlock.facing(p)==direction && p.getEyeHeight()<.7 && p.getBbHeight()<.8,
                    "low lying posture "+direction+" eye="+p.getEyeHeight());
            h.assertTrue(p.position().distanceTo(Vec3.atCenterOf(head))<.25,"head on pillow "+direction+" "+p.position());
            h.assertTrue(p.getBoundingBox().contains(Vec3.atCenterOf(foot).add(0,.15,0)),"legs at foot "+direction+" "+p.getBoundingBox());
            var seat=p.getVehicle();
            p.stopRiding();
            h.assertTrue(p.getEyeHeight()==eye && p.getBbHeight()==height && CbcGcCouchBlock.facing(p)==null,"restore after dismount");
            seat.discard();
            level.destroyBlock(foot,false);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=60)
    public static void couchHasOneSeatAndOnlyDrainsDuringOnlineRest(GameTestHelper h) {
        var level=h.getLevel();
        var p=couchPatient(h);
        var foot=h.absolutePos(new BlockPos(3,2,4));
        p.setPos(Vec3.atCenterOf(foot.east()));
        var spawn=p.getRespawnPosition();
        var head=foot.north();
        var stand=head.above();
        var couch=CbcGcModBlocks.MEDICAL_COUCH.get().defaultBlockState();
        level.setBlockAndUpdate(foot,couch);
        couch.getBlock().setPlacedBy(level,foot,couch,p,new ItemStack(CbcGcModItems.MEDICAL_COUCH.get()));
        h.assertTrue(level.getBlockState(head).getValue(CbcGcCouchBlock.HEAD),"pair placed");
        var drip=CbcGcModBlocks.IV_DRIP.get().defaultBlockState();
        h.assertTrue(drip.canSurvive(level,stand) && !drip.canSurvive(level,foot.above()),"head mount only");
        level.setBlockAndUpdate(stand,drip);
        var hit=new BlockHitResult(Vec3.atCenterOf(head),Direction.UP,head,false);
        var result=level.getBlockState(head).useWithoutItem(level,p,hit);
        h.assertTrue(result.consumesAction(),"couch accepts empty hand: "+result+" foot="+level.getBlockState(foot)
                +" overhead="+level.getBlockState(foot.above()));
        h.assertTrue(p.isPassenger(),"player mounted; occupied="+CbcGcCouchBlock.isSeatOccupied(level,foot));
        h.assertTrue(!p.isSleeping() && Objects.equals(spawn,p.getRespawnPosition()),"neither sleep nor spawn change");
        var second=patient(h);
        h.assertFalse(couch.useWithoutItem(level,second,hit.withPosition(foot)).consumesAction(),"one patient");
        injury(p,System.LIVER);
        advance(p,1);
        double rest=.6-organ(p,System.LIVER).damage();
        h.assertTrue(Math.abs(rest-4.0/43200)<1e-8,"ordinary couch recovery");
        var bags=new ItemStack(CbcGcModItems.SALINE_BAG.get(),2);
        p.setItemInHand(InteractionHand.MAIN_HAND,bags);
        for(int i=0;i<2;i++)level.getBlockState(stand).useItemOn(bags,level,p,InteractionHand.MAIN_HAND,hit.withPosition(stand));
        h.assertValueEqual(bags.getCount(),1,"one bag loaded, second refused");
        CbcGcTreatment.use(p,Aid.TRANEXAMIC);
        CbcGcTreatment.use(second,Aid.TRANEXAMIC);
        advance(second,40);
        advance(p,29);
        var before=p.getPersistentData().getCompound(CbcGcMedicationLoad.KEY).copy();
        for(int i=0;i<3;i++) {
            var debug=CbcGcProgressionDebug.capture(p,java.lang.System.currentTimeMillis()).getCompound("Treatment");
            h.assertTrue(debug.getInt("BagTicks")==91*20 && debug.getDouble("Recovery")==10
                    && debug.getString("Care").equals("infusion"),"read-only live IV time and multiplier");
            var row=debug.getList("Drugs",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
            h.assertTrue(row.getInt("Seconds")==91 && row.getDouble("Load")==load(p,Aid.TRANEXAMIC)
                    && row.getDouble("PerMinute")>.5,"oral timer and separate clearance");
        }
        h.assertTrue(before.equals(p.getPersistentData().getCompound(CbcGcMedicationLoad.KEY)),"inspection never clears a dose");
        h.assertTrue(load(p,Aid.TRANEXAMIC)<load(second,Aid.TRANEXAMIC),"faster clearance on the drip");
        h.assertValueEqual(level.getBlockState(stand).getValue(CbcGcDripBlock.FILL),4,"no idle drain");
        var lookup=level.registryAccess();
        var saved=level.getBlockEntity(stand).saveWithFullMetadata(lookup);
        level.setBlockEntity(BlockEntity.loadStatic(stand,level.getBlockState(stand),saved,lookup));
        advance(p,1);
        h.assertValueEqual(level.getBlockState(stand).getValue(CbcGcDripBlock.FILL),3,"partial charge saved");
        h.assertTrue(.6-organ(p,System.LIVER).damage()>61*rest,"extra recovery with drip");
        advance(p,90);
        h.assertValueEqual(level.getBlockState(stand).getValue(CbcGcDripBlock.FILL),0,"empty after two minutes");
        level.destroyBlock(head,false);
        h.assertTrue(level.isEmptyBlock(foot) && level.isEmptyBlock(stand),"both seat and drip unlinked");
        h.assertTrue(CbcGcCouchBlock.care(p,20)==CbcGcCouchBlock.Care.NORMAL,"no lingering bonus");
        p.stopRiding();
        h.assertTrue(p.getBbHeight()>1.5 && p.getEyeHeight()>1.5,"normal dimensions after breaking couch");
        h.succeed();
    }
}
