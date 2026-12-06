package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.network.CbcGcAnimatedSymptomPayload;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcAnimatedSymptomGameTests {
    private static ServerPlayer player(GameTestHelper h) {
        var p=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"animated-symptom"));
        var pos=h.absolutePos(new net.minecraft.core.BlockPos(2,3,2)); p.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5); return p;
    }
    private static void near(GameTestHelper h,double actual,double expected,String message) {
        h.assertTrue(Math.abs(actual-expected)<.00001,message+": "+actual+" vs "+expected);
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void allAnimatedLevelsStartTogetherAndExpireWithoutReplayOrPartialEffects(GameTestHelper h) {
        for(String id:CbcGcAnimatedSymptoms.IDS) for(int level=1;level<=5;level++) {
            var p=player(h); h.assertTrue(CbcGcSymptomDebug.apply(p,id,level),"all three animations fully enabled at I-V");
            var a=CbcGcAnimatedSymptoms.attack(p,id);
            int expected=switch(id){case "vomiting"->(level+2)*20; case "convulsions"->(level+1)*20; default->level*100;};
            h.assertValueEqual(a.remaining,expected,"approved exact duration");
            h.assertFalse(CbcGcSymptomDebug.apply(p,id,level),"repeated start cannot reset timers or repeat hotbar drops");
            h.assertTrue(CbcGcControlSymptoms.actionsBlocked(p)!=id.equals("convulsions"),"only vomiting/unconsciousness lock gameplay");
            if(id.equals("vomiting")) {
                var hunger=p.getEffect(MobEffects.HUNGER);
                h.assertTrue(hunger!=null && hunger.getDuration()==expected && hunger.getAmplifier()==(level>=4?1:0),"vomit Hunger matches animation duration/level");
                h.assertTrue(p.hasEffect(MobEffects.WEAKNESS)==(level>=3),"vomit Weakness starts at III");
                if(level>=3) h.assertValueEqual(p.getEffect(MobEffects.WEAKNESS).getDuration(),expected,"Weakness covers the full animation");
            } else if(id.equals("unconsciousness")) {
                h.assertTrue(p.getEffect(MobEffects.DARKNESS).getAmplifier()==0,"Darkness I, not an ineffective fabricated max level");
                h.assertValueEqual(p.getEffect(MobEffects.DARKNESS).getDuration(),expected,"darkness covers full loss of consciousness");
            } else h.assertTrue(p.getActiveEffects().isEmpty(),"convulsions add no Slowness or other unapproved debuff");
            for(int tick=1;tick<expected;tick++) {
                CbcGcAnimatedSymptoms.tick(p);
                h.assertTrue(CbcGcAnimatedSymptoms.active(p,id),"animation remains until its last tick");
            }
            CbcGcAnimatedSymptoms.tick(p);
            h.assertFalse(CbcGcAnimatedSymptoms.active(p,id),"attack ends exactly on time");
            h.assertFalse(CbcGcControlSymptoms.actionsBlocked(p),"input restored at completion");
            h.assertTrue(CbcGcAnimatedSymptoms.start(p,id,level),"a later attack may start normally"); CbcGcAnimatedSymptoms.clear(p);
        }
        var p=player(h);
        for(int level:new int[]{0,6}) for(String id:CbcGcAnimatedSymptoms.IDS)
            h.assertFalse(CbcGcAnimatedSymptoms.start(p,id,level),"invalid level has no partial animation/effects");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void unconsciousnessKeepsVerticalPhysicsDamageAndRespawnStateButDisablesClimbing(GameTestHelper h) {
        var p=player(h); var bed=p.getRespawnPosition(); long day=h.getLevel().getDayTime();
        var boat=h.spawn(EntityType.BOAT,2,3,2); p.startRiding(boat,true);
        h.assertTrue(CbcGcAnimatedSymptoms.start(p,"unconsciousness",5),"unconsciousness starts");
        h.assertFalse(p.isPassenger(),"dismounts vehicles");
        h.assertFalse(p.isSleeping(),"never starts real sleep");
        h.assertTrue(java.util.Objects.equals(bed,p.getRespawnPosition()) && day==h.getLevel().getDayTime(),"respawn point/daytime unchanged");
        var a=CbcGcAnimatedSymptoms.attack(p,"unconsciousness"); double y=p.getY()-2;
        p.setPos(p.getX()+1,y,p.getZ()+1); p.setDeltaMovement(.5,-.3,.5); p.fallDistance=8; p.setYRot(80);
        CbcGcAnimatedSymptoms.tick(p);
        near(h,p.getX(),a.x,"no horizontal voluntary movement"); near(h,p.getZ(),a.z,"no horizontal strafing");
        near(h,p.getY(),y,"falling Y is never pinned to the attack start"); near(h,p.getDeltaMovement().y,-.3,"gravity velocity preserved");
        near(h,p.fallDistance,8,"fall damage accumulator never cleared"); near(h,p.getYRot(),a.yaw,"turning is blocked");
        h.assertFalse(p.isNoGravity(),"no anti-gravity flag");
        p.removeEffect(MobEffects.DARKNESS); CbcGcAnimatedSymptoms.tick(p); h.assertTrue(p.hasEffect(MobEffects.DARKNESS),"Darkness lasts through removal attempts");
        p.setHealth(p.getMaxHealth()-1);
        h.assertTrue(CbcGcAnimatedSymptoms.active(p,"unconsciousness"),"damage/health changes never wake the player");
        CbcGcAnimatedSymptoms.clear(p);
        var mob=h.spawn(EntityType.ZOMBIE,2,4,2);
        var ladder=new net.minecraft.core.BlockPos(2,4,2);
        h.setBlock(ladder.west(),net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(ladder,net.minecraft.world.level.block.Blocks.LADDER.defaultBlockState().setValue(
                net.minecraft.world.level.block.LadderBlock.FACING,net.minecraft.core.Direction.EAST));
        h.assertTrue(mob.onClimbable(),"control entity actually stands in a ladder");
        CbcGcAnimatedSymptoms.start(mob,"unconsciousness",1);
        h.assertFalse(mob.onClimbable(),"unconscious entities do not hold ladders");
        double vy=mob.getDeltaMovement().y; mob.jumpFromGround(); near(h,mob.getDeltaMovement().y,vy,"server blocks jumping without altering gravity");
        CbcGcAnimatedSymptoms.clear(mob); h.assertTrue(mob.onClimbable(),"climbing returns after wake");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void convulsionsDropOnlyWholeOccupiedHotbarStacksOnceAndKeepTotalItems(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var p=player(h); int total=0;
            for(int slot=0;slot<9;slot++){p.getInventory().setItem(slot,new ItemStack(Items.COPPER_INGOT,slot+1)); total+=slot+1;}
            p.getInventory().setItem(10,new ItemStack(Items.DIAMOND,13));
            int before=worldItems(h);
            h.assertTrue(CbcGcAnimatedSymptoms.start(p,"convulsions",level),"convulsions start");
            int empty=0,remaining=0;
            for(int slot=0;slot<9;slot++){var stack=p.getInventory().getItem(slot); if(stack.isEmpty())empty++; else {remaining+=stack.getCount(); h.assertValueEqual(stack.getCount(),slot+1,"remaining stacks never split");}}
            h.assertValueEqual(empty,level+1,"drops exactly two through six occupied slots");
            h.assertValueEqual(worldItems(h)-before+remaining,total,"inventory plus spawned items is conserved");
            h.assertValueEqual(p.getInventory().getItem(10).getCount(),13,"main inventory is not dropped/shuffled");
            int count=worldItems(h); CbcGcAnimatedSymptoms.start(p,"convulsions",level);
            h.assertValueEqual(worldItems(h),count,"repeated start does not throw more stacks"); CbcGcAnimatedSymptoms.clear(p);
        }
        var sparse=player(h); sparse.getInventory().setItem(0,new ItemStack(Items.EMERALD,23));
        CbcGcAnimatedSymptoms.start(sparse,"convulsions",5);
        h.assertTrue(sparse.getInventory().getItem(0).isEmpty(),"fewer occupied slots drops only what exists"); CbcGcAnimatedSymptoms.clear(sparse);
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void realSprintPacketsAreBlockedOnlyUntilAnimatedLockEnds(GameTestHelper h) {
        for(String id:new String[]{"vomiting","unconsciousness"}) {
            var p=player(h); CbcGcAnimatedSymptoms.start(p,id,2);
            var fakeConnection=p.connection;
            var listener=new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(),
                    new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),p,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(p.getGameProfile(),false));
            // FakePlayer's original listener deliberately ignores commands, even without a lock.
            p.connection=fakeConnection;
            listener.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(p,
                    net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING));
            h.assertFalse(p.isSprinting(),"real sprint packet blocked by server listener");
            CbcGcAnimatedSymptoms.clear(p);
            listener.handlePlayerCommand(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(p,
                    net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_SPRINTING));
            h.assertTrue(p.isSprinting(),"same real packet works after attack clears");
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void unconsciousEntityActuallyFallsAndDrownsDuringWorldTicks(GameTestHelper h) {
        for(int y=0;y<=9;y++) h.setBlock(new net.minecraft.core.BlockPos(4,y,4),net.minecraft.world.level.block.Blocks.AIR);
        var falling=h.spawn(EntityType.COW,4,7,4); double origin=falling.getY();
        CbcGcAnimatedSymptoms.start(falling,"unconsciousness",5);
        var drowning=h.spawn(EntityType.COW,2,3,2);
        for(int y=2;y<=6;y++) for(int x=1;x<=3;x++) for(int z=1;z<=3;z++)
            h.setBlock(new net.minecraft.core.BlockPos(x,y,z),net.minecraft.world.level.block.Blocks.WATER);
        CbcGcAnimatedSymptoms.start(drowning,"unconsciousness",5);
        // Explicit real entity ticks also work in GameTest chunks with no nearby logged-in player.
        for(int tick=0;tick<3;tick++) {h.getLevel().tickNonPassenger(falling); h.getLevel().tickNonPassenger(drowning);}
        h.assertTrue(drowning.isEyeInFluid(net.minecraft.tags.FluidTags.WATER),"target genuinely submerged");
        drowning.setAirSupply(-19); float health=drowning.getHealth();
        for(int tick=0;tick<3;tick++) {h.getLevel().tickNonPassenger(falling); h.getLevel().tickNonPassenger(drowning);}
        h.assertTrue(falling.getY()<origin,"real entity gravity moves unconscious target downward: y="+falling.getY()+", origin="+origin+", velocity="+falling.getDeltaMovement()+", ticks="+falling.tickCount+", controlled="+falling.isControlledByLocalInstance()+", noGravity="+falling.isNoGravity());
        h.assertTrue(drowning.getHealth()<health,"vanilla drowning damages unconscious target");
        h.assertTrue(CbcGcAnimatedSymptoms.active(drowning,"unconsciousness"),"drowning damage does not wake target");
        CbcGcAnimatedSymptoms.clear(falling); CbcGcAnimatedSymptoms.clear(drowning); h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void vomitingBendsUpperBodyForwardAtEveryLevelPhaseAndFacing(GameTestHelper h) {
        for(int level=1;level<=5;level++) for(int tick=0;tick<CbcGcAnimatedSymptoms.duration("vomiting",level);tick++) {
            var pose=CbcGcSymptomAnimation.pose("vomiting",level,tick+.5);
            h.assertTrue(pose.bodyPitch()>0 && pose.headPitch()>0,"camera and head retain their forward/downward bend");
            for(int yaw:new int[]{0,45,90,135,180,225,270,315}) {
                double radians=Math.toRadians(yaw);
                var headOffset=new org.joml.Vector3f(0,1,0);
                new org.joml.Quaternionf().rotationY((float)Math.toRadians(180-yaw))
                        .rotateX((float)Math.toRadians(pose.rendererPitch())).transform(headOffset);
                double forward=headOffset.x*(-Math.sin(radians))+headOffset.z*Math.cos(radians);
                h.assertTrue(forward>0 && headOffset.y<1,"rendered upper body leans toward the player's front, never behind them");
            }
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void smoothIntrosLeaveConvulsionsExactlyUnchanged(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            for(String id:new String[]{"vomiting","unconsciousness"}) {
                int duration=CbcGcSymptomAnimation.introTicks(id);
                near(h,CbcGcSymptomAnimation.intro(id,0),0,"intro starts in standing pose");
                near(h,CbcGcSymptomAnimation.intro(id,duration),1,"intro reaches full pose on time");
                near(h,CbcGcSymptomAnimation.intro(id,duration+50),1,"late observers do not replay the intro");
                float previous=0;
                for(double tick=0;tick<=duration;tick+=.25) {
                    float current=CbcGcSymptomAnimation.intro(id,tick);
                    h.assertTrue(current>=previous && current>=0 && current<=1,"continuous monotonic transition with render partial ticks");
                    previous=current;
                }
                var first=CbcGcSymptomAnimation.pose(id,level,0);
                near(h,first.bodyPitch(),0,"body does not snap into a bend"); near(h,first.bodyRoll(),0,"body does not snap horizontal");
                near(h,first.headPitch(),0,"head does not snap down"); near(h,first.arm(),0,"arms ease in too");
                if(id.equals("unconsciousness")) {
                    near(h,CbcGcSymptomAnimation.pose(id,level,duration/2.0).bodyRoll(),45,"halfway through falling the body is diagonal");
                    near(h,CbcGcSymptomAnimation.pose(id,level,duration).bodyRoll(),90,"body finishes horizontal");
                }
            }
            for(double tick=0;tick<140;tick+=.5) {
                float pulse=(float)Math.sin(tick*1.9),jerk=(float)(Math.sin(tick*2.7)*Math.sin(tick*.67));
                var expected=new CbcGcSymptomAnimation.Pose(jerk*5,jerk*(3+level),jerk*.25F,
                        pulse*(.25F+level*.05F),-pulse*.25F,jerk*(.6F+level*.25F));
                h.assertTrue(CbcGcSymptomAnimation.pose("convulsions",level,tick).equals(expected),"convulsions remain exactly unchanged");
            }
        }
        h.succeed();
    }
    private static int worldItems(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(h.absolutePos(new net.minecraft.core.BlockPos(-5,-5,-5))),
                        net.minecraft.world.phys.Vec3.atLowerCornerOf(h.absolutePos(new net.minecraft.core.BlockPos(10,10,10)))) )
                .stream().mapToInt(item->item.getItem().getCount()).sum();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void locksCancelActionsBreathingPausesAndLifecycleAlwaysReleases(GameTestHelper h) {
        for(String id:new String[]{"vomiting","unconsciousness"}) {
            var p=player(h); var target=h.spawn(EntityType.COW,2,2,2);
            CbcGcBreathing.start(p,3); CbcGcAnimatedSymptoms.start(p,id,3);
            var attack=new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(p,target);
            CbcGcControlSymptoms.attack(attack); h.assertTrue(attack.isCanceled(),"locked player cannot attack");
            var right=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem(p,net.minecraft.world.InteractionHand.MAIN_HAND);
            CbcGcControlSymptoms.rightItem(right); h.assertTrue(right.isCanceled(),"locked player cannot use items");
            CbcGcBreathing.tick(p); h.assertTrue(CbcGcBreathing.round(p).paused,"breathing pauses during both incapacitating animations");
            CbcGcAnimatedSymptoms.dimension(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent(p,p.level().dimension(),net.minecraft.world.level.Level.NETHER));
            h.assertFalse(CbcGcAnimatedSymptoms.locked(p),"dimension exit releases state");
            CbcGcAnimatedSymptoms.start(p,id,2); CbcGcAnimatedSymptoms.logout(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent(p));
            h.assertFalse(CbcGcAnimatedSymptoms.locked(p),"logout clears transient lock");
            CbcGcAnimatedSymptoms.start(p,id,2); p.setHealth(0); CbcGcAnimatedSymptoms.tick(p);
            h.assertTrue(CbcGcAnimatedSymptoms.attack(p,id)==null,"death clears all animation state"); CbcGcBreathing.stop(p);
        }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void animationPayloadAndCurvesRemainCompleteForAllLevelsAndLateObservers(GameTestHelper h) {
        for(String id:CbcGcAnimatedSymptoms.IDS) for(int level=1;level<=5;level++) {
            var p=player(h); CbcGcAnimatedSymptoms.start(p,id,level); CbcGcAnimatedSymptoms.tick(p);
            var state=CbcGcAnimatedSymptoms.state(p,CbcGcAnimatedSymptoms.attack(p,id));
            var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),h.getLevel().registryAccess());
            try {
                CbcGcAnimatedSymptomPayload.STREAM_CODEC.encode(buffer,state);
                h.assertTrue(CbcGcAnimatedSymptomPayload.STREAM_CODEC.decode(buffer).equals(state),"identity, remaining/total, pose and level survive tracking packet");
            } finally {buffer.release();}
            h.assertValueEqual(state.remaining(),state.total()-1,"late observer receives current phase, not restarted animation");
            var pose=CbcGcSymptomAnimation.pose(id,level,2.3);
            h.assertTrue(Float.isFinite(pose.bodyPitch()) && Float.isFinite(pose.cameraRoll()),"finite render/camera curves at all levels");
            if(id.equals("unconsciousness")) {
                h.assertTrue(pose.bodyRoll()>0 && pose.bodyRoll()<90,"intro shows the fall before the final horizontal pose");
                near(h,CbcGcSymptomAnimation.pose(id,level,16).bodyRoll(),90,"unconscious pose finishes horizontal");
            }
            else h.assertTrue(!pose.equals(CbcGcSymptomAnimation.pose(id,level,7.9)),"vomiting/convulsions actually animate over time");
            CbcGcAnimatedSymptoms.clear(p);
        }
        try(var sound=CbcGcAnimatedSymptomGameTests.class.getResourceAsStream("/assets/cbc_gc/sounds/symptom_vomiting.ogg")) {
            h.assertTrue(sound!=null && java.util.Arrays.equals(sound.readNBytes(4),new byte[]{'O','g','g','S'}),"complete vomiting includes a real Ogg asset");
        } catch(java.io.IOException e){throw new AssertionError(e);}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void reducedUnconsciousChanceAndOrganAnimationExclusionFollowApprovedRules(GameTestHelper h) {
        for(int level=1;level<=5;level++) {
            var blueprint=CbcGcPathogenBlueprint.parse("chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=unconsciousness:"+level).orElseThrow();
            var infection=CbcGcInfection.create(java.util.UUID.randomUUID(),blueprint,System.currentTimeMillis()).debugElapse(3*60*60*1000L);
            var check=new CbcGcSymptomCheckEvent(player(h),infection,new CbcGcDiseaseCourse.Snapshot(CbcGcDiseaseCourse.Phase.ACTIVE,1));
            near(h,check.baseChance("unconsciousness"),new double[]{.03,.05,.08,.10,.12}[level-1],"reduced approved chance");
            for(String id:CbcGcAnimatedSymptoms.IDS) h.assertFalse(CbcGcOrganFailure.pool(level).contains(id),"organ failure still excludes all animation symptoms by approved rule");
            h.assertValueEqual(CbcGcOrganFailure.duration("nausea",level),(level+1)*80,"organ marker follows recently doubled natural lifetime");
        }
        h.succeed();
    }
}
