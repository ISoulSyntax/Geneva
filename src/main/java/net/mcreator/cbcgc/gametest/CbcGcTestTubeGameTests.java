package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcTestTubeItem;
import net.mcreator.cbcgc.item.CbcGcTestTubeSpills;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Проверяется реальный ItemEntity, а не только событие нажатия Q. */
@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcTestTubeGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void explosiveTubesDetonateOnLandingWithoutPuddle(GameTestHelper helper) {
        var level=helper.getLevel();
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        level.setBlock(pos.below(),Blocks.BEDROCK.defaultBlockState(),3);
        java.util.List<Float> powers=new java.util.ArrayList<>();
        java.util.function.Consumer<net.neoforged.neoforge.event.level.ExplosionEvent.Start> listener=event->{
            if (event.getLevel()==level && BlockPos.containing(event.getExplosion().center()).equals(pos)) {
                powers.add(event.getExplosion().radius());
                // Проверяем настоящий вызов взрыва, не разрушая соседние тестовые структуры.
                event.setCanceled(true);
            }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener);
        try {
            for(var fluid:java.util.List.of(CbcGcModFluids.NITROGLYCERIN.get(),CbcGcModFluids.ACETONE_PEROXIDE.get())) {
                int before=powers.size();
                var item=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,filled(new FluidStack(fluid,250)));
                helper.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(level,item),"no detonation in midair");
                helper.assertValueEqual(powers.size(),before,"airborne tube must not explode");
                item.setOnGround(true);
                helper.assertTrue(CbcGcTestTubeSpills.shatterOnLanding(level,item),"explosive tube must shatter");
                helper.assertValueEqual(powers.size(),before+1,"landing must cause exactly one explosion");
                helper.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(level,item),"cannot explode twice");
                helper.assertTrue(level.getFluidState(pos).isEmpty(),"explosive tube must leave no liquid");
                String key=net.mcreator.cbcgc.fluid.CbcGcCwaFluids.agentKeyOf(fluid);
                float base=net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions.puddlePower(key);
                helper.assertTrue(Math.abs(powers.get(before)-base*(float)Math.cbrt(.25))<.0001,
                        "explosion radius must use configured power scaled to tube volume");
            }
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void volatileTubeReleasesDenseGasImmediately(GameTestHelper helper) {
        var level=helper.getLevel();
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        var item=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                filled(new FluidStack(CbcGcModFluids.CHLORINE.get(),250)));
        item.setOnGround(true);
        helper.assertTrue(CbcGcTestTubeSpills.shatterOnLanding(level,item),"chlorine tube must shatter");
        float peak=net.mcreator.cbcgc.fluid.CbcGcGasField.concentrationForTest(level,pos.above(),"chlorine");
        helper.assertTrue(peak>=.64F,"shattering must immediately emit dense chlorine, not wait for puddle evaporation");
        helper.assertTrue(net.mcreator.cbcgc.fluid.CbcGcGasField.concentrationForTest(level,pos.above().east(),"chlorine")>0,
                "burst must spread beyond a single gas cell");
        helper.assertFalse(level.getFluidState(pos).isSource(),"burst still leaves only flowing liquid");
        CbcGcTestTubeSpills.shatterOnLanding(level,item);
        helper.assertTrue(Math.abs(net.mcreator.cbcgc.fluid.CbcGcGasField.concentrationForTest(level,pos.above(),"chlorine")-peak)<.0001,
                "discarded glass must not duplicate gas burst");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeBurstScalesWithContentsAndSparesNonvolatileFluids(GameTestHelper helper) {
        var level=helper.getLevel();
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        var half=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                filled(new FluidStack(CbcGcModFluids.CHLORINE.get(),125)));
        half.setOnGround(true);
        CbcGcTestTubeSpills.shatterOnLanding(level,half);
        float peak=net.mcreator.cbcgc.fluid.CbcGcGasField.concentrationForTest(level,pos.above(),"chlorine");
        helper.assertTrue(Math.abs(peak-.325F)<.001,"half tube must release half peak concentration");
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        var detergent=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,
                filled(new FluidStack(CbcGcModFluids.DETERGENT.get(),250)));
        detergent.setOnGround(true);
        CbcGcTestTubeSpills.shatterOnLanding(level,detergent);
        helper.assertTrue(net.mcreator.cbcgc.fluid.CbcGcGasField.concentrationForTest(level,pos.above(),"detergent")==0,
                "nonvolatile contents must not acquire gas emission");
        helper.succeed();
    }
    private static ItemStack filled(FluidStack fluid) {
        ItemStack tube = new ItemStack(CbcGcModItems.TEST_TUBE.get());
        CbcGcTestTubeItem.handler(tube).fill(fluid,FluidAction.EXECUTE);
        return tube;
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeCapabilityStoresAndCopiesFluid(GameTestHelper helper) {
        ItemStack tube = new ItemStack(CbcGcModItems.TEST_TUBE.get());
        var handler=tube.getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(handler!=null,"standard item fluid capability must be registered");
        helper.assertValueEqual(tube.getMaxStackSize(),1,"equipment stays single even when a recipe produces two units");
        FluidStack water=new FluidStack(Fluids.WATER,1000);
        water.set(DataComponents.CUSTOM_NAME,Component.literal("trace reagent"));
        helper.assertValueEqual(handler.fill(water,FluidAction.SIMULATE),250,"capacity is 250 mB");
        helper.assertTrue(CbcGcTestTubeItem.fluid(tube).isEmpty(),"simulation must not fill tube");
        helper.assertValueEqual(handler.fill(water,FluidAction.EXECUTE),250,"only 250 mB fits");
        helper.assertValueEqual(tube.getMaxStackSize(),1,"filled tubes must not stack");
        helper.assertValueEqual(handler.fill(new FluidStack(Fluids.LAVA,250),FluidAction.EXECUTE),0,"no fluid mixing");
        ItemStack snapshot=tube.copy();
        var encoded=tube.save(helper.getLevel().registryAccess());
        var decoded=ItemStack.parse(helper.getLevel().registryAccess(),encoded).orElseThrow();
        helper.assertTrue(FluidStack.isSameFluidSameComponents(CbcGcTestTubeItem.fluid(decoded),water),
                "contents and fluid components must survive serialization");
        handler.drain(100,FluidAction.EXECUTE);
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(tube).getAmount(),150,"actual item must drain");
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(snapshot).getAmount(),250,"slot snapshot must not be mutated");
        handler.drain(1000,FluidAction.EXECUTE);
        helper.assertTrue(CbcGcTestTubeItem.fluid(tube).isEmpty(),"drained tube must be reusable");
        helper.assertValueEqual(tube.getMaxStackSize(),1,"draining does not expose contamination through stacking");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeWorksWithCreateFillingAndEmptying(GameTestHelper helper) {
        var level=helper.getLevel();
        var empty=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        var fluid=new FluidStack(CbcGcModFluids.CHLORINE.get(),1000);
        helper.assertTrue(com.simibubi.create.content.fluids.transfer.GenericItemFilling.canItemBeFilled(level,empty),
                "Create Spout must accept empty tube");
        helper.assertValueEqual(com.simibubi.create.content.fluids.transfer.GenericItemFilling.getRequiredAmountForItem(level,empty,fluid),250,
                "Spout must consume only a quarter bucket");
        var full=com.simibubi.create.content.fluids.transfer.GenericItemFilling.fillItem(level,250,empty,fluid);
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(full).getAmount(),250,"Spout must return filled tube");
        var result=com.simibubi.create.content.fluids.transfer.GenericItemEmptying.emptyItem(level,full,false);
        helper.assertValueEqual(result.getFirst().getAmount(),250,"drain must recover 250 mB");
        helper.assertTrue(CbcGcTestTubeItem.fluid(result.getSecond()).isEmpty(),"drain must return empty glass tube");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeSpillsVanillaAndAllModFluidsWithoutSource(GameTestHelper helper) {
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        var level=helper.getLevel();
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        int checked=0;
        for(var fluid:BuiltInRegistries.FLUID) {
            var id=BuiltInRegistries.FLUID.getKey(fluid);
            if (!(fluid instanceof FlowingFluid) || !fluid.defaultFluidState().isSource()) continue;
            if (!id.getNamespace().equals("cbc_gc") && fluid!=Fluids.WATER && fluid!=Fluids.LAVA) continue;
            level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
            helper.assertTrue(CbcGcTestTubeSpills.placeFlowing(level,pos,new FluidStack(fluid,250)),"must spill " + id);
            var placed=level.getFluidState(pos);
            helper.assertFalse(placed.isEmpty() || placed.isSource(),"must place flowing, not a source: " + id);
            helper.assertTrue(fluid.isSame(placed.getType()),"spilled fluid identity must be preserved: " + id);
            helper.assertValueEqual(placed.getAmount(),2,"250 mB must make a low 2/8 flow");
            checked++;
        }
        helper.assertTrue(checked>=52,"water, lava and all 50 mod liquids must be covered");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeShattersOnlyOnceAndOnlyWhenFilledAndGrounded(GameTestHelper helper) {
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        var level=helper.getLevel();
        level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
        var item=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,filled(new FluidStack(Fluids.WATER,250)));
        helper.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(level,item),"airborne tube must not shatter");
        item.setOnGround(true);
        helper.assertTrue(CbcGcTestTubeSpills.shatterOnLanding(level,item),"filled grounded tube must shatter");
        helper.assertFalse(item.isAlive(),"broken glass must be consumed");
        helper.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(level,item),"cannot spill twice");
        var empty=new ItemEntity(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        empty.setOnGround(true);
        helper.assertFalse(CbcGcTestTubeSpills.shatterOnLanding(level,empty),"empty tube is a normal item");
        helper.assertTrue(empty.isAlive(),"empty glass must remain available for pickup");
        helper.succeed();
    }

    private static AABB floor(GameTestHelper helper) {
        for(int x=1;x<=7;x++) for(int z=1;z<=7;z++) helper.setBlock(new BlockPos(x,1,z),Blocks.STONE);
        return new AABB(helper.absolutePos(new BlockPos(0,1,0))).expandTowards(8,4,8);
    }

    private static void awaitSpill(GameTestHelper helper, AABB area) {
        helper.succeedWhen(()-> {
            var items=helper.getLevel().getEntitiesOfClass(ItemEntity.class,area,
                    item->item.getItem().getItem() instanceof CbcGcTestTubeItem);
            helper.assertTrue(items.isEmpty(),"tube must disappear on landing");
            boolean found=false;
            for(BlockPos p:BlockPos.betweenClosed(BlockPos.containing(area.minX,area.minY,area.minZ),
                    BlockPos.containing(area.maxX,area.maxY,area.maxZ))) {
                var fluid=helper.getLevel().getFluidState(p);
                helper.assertFalse(fluid.isSource(),"falling test tube must never create source");
                found|=!fluid.isEmpty();
            }
            helper.assertTrue(found,"landing must release contained fluid");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void tubeDroppedFromBrokenChestSpills(GameTestHelper helper) {
        var area=floor(helper);
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        helper.getLevel().setBlock(pos,Blocks.CHEST.defaultBlockState(),3);
        var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)helper.getLevel().getBlockEntity(pos);
        chest.setItem(0,filled(new FluidStack(Fluids.WATER,250)));
        helper.getLevel().destroyBlock(pos,true);
        awaitSpill(helper,area);
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void tubeDroppedWithQSpills(GameTestHelper helper) {
        var area=floor(helper);
        // FakePlayer не логинится: CBC не отправляет сетевые payload несуществующему клиенту.
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"tube-q-test"));
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        player.setXRot(80);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,filled(new FluidStack(Fluids.WATER,250)));
        helper.assertTrue(player.drop(false),"Q must drop selected test tube");
        awaitSpill(helper,area);
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void tubeDroppedFromPlayerInventorySpills(GameTestHelper helper) {
        var area=floor(helper);
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"tube-death-test"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        player.getInventory().setItem(0,filled(new FluidStack(Fluids.WATER,250)));
        // У FakePlayer.die() намеренно пустой. Вызываем Inventory.dropAll(),
        // которым настоящий Player.dropEquipment выбрасывает инвентарь при смерти.
        player.getInventory().dropAll();
        var drops=helper.getLevel().getEntitiesOfClass(ItemEntity.class,area,
                item->item.getItem().getItem() instanceof CbcGcTestTubeItem);
        helper.assertValueEqual(drops.size(),1,"death inventory drop must create one filled tube");
        // Случайная горизонтальная скорость смерти иначе выбрасывает предмет
        // за пределы небольшой тестовой платформы; гравитация остаётся штатной.
        drops.forEach(item->item.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO));
        awaitSpill(helper,area);
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeSamplesWorldSourceOnRightClick(GameTestHelper helper) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"tube-fill-test"));
        var level=helper.getLevel();
        BlockPos source=helper.absolutePos(new BlockPos(4,2,4));
        level.setBlock(source,CbcGcModFluids.SULFURIC_ACID.get().defaultFluidState().createLegacyBlock(),3);
        player.setPos(source.getX()+.5,source.getY(),source.getZ()+2.5);
        player.setYRot(180);
        player.setXRot(30);
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        tube.setCount(2);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,tube);
        var hit=net.minecraft.world.item.Item.getPlayerPOVHitResult(level,player,net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY);
        var result=tube.getItem().use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND);
        ItemStack full=ItemStack.EMPTY;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            ItemStack candidate=player.getInventory().getItem(i);
            if (candidate.is(CbcGcModItems.TEST_TUBE.get()) && !CbcGcTestTubeItem.fluid(candidate).isEmpty()) full=candidate;
        }
        helper.assertValueEqual(player.getMainHandItem().getCount(),1,"world sampling must use only one empty tube");
        helper.assertTrue(CbcGcTestTubeItem.fluid(player.getMainHandItem()).isEmpty(),"remaining tube stays empty");
        helper.assertTrue(CbcGcTestTubeItem.fluid(full).is(CbcGcModFluids.SULFURIC_ACID.get()),
                "right click must fill targeted liquid: hit="+hit.getType()+" "+hit.getBlockPos()+" expected="+source
                        +" result="+result.getResult()+" fluid="+level.getFluidState(source));
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(full).getAmount(),250,"sample volume");
        helper.assertValueEqual(full.getMaxStackSize(),1,"filled sample from a stack must be nonstackable");
        helper.assertTrue(level.getFluidState(source).isEmpty(),"sampling must not duplicate a finite world source");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeStackFillsOneFromTank(GameTestHelper helper) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"tube-tank-test"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand,new ItemStack(CbcGcModItems.TEST_TUBE.get(),2));
        var tank=new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
        tank.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
        helper.assertTrue(net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player,hand,tank),
                "tank interaction must split empty stack");
        helper.assertValueEqual(tank.getFluidAmount(),750,"tank must lose exactly 250 mB");
        helper.assertValueEqual(player.getMainHandItem().getCount(),1,"one empty tube remains in hand");
        helper.assertTrue(CbcGcTestTubeItem.fluid(player.getMainHandItem()).isEmpty(),"remaining tube stays empty");
        int filled=0;
        for(int i=0;i<player.getInventory().getContainerSize();i++) {
            ItemStack candidate=player.getInventory().getItem(i);
            if (!candidate.is(CbcGcModItems.TEST_TUBE.get()) || CbcGcTestTubeItem.fluid(candidate).isEmpty()) continue;
            filled+=candidate.getCount();
            helper.assertValueEqual(candidate.getMaxStackSize(),1,"filled tank sample is nonstackable");
            helper.assertValueEqual(CbcGcTestTubeItem.fluid(candidate).getAmount(),250,"tank sample volume");
        }
        helper.assertValueEqual(filled,1,"exactly one filled tube must enter inventory");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void testTubeRecipeProducesTwoEmptyTubes(GameTestHelper helper) {
        var recipe=helper.getLevel().getRecipeManager().byKey(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc","test_tube"));
        helper.assertTrue(recipe.isPresent(),"two-tube recipe must load without strict stack-size error");
        ItemStack result=recipe.orElseThrow().value().getResultItem(helper.getLevel().registryAccess());
        helper.assertValueEqual(result.getCount(),2,"recipe must produce two tubes");
        helper.assertTrue(CbcGcTestTubeItem.fluid(result).isEmpty(),"recipe must not generate reagents");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeSpillDoesNotOverwriteStorageOrExistingFluid(GameTestHelper helper) {
        BlockPos pos=helper.absolutePos(new BlockPos(4,2,4));
        var level=helper.getLevel();
        level.setBlock(pos,Blocks.CHEST.defaultBlockState(),3);
        level.setBlock(pos.above(),Blocks.STONE.defaultBlockState(),3);
        helper.assertFalse(CbcGcTestTubeSpills.placeFlowing(level,pos,new FluidStack(Fluids.WATER,250)),"blocked spill must fail");
        helper.assertTrue(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity,
                "storage must not be destroyed");
        level.setBlock(pos,Blocks.WATER.defaultBlockState(),3);
        helper.assertFalse(CbcGcTestTubeSpills.placeFlowing(level,pos,new FluidStack(Fluids.LAVA,250)),"existing liquid must not be replaced");
        helper.assertTrue(level.getFluidState(pos).isSource(),"pre-existing source must be left untouched");
        helper.succeed();
    }
}
