package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcFlameStandBlock;
import net.mcreator.cbcgc.block.entity.CbcGcFlameStandBlockEntity;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFlameStandGameTests {
    private static final BlockPos POS=new BlockPos(4,1,1);
    private static CbcGcFlameStandBlockEntity stand(GameTestHelper helper,int fuel,boolean powered) {
        helper.setBlock(POS,CbcGcModBlocks.FLAME_STAND.get().defaultBlockState().setValue(CbcGcFlameStandBlock.FACING,Direction.SOUTH));
        var stand=(CbcGcFlameStandBlockEntity)helper.getLevel().getBlockEntity(helper.absolutePos(POS));
        var held=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        CbcGcFlamethrowerItem.handler(held).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),fuel),FluidAction.EXECUTE);
        helper.assertTrue(stand.install(player(helper),held),"weapon installed");
        helper.assertTrue(held.isEmpty(),"installation transfers exactly one real weapon");
        if(powered) helper.setBlock(POS.west(),Blocks.REDSTONE_BLOCK);
        return stand;
    }
    private static FakePlayer player(GameTestHelper helper) {
        var player=new FakePlayer(helper.getLevel(),new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"stand-test"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); return player;
    }
    private static void tick(CbcGcFlameStandBlockEntity stand,int count) { for(int i=0;i<count;i++) stand.tick(); }
    private static net.minecraft.world.entity.player.Player victim(GameTestHelper helper) {
        var player=helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var pos=helper.absolutePos(new BlockPos(4,1,5)); player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        helper.getLevel().addFreshEntity(player);
        return player;
    }
    private static void configuredDamage(Runnable action) {
        int interval=CbcGcFlamethrowerConfig.interval(); float damage=CbcGcFlamethrowerConfig.damage();
        try {
            CbcGcFlamethrowerConfig.configure("damageIntervalTicks","1",false);
            CbcGcFlamethrowerConfig.configure("directDamage","3",false);
            action.run();
        } finally {
            CbcGcFlamethrowerConfig.configure("damageIntervalTicks",Integer.toString(interval),false);
            CbcGcFlamethrowerConfig.configure("directDamage",Float.toString(damage),false);
        }
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandDamagesItsOwnSurvivalOwner(GameTestHelper helper) {
        var stand=stand(helper,4000,true); stand.removeWeapon();
        var owner=victim(helper); var gun=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        CbcGcFlamethrowerItem.handler(gun).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),4000),FluidAction.EXECUTE);
        stand.install(owner,gun);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(true);
            configuredDamage(()-> {
                float health=owner.getHealth(); tick(stand,6);
                helper.assertTrue(owner.getHealth()<health,"survival owner in own mounted jet must take damage");
                helper.assertTrue(owner.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"owner is also ignited");
            });
        } finally { owner.discard(); helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandDamagesOtherSurvivalPlayerWithPvpEnabled(GameTestHelper helper) {
        var stand=stand(helper,4000,true); var target=victim(helper);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(true);
            configuredDamage(()-> {
                float health=target.getHealth(); tick(stand,6);
                helper.assertTrue(target.getHealth()<health,"mounted actor must not inherit FakePlayer.canHarmPlayer=false");
            });
        } finally { target.discard(); helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandPvpOffStillProtectsOtherPlayers(GameTestHelper helper) {
        var stand=stand(helper,4000,true); var target=victim(helper);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(false);
            configuredDamage(()-> {
                float health=target.getHealth(); tick(stand,18);
                helper.assertTrue(target.getHealth()==health,"PvP disabled protects other players");
                helper.assertFalse(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"no napalm bypass of PvP");
            });
        } finally { target.discard(); helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandOwnHazardIgnoresPvpAndTeamButNotInvulnerability(GameTestHelper helper) {
        var stand=stand(helper,4000,true); stand.removeWeapon();
        var owner=victim(helper); var gun=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        CbcGcFlamethrowerItem.handler(gun).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),4000),FluidAction.EXECUTE);
        stand.install(owner,gun);
        var board=helper.getLevel().getScoreboard();
        var team=board.addPlayerTeam("flame"+java.util.UUID.randomUUID().toString().substring(0,8));
        team.setAllowFriendlyFire(false); board.addPlayerToTeam(owner.getScoreboardName(),team);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(false);
            configuredDamage(()-> {
                float health=owner.getHealth(); tick(stand,6);
                helper.assertTrue(owner.getHealth()<health,"own machine remains hazardous with PvP/team damage disabled");
                helper.assertTrue(owner.getLastDamageSource()!=null && owner.getLastDamageSource().getEntity()==null,
                        "owner self-hazard must not be rejected by ServerPlayer.hurt's player-source PvP gate");
                owner.getAbilities().invulnerable=true;
                float protectedHealth=owner.getHealth(); tick(stand,3);
                helper.assertTrue(owner.getHealth()==protectedHealth,"self-hazard does not bypass creative/invulnerability protection");
            });
        } finally {
            owner.discard(); board.removePlayerTeam(team); helper.getLevel().getServer().setPvpAllowed(pvp);
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandStillHonorsOtherPlayersTeamProtection(GameTestHelper helper) {
        var stand=stand(helper,4000,true); var target=victim(helper);
        var board=helper.getLevel().getScoreboard();
        var team=board.addPlayerTeam("flame"+java.util.UUID.randomUUID().toString().substring(0,8));
        team.setAllowFriendlyFire(false);
        board.addPlayerToTeam("stand-test",team); board.addPlayerToTeam(target.getScoreboardName(),team);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(true);
            configuredDamage(()-> {
                float health=target.getHealth(); tick(stand,18);
                helper.assertTrue(target.getHealth()==health,"non-owner teammate is protected when friendly fire is disabled");
                helper.assertFalse(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"team protection also prevents napalm application");
            });
        } finally {
            target.discard(); board.removePlayerTeam(team); helper.getLevel().getServer().setPvpAllowed(pvp);
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandBucketRefillDoesNotWasteFuelOrReplaceInstalledGun(GameTestHelper helper) {
        var stand=stand(helper,3000,false); var player=player(helper);
        var second=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        helper.assertFalse(stand.install(player,second),"occupied mount rejects another weapon");
        helper.assertTrue(second.getCount()==1,"rejected install leaves held weapon untouched");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.NAPALM_BUCKET.get()));
        stand.interact(player,InteractionHand.MAIN_HAND);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),4000,"bucket transfers exactly one thousand mB");
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET),"survival refill returns empty bucket");
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.NAPALM_BUCKET.get()));
        stand.interact(player,InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().is(CbcGcModItems.NAPALM_BUCKET.get()),"full tank does not consume another bucket");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandOwnerAndWeaponReloadCanResumeWithSignal(GameTestHelper helper) {
        var stand=stand(helper,2500,false);
        var tag=stand.saveWithoutMetadata(helper.getLevel().registryAccess());
        stand.loadWithComponents(tag,helper.getLevel().registryAccess());
        helper.setBlock(POS.west(),Blocks.REDSTONE_BLOCK); tick(stand,6);
        helper.assertTrue(stand.firing(),"saved installer attribution supports firing after reload, even offline");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),2492,"restored weapon still pays fuel");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandNeedsSignalAndPaysForEveryWorkingTick(GameTestHelper helper) {
        var stand=stand(helper,4000,false);
        tick(stand,20);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),4000,"no signal consumes no fuel");
        helper.assertFalse(stand.firing(),"no signal no flame");
        helper.setBlock(POS.west(),Blocks.REDSTONE_BLOCK);
        tick(stand,CbcGcFlamethrowerItem.WARMUP-1);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),4000,"warmup does not spend fuel");
        stand.tick();
        helper.assertTrue(stand.firing(),"redstone starts the real weapon after warmup");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),3992,"one firing tick spends eight mB");
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stand.weapon()),1,"one working tick adds one heat");
        helper.setBlock(POS.west(),Blocks.AIR); stand.tick();
        helper.assertFalse(stand.firing(),"removing signal stops immediately");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),3992,"release does not spend more fuel");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandCannotFireEmptyAndCreativeInstallIsNotFreeFuel(GameTestHelper helper) {
        var stand=stand(helper,0,true); tick(stand,30);
        helper.assertFalse(stand.firing(),"empty gun cannot fire");
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stand.weapon()),0,"no fuel no heating");
        stand.removeWeapon(); var owner=player(helper); owner.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var gun=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        CbcGcFlamethrowerItem.handler(gun).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),16),FluidAction.EXECUTE);
        helper.assertTrue(stand.install(owner,gun),"creative player installs one gun");
        tick(stand,10);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),0,"mounted gun pays even with creative owner");
        helper.assertFalse(stand.firing(),"stops when its tank runs out");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandOverheatsAndWaitsForCooldown(GameTestHelper helper) {
        var stand=stand(helper,4000,true); tick(stand,6);
        stand.weapon().set(CbcGcModDataComponents.FLAMETHROWER_HEAT,159); stand.tick(); stand.tick();
        helper.assertFalse(stand.firing(),"overheated gun stops");
        helper.assertValueEqual(stand.cooldown(),60,"full sixty-tick lockout");
        int fuel=CbcGcFlamethrowerItem.fuel(stand.weapon()); tick(stand,59);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),fuel,"lockout does not spend fuel");
        helper.assertFalse(stand.firing(),"cannot bypass lockout by constant signal");
        tick(stand,6);
        helper.assertTrue(stand.firing(),"constant signal restarts after cooling and warmup");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandHitsEntitiesButNotThroughWall(GameTestHelper helper) {
        var stand=stand(helper,4000,true);
        var target=helper.spawn(EntityType.COW,new BlockPos(4,1,5)); target.setNoAi(true);
        int interval=CbcGcFlamethrowerConfig.interval(); float damage=CbcGcFlamethrowerConfig.damage();
        try {
            CbcGcFlamethrowerConfig.configure("damageIntervalTicks","1",false);
            CbcGcFlamethrowerConfig.configure("directDamage","3",false);
            for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.STONE);
            float health=target.getHealth(); tick(stand,18);
            helper.assertTrue(target.getHealth()==health,"wall stops mounted jet");
            for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.AIR);
            stand.tick();
            helper.assertTrue(target.getHealth()<health,"server hits entity when unobstructed");
            helper.assertTrue(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"mounted jet also applies napalm");
            helper.assertTrue(Math.abs(health-target.getHealth()-3)<.01F,"configured three-point direct damage at full pressure");
        } finally {
            CbcGcFlamethrowerConfig.configure("damageIntervalTicks",Integer.toString(interval),false);
            CbcGcFlamethrowerConfig.configure("directDamage",Float.toString(damage),false);
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandBlockedMuzzleAndWaterDoNotShootThroughBlocks(GameTestHelper helper) {
        var stand=stand(helper,4000,true);
        helper.setBlock(POS.above().south(),Blocks.STONE); tick(stand,25);
        helper.assertFalse(stand.firing(),"buried muzzle cannot shoot from the other side of a wall");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),4000,"blocked nozzle does not spend fuel");
        helper.setBlock(POS.above().south(),Blocks.WATER); tick(stand,25);
        helper.assertFalse(stand.firing(),"submerged nozzle does not fire");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandPersistsAndReturnsExactWeaponOnce(GameTestHelper helper) {
        var stand=stand(helper,2345,false);
        stand.weapon().set(CbcGcModDataComponents.FLAMETHROWER_HEAT,77);
        var tag=stand.saveWithoutMetadata(helper.getLevel().registryAccess());
        stand.loadWithComponents(tag,helper.getLevel().registryAccess());
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stand.weapon()),2345,"saved fuel survives reload");
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stand.weapon()),77,"saved heat survives reload");
        var returned=stand.removeWeapon();
        helper.assertTrue(returned.is(CbcGcModItems.FLAMETHROWER.get()) && returned.getCount()==1,"one real item returned");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(returned),2345,"retrieved gun retains fuel");
        helper.assertTrue(stand.removeWeapon().isEmpty(),"retrieval cannot duplicate");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameStandBreakingDropsMountedGunExactlyOnce(GameTestHelper helper) {
        var stand=stand(helper,1234,true); tick(stand,6);
        var pos=helper.absolutePos(POS); var bounds=new net.minecraft.world.phys.AABB(pos).inflate(1);
        helper.getLevel().removeBlock(pos,false);
        var drops=helper.getLevel().getEntitiesOfClass(ItemEntity.class,bounds,e->e.getItem().is(CbcGcModItems.FLAMETHROWER.get()));
        helper.assertValueEqual(drops.size(),1,"breaking emits exactly one mounted gun");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(drops.getFirst().getItem()),1226,"drop retains consumed fuel state");
        helper.assertTrue(stand.weapon().isEmpty() && !stand.firing(),"old block entity is disarmed");
        helper.succeed();
    }
}
