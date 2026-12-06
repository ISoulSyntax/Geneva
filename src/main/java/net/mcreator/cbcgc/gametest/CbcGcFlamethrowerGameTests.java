package net.mcreator.cbcgc.gametest;

import com.mojang.authlib.GameProfile;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.mcreator.cbcgc.weapon.CbcGcFlamethrower;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFlamethrowerGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameFlowHasCurvedHistoryAndShortNearLifetime(GameTestHelper helper) {
        var history=new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.History();
        var a=new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.Pose(0,Vec3.ZERO,new Vec3(0,0,1),16);
        var b=new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.Pose(4,Vec3.ZERO,new Vec3(1,0,0),16);
        history.add(a); history.add(b);
        var middle=history.sample(2);
        helper.assertTrue(Math.abs(middle.direction().length()-1)<.0001,"turn interpolation preserves unit direction");
        helper.assertTrue(middle.direction().x>.7 && middle.direction().z>.7,"turn passes through intermediate directions, not disconnected rays");
        var near=history.sample(4-net.mcreator.cbcgc.weapon.CbcGcFlameFlow.travelDelay(0));
        var far=history.sample(4-net.mcreator.cbcgc.weapon.CbcGcFlameFlow.travelDelay(1));
        helper.assertTrue(near.direction().x>.99 && far.direction().z>.99,"near follows current muzzle, far retains older flow");
        for(boolean core:new boolean[]{false,true}) {
            int first=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.flameLifetime(0,core);
            int last=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.flameLifetime(1,core);
            helper.assertTrue(first<=3 && last>first && last<=9,"near flames disappear first, no long-lived full ray");
        }
        var reversed=new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.Pose(4,Vec3.ZERO,new Vec3(0,0,-1),16);
        var halfTurn=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.interpolate(a,reversed,2);
        helper.assertTrue(Double.isFinite(halfTurn.direction().x) && Math.abs(halfTurn.direction().length()-1)<.001,
                "180-degree turn must not normalize a zero direction");
        history.clear();
        for(int i=0;i<200;i++) history.add(new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.Pose(i*.25,Vec3.ZERO,new Vec3(0,0,1),16));
        helper.assertValueEqual(history.size(),net.mcreator.cbcgc.weapon.CbcGcFlameFlow.MAX_HISTORY,"bounded history memory");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flameFlowParticleBudgetDoesNotIncreaseWithFps(GameTestHelper helper) {
        for(int fps:new int[]{20,30,60,144,240}) {
            var budget=new net.mcreator.cbcgc.weapon.CbcGcFlameFlow.Budget();
            double next=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.STEP_TICKS;
            int particles=0;
            for(int frame=1;frame<=fps;frame++) {
                double now=frame*20D/fps;
                int steps=0;
                while(next<=now+1e-6 && steps++<net.mcreator.cbcgc.weapon.CbcGcFlameFlow.MAX_STEPS_PER_FRAME) {
                    particles+=budget.take(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.flameCount(1)
                            *net.mcreator.cbcgc.weapon.CbcGcFlameFlow.STEP_TICKS/2);
                    next+=net.mcreator.cbcgc.weapon.CbcGcFlameFlow.STEP_TICKS;
                }
            }
            helper.assertValueEqual(particles,net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.flameCount(1)*10,
                    "same old per-second flame budget at "+fps+" FPS");
        }
        helper.assertTrue(net.mcreator.cbcgc.weapon.CbcGcFlameFlow.MAX_STEPS_PER_FRAME<=8,"bounded catch-up work after stalls");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerLongRangeAndSmallerDenserParticles(GameTestHelper helper) {
        var player=player(helper);
        player.setPos(player.getX(),player.getY()+22,player.getZ());
        var hit=CbcGcFlamethrower.trace(player,1);
        helper.assertTrue(Math.abs(player.getEyePosition().distanceTo(hit.getLocation())-16)<.001,"full pressure reaches 16 blocks");
        helper.assertTrue(CbcGcFlamethrower.inside(new Vec3(0,0,15),Vec3.ZERO,new Vec3(0,0,16)),"distant center is in cone");
        helper.assertFalse(CbcGcFlamethrower.inside(new Vec3(0,0,17),Vec3.ZERO,new Vec3(0,0,16)),"bounded range");
        helper.assertTrue(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.SIZE_MULTIPLIER==.5F,"all particles half original size");
        for(double density:new double[]{.15,.4,1,2}) {
            helper.assertValueEqual(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.flameCount(density),
                    2*Math.max(5,(int)(22*density)),"twice the flame particles at every quality setting");
            helper.assertValueEqual(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.smokeCount(density),
                    2*Math.max(1,(int)(2*density)),"twice the tail smoke particles");
            helper.assertValueEqual(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.emberCount(density),
                    2*(int)(6*density),"twice the impact particles");
        }
        helper.assertTrue(net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.spread(.9,16)
                >net.mcreator.cbcgc.weapon.CbcGcFlameVisualProfile.spread(.3,16)*10,"narrow jet opens into terminal flare");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerInstrumentNeedlesTrackActualStack(GameTestHelper helper) {
        var stack=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        helper.assertTrue(CbcGcFlamethrowerItem.fuelNeedleAngle(stack)==60,"empty fuel points at left stop");
        CbcGcFlamethrowerItem.handler(stack).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),2000),FluidAction.EXECUTE);
        helper.assertTrue(CbcGcFlamethrowerItem.fuelNeedleAngle(stack)==0,"half tank points upward");
        CbcGcFlamethrowerItem.handler(stack).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),2000),FluidAction.EXECUTE);
        helper.assertTrue(CbcGcFlamethrowerItem.fuelNeedleAngle(stack)==-60,"full tank points at right stop");
        stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,80);
        helper.assertTrue(CbcGcFlamethrowerItem.heatNeedleAngle(stack)==0,"half heat points upward");
        stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,160);
        helper.assertTrue(CbcGcFlamethrowerItem.heatNeedleAngle(stack)==-60,"thermal limit points at red stop");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerIgnitesWoodImmediatelyAndHonorsRules(GameTestHelper helper) {
        var player=player(helper);
        var level=helper.getLevel();
        var rule=level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK);
        boolean previous=rule.get();
        BlockPos pos=helper.absolutePos(new BlockPos(4,1,4));
        try {
            rule.set(true,level.getServer());
            level.setBlock(pos,Blocks.OAK_PLANKS.defaultBlockState(),3);
            level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
            var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
            helper.assertTrue(CbcGcFlamethrower.igniteImpact(player,player.getMainHandItem(),hit),
                    "wood ignites on tick 1, without waiting for tick 5/10");
            helper.assertTrue(level.getBlockState(pos.above()).is(Blocks.FIRE),"actual fire block above wood");
            level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
            rule.set(false,level.getServer());
            helper.assertFalse(CbcGcFlamethrower.igniteImpact(player,player.getMainHandItem(),hit),"doFireTick prevents ignition");
            helper.assertTrue(level.getBlockState(pos.above()).isAir(),"no hidden fire when rule disabled");
        } finally {
            level.setBlock(pos.above(),Blocks.AIR.defaultBlockState(),3);
            rule.set(previous,level.getServer());
        }
        helper.succeed();
    }

    private static net.neoforged.neoforge.common.util.FakePlayer player(GameTestHelper helper) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new GameProfile(java.util.UUID.randomUUID(),"flame-test"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos pos=helper.absolutePos(new BlockPos(4,1,1));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        player.setYRot(0); player.setXRot(0); player.tickCount=1;
        player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.FLAMETHROWER.get()));
        return player;
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerAcceptsOnlyNapalmAndPersistsFuel(GameTestHelper helper) {
        var stack=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        var handler=stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
        helper.assertTrue(handler!=null,"standard fluid capability required");
        helper.assertValueEqual(handler.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE),0,"not a water gun");
        helper.assertValueEqual(handler.fill(new FluidStack(CbcGcModFluids.NAPALM.get(),5000),FluidAction.SIMULATE),4000,"capacity");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),0,"simulation must not create fuel");
        helper.assertValueEqual(handler.fill(new FluidStack(CbcGcModFluids.NAPALM.get(),5000),FluidAction.EXECUTE),4000,"only four buckets fit");
        stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,93);
        var decoded=ItemStack.parse(helper.getLevel().registryAccess(),stack.save(helper.getLevel().registryAccess())).orElseThrow();
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(decoded),4000,"fuel survives save");
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(decoded),93,"heat survives save");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerRefillConsumesExactlyOneBucket(GameTestHelper helper) {
        var player=player(helper); var stack=player.getMainHandItem();
        player.getInventory().setItem(10,new ItemStack(CbcGcModItems.NAPALM_BUCKET.get()));
        helper.assertTrue(CbcGcFlamethrowerItem.refillBucket(player,stack),"inventory refill");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),1000,"one bucket adds one bucket");
        int empties=0, full=0;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            var item=player.getInventory().getItem(i);
            if(item.is(Items.BUCKET)) empties+=item.getCount();
            if(item.is(CbcGcModItems.NAPALM_BUCKET.get())) full+=item.getCount();
        }
        helper.assertValueEqual(empties,1,"return empty bucket");
        helper.assertValueEqual(full,0,"consume full bucket");
        CbcGcFlamethrowerItem.handler(stack).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),2501),FluidAction.EXECUTE);
        player.getInventory().setItem(10,new ItemStack(CbcGcModItems.NAPALM_BUCKET.get()));
        helper.assertFalse(CbcGcFlamethrowerItem.refillBucket(player,stack),"do not discard excess bucket fuel");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),3501,"no overflow or free fuel");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerWarmupConsumptionAndCooling(GameTestHelper helper) {
        var player=player(helper); var stack=player.getMainHandItem();
        var item=(CbcGcFlamethrowerItem)stack.getItem();
        CbcGcFlamethrowerItem.handler(stack).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),1000),FluidAction.EXECUTE);
        ItemStack before=stack.copy();
        item.onUseTick(helper.getLevel(),player,stack,72000-5);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),1000,"no discharge before ignition");
        item.onUseTick(helper.getLevel(),player,stack,72000-6);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),992,"consume eight mB per working tick");
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stack),1,"heat only during discharge");
        helper.assertFalse(item.shouldCauseReequipAnimation(before,stack,false),"fuel/heat updates must not make gun bounce out of hand");
        stack.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,159);
        item.onUseTick(helper.getLevel(),player,stack,72000-7);
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stack),160,"reach thermal limit");
        item.onUseTick(helper.getLevel(),player,stack,72000-8);
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(stack),984,"overheated gun stops consuming fuel");
        item.inventoryTick(stack,helper.getLevel(),player,0,true);
        helper.assertValueEqual(CbcGcFlamethrowerItem.heat(stack),158,"cool after release");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerRejectsEmptyTankAndOccupiedOffhand(GameTestHelper helper) {
        var player=player(helper); var item=player.getMainHandItem().getItem();
        helper.assertTrue(item.use(helper.getLevel(),player,InteractionHand.MAIN_HAND).getResult()==net.minecraft.world.InteractionResult.FAIL,
                "empty tank cannot fire");
        CbcGcFlamethrowerItem.handler(player.getMainHandItem()).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),1000),FluidAction.EXECUTE);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
        helper.assertTrue(item.use(helper.getLevel(),player,InteractionHand.MAIN_HAND).getResult()==net.minecraft.world.InteractionResult.FAIL,
                "both hands required");
        helper.assertFalse(player.isUsingItem(),"blocked trigger must not start use");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerCannotBurnThroughWalls(GameTestHelper helper) {
        var player=player(helper); player.tickCount=5;
        var target=helper.spawn(EntityType.ZOMBIE,new BlockPos(4,1,5));
        target.setNoAi(true);
        for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.STONE);
        CbcGcFlamethrower.fire(player,player.getMainHandItem(),1);
        helper.assertFalse(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"stone blocks napalm spray");
        for(int x=3;x<=5;x++) for(int y=1;y<=3;y++) helper.setBlock(new BlockPos(x,y,3),Blocks.AIR);
        CbcGcFlamethrower.fire(player,player.getMainHandItem(),1);
        helper.assertTrue(target.hasEffect(CbcGcModMobEffects.NAPALM_BURNING),"clear spray applies existing burning napalm mechanic");
        helper.succeed();
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void flamethrowerConeAndRecipe(GameTestHelper helper) {
        helper.assertTrue(CbcGcFlamethrower.inside(new Vec3(0,0,5),Vec3.ZERO,new Vec3(0,0,10)),"center in cone");
        helper.assertFalse(CbcGcFlamethrower.inside(new Vec3(4,0,5),Vec3.ZERO,new Vec3(0,0,10)),"outside cone");
        helper.assertFalse(CbcGcFlamethrower.inside(new Vec3(0,0,-1),Vec3.ZERO,new Vec3(0,0,10)),"not behind muzzle");
        var recipe=helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc","flamethrower"));
        helper.assertTrue(recipe.isPresent(),"survival recipe must load");
        var result=recipe.orElseThrow().value().getResultItem(helper.getLevel().registryAccess());
        helper.assertTrue(result.is(CbcGcModItems.FLAMETHROWER.get()),"correct recipe output");
        helper.assertValueEqual(CbcGcFlamethrowerItem.fuel(result),0,"crafting must not generate napalm");
        helper.succeed();
    }
}
