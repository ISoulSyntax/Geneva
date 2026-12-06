package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.mcreator.cbcgc.network.CbcGcFlameAimPayload;
import net.mcreator.cbcgc.weapon.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFlameServerGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void mixedFrameAndInvalidFlamePathsAreRejectedBeforeWorldEffects(GameTestHelper helper) {
        var shooter=new Shooter(helper.getLevel(),helper.absolutePos(new BlockPos(3,1,3)));
        var start=shooter.getEyePosition();var end=start.add(0,0,4);
        var miss=BlockHitResult.miss(end,net.minecraft.core.Direction.SOUTH,BlockPos.containing(end));
        var normal=CbcGcFlamethrower.straightPath(start,end,miss);
        helper.assertTrue(normal.bounded(start),"normal short path retained");
        var remote=new Vec3(20_481_033,130,20_481_033);
        var hit=new BlockHitResult(remote,net.minecraft.core.Direction.UP,BlockPos.containing(remote),false);
        var bad=CbcGcFlamethrower.straightPath(start,remote,hit);
        helper.assertFalse(bad.bounded(start),"mixed physical and plot coordinates rejected");
        CbcGcFlamethrower.firePath(shooter,shooter.getMainHandItem(),1,bad);
        var invalid=CbcGcFlamethrower.straightPath(start,new Vec3(Double.NaN,0,0),miss);
        helper.assertFalse(invalid.bounded(start),"non-finite trajectory rejected");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameAimFloodIsBoundedPerTickAndPerSecond(GameTestHelper helper) {
        for(int rate:new int[]{20,21,40,80}) {
            var limiter=new CbcGcFlameServerFlow.RateLimiter();
            long sequence=0; int accepted=0;
            for(int tick=0;tick<20;tick++) {
                int thisTick=0;
                for(int packet=0;packet<100;packet++) if(limiter.accept(++sequence,tick,rate)) { thisTick++; accepted++; }
                helper.assertTrue(thisTick<=(rate+19)/20,"per-tick burst limit at "+rate);
            }
            helper.assertValueEqual(accepted,rate,"strict one-second budget even under flood at "+rate);
            helper.assertTrue(limiter.accept(++sequence,20,rate),"budget renews next second");
            helper.assertFalse(limiter.accept(sequence,20,rate),"duplicate after renewal still rejected");
        }
        helper.succeed();
    }
    private static final class Shooter extends net.neoforged.neoforge.common.util.FakePlayer {
        Shooter(ServerLevel level,BlockPos pos) {
            super(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"flame-server-test"));
            setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            setYRot(0); setXRot(0); tickCount=10;
            setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.FLAMETHROWER.get()));
            CbcGcFlamethrowerItem.handler(getMainHandItem()).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),4000),FluidAction.EXECUTE);
            startUsingItem(InteractionHand.MAIN_HAND);
            // FakePlayer.tick() пустой; задаём честно прошедший разогрев в тестовом подклассе.
            useItemRemaining=getUseItem().getUseDuration(this)-20;
        }
    }
    private record Config(boolean extended,int rate,int segments,float damage,int interval,int armor) implements AutoCloseable {
        static Config save() { return new Config(CbcGcFlamethrowerConfig.extended(),CbcGcFlamethrowerConfig.rate(),
                CbcGcFlamethrowerConfig.segments(),CbcGcFlamethrowerConfig.damage(),CbcGcFlamethrowerConfig.interval(),CbcGcFlamethrowerConfig.armorDamage()); }
        @Override public void close() {
            set("extendedPackets",extended); set("aimPacketsPerSecond",rate); set("flowSegments",segments);
            set("directDamage",damage); set("damageIntervalTicks",interval); set("armorDamage",armor);
        }
    }
    private static void set(String key,Object value) { CbcGcFlamethrowerConfig.configure(key,value.toString(),false); }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameAimValidatesActiveWeaponAndRateLimits(GameTestHelper helper) {
        var shooter=new Shooter(helper.getLevel(),helper.absolutePos(new BlockPos(4,1,1)));
        try(var config=Config.save()) {
            set("extendedPackets",true); set("aimPacketsPerSecond",40);
            helper.assertTrue(CbcGcFlameServerFlow.active(shooter),"test shooter has warmed up and has paid fuel");
            helper.assertFalse(CbcGcFlameServerFlow.valid(new CbcGcFlameAimPayload(1,Float.NaN,0)),"NaN rejected");
            helper.assertFalse(CbcGcFlameServerFlow.valid(new CbcGcFlameAimPayload(1,0,91)),"invalid pitch rejected");
            helper.assertFalse(CbcGcFlameServerFlow.valid(new CbcGcFlameAimPayload(0,0,0)),"invalid sequence rejected");
            helper.assertTrue(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(1,0,0)),"first active aim accepted");
            helper.assertFalse(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(1,0,0)),"replay rejected");
            helper.assertTrue(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(2,10,0)),"second sample allowed at 40/s");
            helper.assertFalse(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(3,20,0)),"per-tick flood rejected");
            helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(shooter.getMainHandItem()),4000,"aim packets do not spend or create fuel");
            helper.assertValueEqual(CbcGcFlamethrowerItem.heat(shooter.getMainHandItem()),0,"aim packets do not fire the weapon");
            shooter.stopUsingItem();
            helper.assertFalse(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(4,0,0)),"late packet after release rejected");
        } finally { CbcGcFlameServerFlow.clear(shooter); }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameExtendedToggleReturnsToLegacy(GameTestHelper helper) {
        var shooter=new Shooter(helper.getLevel(),helper.absolutePos(new BlockPos(4,1,1)));
        try(var config=Config.save()) {
            set("extendedPackets",false);
            helper.assertFalse(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(1,0,0)),"disabled mode ignores C2S aim");
            helper.assertTrue(CbcGcFlameServerFlow.path(shooter,1)==null,"disabled mode uses old straight server trace");
            set("extendedPackets",true);
            helper.assertTrue(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(1,0,0)),"runtime enable works");
            var path=CbcGcFlameServerFlow.path(shooter,1);
            helper.assertTrue(path!=null && path.points().size()<=17,"bounded authoritative server path");
            shooter.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            helper.assertFalse(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(2,0,0)),"occupied offhand cannot submit aim");
        } finally { CbcGcFlameServerFlow.clear(shooter); }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameServerPathStopsAtWallAndDamagesOnlyOnce(GameTestHelper helper) {
        var shooter=new Shooter(helper.getLevel(),helper.absolutePos(new BlockPos(4,1,1)));
        var target=helper.spawn(EntityType.ZOMBIE,new BlockPos(4,1,5));
        target.setNoAi(true); target.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
        try(var config=Config.save()) {
            set("extendedPackets",true); set("directDamage",2); set("damageIntervalTicks",2); set("armorDamage",40);
            for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.STONE);
            helper.assertTrue(CbcGcFlameServerFlow.accept(shooter,new CbcGcFlameAimPayload(1,0,0)),"accepted pose");
            var blocked=CbcGcFlameServerFlow.path(shooter,1);
            helper.assertFalse(blocked.touches(shooter,target.getBoundingBox()),"server curved path cannot reach through stone");
            float health=target.getHealth();
            CbcGcFlamethrower.fire(shooter,shooter.getMainHandItem(),1);
            helper.assertTrue(target.getHealth()==health,"no damage through wall");
            for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.AIR);
            CbcGcFlamethrower.fire(shooter,shooter.getMainHandItem(),1);
            helper.assertTrue(target.getHealth()<health && health-target.getHealth()<=2.01,"one damage hit, not one per segment");
            int wear=target.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
            helper.assertTrue(wear>=40 && wear<50,"armor wear once, not multiplied by server segment count");
            helper.assertTrue(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"jet also ignites target");
        } finally { CbcGcFlameServerFlow.clear(shooter); }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameFastDamageBypassesCooldownAndRespectsConfiguredInterval(GameTestHelper helper) {
        var shooter=new Shooter(helper.getLevel(),helper.absolutePos(new BlockPos(4,1,1)));
        var target=helper.spawn(EntityType.ZOMBIE,new BlockPos(4,1,5)); target.setNoAi(true);
        try(var config=Config.save()) {
            set("directDamage",2); set("damageIntervalTicks",1); set("armorDamage",0);
            float before=target.getHealth();
            shooter.tickCount=40;
            helper.assertTrue(CbcGcFlamethrower.applyDirectDamage(shooter,target,1),"first direct hit");
            float after=target.getHealth();
            shooter.tickCount=41;
            helper.assertTrue(CbcGcFlamethrower.applyDirectDamage(shooter,target,1),"next-tick hit must not be swallowed by vanilla invulnerability");
            helper.assertTrue(target.getHealth()<after && after<before,"both hits reduce health");
            set("damageIntervalTicks",2); shooter.tickCount=43;
            helper.assertFalse(CbcGcFlamethrower.applyDirectDamage(shooter,target,1),"skip off-interval tick");
            shooter.tickCount=44;
            helper.assertTrue(CbcGcFlamethrower.applyDirectDamage(shooter,target,1),"two-tick interval allows hit");
            set("armorDamage",40); target.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            shooter.tickCount=46; CbcGcFlamethrower.applyDirectDamage(shooter,target,1);
            int wear=target.getItemBySlot(EquipmentSlot.CHEST).getDamageValue();
            helper.assertTrue(wear>=40,"successful hit strongly damages armor");
            target.setInvulnerable(true); shooter.tickCount=48;
            helper.assertFalse(CbcGcFlamethrower.applyDirectDamage(shooter,target,1),"invulnerable target rejects damage");
            helper.assertValueEqual(target.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(),wear,"no bonus armor damage on rejected hit");
        } finally { CbcGcFlameServerFlow.clear(shooter); }
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameTouchesEdgeOfHitboxAndRejectsInvalidConfig(GameTestHelper helper) {
        var segment=new CbcGcFlameServerFlow.Segment(Vec3.ZERO,new Vec3(0,0,10),Vec3.ZERO,.65);
        helper.assertTrue(segment.touches(new AABB(.6,-.2,4,1.2,.2,5)),"touching edge of hitbox counts, even when center is outside");
        helper.assertFalse(segment.touches(new AABB(1,-.2,4,1.5,.2,5)),"outside hitbox does not count");
        int old=CbcGcFlamethrowerConfig.interval();
        boolean rejected=false;
        try { set("damageIntervalTicks",0); } catch(IllegalArgumentException expected) { rejected=true; }
        helper.assertTrue(rejected && CbcGcFlamethrowerConfig.interval()==old,"invalid interval cannot alter config");
        helper.assertTrue(helper.getLevel().getServer().getCommands().getDispatcher().getRoot()
                .getChild("cbc_gc").getChild("flamethrower")!=null,"admin command is registered");
        helper.succeed();
    }
}
