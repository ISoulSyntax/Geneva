package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcTestTubeItem;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcBioTubeGameTests {
    static void supplyArms(CbcGcBioWorkbenchBlockEntity be) {
        var recipe=net.mcreator.cbcgc.menu.WorkbenchReagent.forType(be.getPathogenType());
        for(int i=0;i<recipe.size();i++)be.setItem(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i,recipe.get(i).displayTube());
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void receiverFillsInPourOrderAndMixesPigmentsByVolume(GameTestHelper helper) {
        int[] colors={0xFFFF00,0x0000FF,0xFF0000};
        float[] volumes={250,250,0};
        var empty=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(.1F,colors,volumes);
        helper.assertTrue(empty.fill()==0,"receiver stays empty before first stream");
        var first=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(.25F,colors,volumes);
        helper.assertTrue((first.color()&0xFFFFFF)==0xFFFF00,"first pour retains actual yellow color");
        helper.assertTrue(Math.abs(first.fill()-.5F)<.001,"one of two equal portions fills half receiver");
        var partial=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(1.55F/3,colors,volumes);
        helper.assertTrue(partial.amount()>250 && partial.amount()<500,"next pour fills gradually");
        helper.assertTrue(partial.color()!=first.color(),"color changes during next pour, not only at its end");
        var green=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(1,colors,volumes);
        helper.assertTrue(((green.color()>>8)&255)>((green.color()>>16)&255)+50
                && ((green.color()>>8)&255)>(green.color()&255)+50,"yellow and blue pigments mix to green");
        helper.assertTrue(green.fill()==1,"receiver reaches full after all available liquid");
        var purple=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(1,new int[]{0xFF0000,0x0000FF,0},volumes);
        helper.assertTrue(((purple.color()>>16)&255)>80 && (purple.color()&255)>80
                && ((purple.color()>>8)&255)<30,"red and blue mix to purple");
        var weighted=net.mcreator.cbcgc.bio.CbcGcBioMixture.at(1,colors,new float[]{250,25,0});
        helper.assertTrue(weighted.color()!=green.color(),"small portion must not count as a full equal portion");
        helper.assertTrue(net.mcreator.cbcgc.bio.CbcGcBioMixture.at(.5F,colors,volumes)
                .equals(net.mcreator.cbcgc.bio.CbcGcBioMixture.at(.5F,colors,volumes)),"paused progress preserves level and color");
        helper.assertTrue(net.mcreator.cbcgc.bio.CbcGcBioMixture.at(1,colors,new float[3]).fill()==0,
                "empty tubes must not generate visual liquid");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void bioArmsStirBehindUprightTubesWithMovingSupports(GameTestHelper helper) {
        for(int i=0;i<3;i++) {
            var idle=net.mcreator.cbcgc.bio.CbcGcBioArmKinematics.pose(i,0,false);
            helper.assertTrue(idle.tilt()==0,"inserted resting tubes must be vertical");
            var direction=new org.joml.Vector3f(idle.shoulder()).sub(idle.base());
            float lean=(float)Math.toDegrees(Math.atan2(Math.hypot(direction.x,direction.z),direction.y));
            helper.assertTrue(Math.abs(lean-18)<.01,"short supports must lean outwards by 18 degrees");
            helper.assertTrue(direction.length()<9.01,"supports must be shortened");
            var a=net.mcreator.cbcgc.bio.CbcGcBioArmKinematics.pose(i,.15F,true);
            var b=net.mcreator.cbcgc.bio.CbcGcBioArmKinematics.pose(i,.16F,true);
            helper.assertTrue(a.shoulder().distance(b.shoulder())>.01,"supports must participate in animation");
            helper.assertTrue(a.elbow().distance(b.elbow())>.01,"elbows must move independently");
            if(i>0) {
                helper.assertTrue(a.center().y>idle.center().y+1,"waiting arms lift their tubes");
                helper.assertTrue(a.center().distance(b.center())>.01,"waiting arms must stir, not stand idle");
            }
            helper.assertTrue(a.wrist().z>a.center().z+1,"hand approaches from behind");
            helper.assertTrue(a.wrist().y==a.center().y,"grip sits at tube midpoint, not mouth");
            helper.assertTrue(a.equals(net.mcreator.cbcgc.bio.CbcGcBioArmKinematics.pose(i,.15F,true)),
                    "same stopped progress must preserve the entire pose");
            for(int tick=0;tick<=200;tick++) {
                var pose=net.mcreator.cbcgc.bio.CbcGcBioArmKinematics.pose(i,tick/200F,true);
                helper.assertTrue(pose.center().isFinite() && pose.elbow().isFinite(),"no invalid segment orientations");
                if(pose.pouring()) {
                    if(i<2)helper.assertTrue((pose.center().x-8)*(idle.center().x-8)>0,"side grippers do not cross over the receiver");
                    helper.assertTrue(Math.abs(pose.mouth().x-8)<.001,"tilted mouth must align with receiver");
                    helper.assertTrue(Math.abs(pose.mouth().y-26.5)<.001,"pour must pivot around actual mouth");
                }
            }
        }
        // NONE adds no inherited FIXED Y=180 mirror: explicit +45 makes the sprite axis vertical.
        var axis=new org.joml.Vector3f(1,1,0).rotateZ((float)Math.PI/4);
        helper.assertTrue(Math.abs(axis.x)<.0001 && axis.y>0,"diagonal sprite becomes upright without FIXED mirror");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubesSurviveSaveAndRendererUpdatePacket(GameTestHelper helper) {
        var state=CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState();
        var be=new CbcGcBioWorkbenchBlockEntity(helper.absolutePos(new BlockPos(4,1,4)),state);
        var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        CbcGcTestTubeItem.handler(tube).fill(new FluidStack(Fluids.WATER,175),FluidAction.EXECUTE);
        be.setItem(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST,tube);
        be.setItem(CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        var copy=new CbcGcBioWorkbenchBlockEntity(be.getBlockPos(),state);
        var packet=be.getUpdateTag(helper.getLevel().registryAccess());
        helper.assertFalse(packet.getAllKeys().stream().anyMatch(k->k.startsWith("Planned") || k.startsWith("Workspace")),
                "render updates omit server-only plans");
        copy.handleUpdateTag(packet,helper.getLevel().registryAccess());
        helper.assertValueEqual(copy.getContainerSize(),CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE,"physical inventory size must persist");
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(copy.getItem(5)).getAmount(),175,"renderer packet preserves real liquid");
        helper.assertTrue(copy.getItem(8).is(CbcGcModItems.TEST_TUBE.get()),"receiver tube must survive save");
        copy.removeItem(5,1);
        helper.assertTrue(copy.getItem(5).isEmpty(),"removing tube removes visible item");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tubeMenuSplitsStacksAndRestrictsReceiver(GameTestHelper helper) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bio-tube-menu"));
        var be=new CbcGcBioWorkbenchBlockEntity(helper.absolutePos(new BlockPos(4,1,4)),
                CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var menu=new CbcGcBioWorkbenchMenu(1,player.getInventory(),be);
        player.getInventory().setItem(9,new ItemStack(CbcGcModItems.TEST_TUBE.get(),6));
        for(int i=0;i<4;i++) menu.quickMoveStack(player,CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE);
        for(int slot=5;slot<8;slot++)helper.assertTrue(be.getItem(slot).isEmpty() && menu.getSlot(slot).isActive(),"empty tubes cannot occupy a reagent holder");
        helper.assertValueEqual(be.getItem(8).getCount(),1,"shift-click targets the actual receiver");
        helper.assertValueEqual(player.getInventory().getItem(9).getCount(),5,"shift-click must not lose excess tubes");
        var filled=new ItemStack(CbcGcModItems.TEST_TUBE.get());
        CbcGcTestTubeItem.handler(filled).fill(new FluidStack(net.mcreator.cbcgc.init.CbcGcModFluids.APPLE_JUICE.get(),250),FluidAction.EXECUTE);
        helper.assertTrue(menu.getSlot(6).mayPlace(filled) && be.canPlaceItem(6,filled),"second arm accepts apple juice");
        helper.assertFalse(menu.getSlot(5).mayPlace(filled) || be.canPlaceItem(5,filled),"wrong arm rejected");
        helper.assertFalse(menu.getSlot(8).mayPlace(filled),"pathogen receiver requires empty tube");
        helper.assertFalse(menu.getSlot(5).mayPlace(new ItemStack(net.minecraft.world.item.Items.STONE)),"not a generic inventory slot");
        be.removeItem(8,1);
        player.getInventory().setItem(10,filled);
        menu.quickMoveStack(player,CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE+1);
        helper.assertTrue(be.getItem(8).isEmpty() && player.getInventory().getItem(10).isEmpty(),"filled tube skips empty receiver");
        be.createMenu(2,player.getInventory(),player);
        be.createMenu(3,player.getInventory(),player);
        helper.assertValueEqual(CbcGcTestTubeItem.fluid(be.getItem(6)).getAmount(),250,"reopening leaves the filled tube in its arm");
        var recipes=new java.util.HashSet<java.util.List<net.mcreator.cbcgc.menu.WorkbenchReagent>>();
        for(var type:net.mcreator.cbcgc.bio.CbcGcPathogenType.values()) {
            be.setPathogenType(type.index());
            helper.assertTrue(recipes.add(menu.reagents()),"each type has a different recipe");
            for(int i=0;i<3;i++) {
                var sample=menu.reagents().get(i).displayTube();
                helper.assertTrue(menu.getSlot(i+5).mayPlace(sample) && be.canPlaceItem(i+5,sample),"server and menu agree on type");
                CbcGcTestTubeItem.handler(sample).drain(1,FluidAction.EXECUTE);
                helper.assertFalse(menu.getSlot(i+5).mayPlace(sample) || be.canPlaceItem(i+5,sample),"partial tubes rejected");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void synthesisProducesPathogenInsideActualTube(GameTestHelper helper) {
        BlockPos pos=new BlockPos(4,1,4);
        helper.setBlock(pos,CbcGcModBlocks.BIO_WORKBENCH.get().defaultBlockState());
        var be=(CbcGcBioWorkbenchBlockEntity)helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        be.setItem(8,new ItemStack(CbcGcModItems.TEST_TUBE.get()));
        for(int i=5;i<8;i++) {
            var tube=new ItemStack(CbcGcModItems.TEST_TUBE.get());
            CbcGcTestTubeItem.handler(tube).fill(new FluidStack(Fluids.WATER,250),FluidAction.EXECUTE);
            be.setItem(i,tube);
        }
        var nbt=be.saveWithoutMetadata(helper.getLevel().registryAccess());
        nbt.putInt("CraftProgress",199);
        nbt.putInt("CraftTotal",200);
        nbt.putInt("CraftResult",0);
        nbt.putBoolean("Crafting",true);
        nbt.putBoolean("PlannedSuccess",true);
        nbt.putString("PlannedConfig","fixture");
        nbt.putString("PlannedStrain",java.util.UUID.randomUUID().toString());
        be.loadWithComponents(nbt,helper.getLevel().registryAccess());
        helper.assertTrue(be.removeItem(5,1).isEmpty() && !be.canPlaceItem(6,be.getItem(5)),"working arms are locked");
        be.getData().set(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE,100);
        be.setSpeed(256);
        CbcGcBioWorkbenchBlockEntity.serverTick(helper.getLevel(),be.getBlockPos(),be.getBlockState(),be);
        var output=be.getItem(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT);
        helper.assertTrue(output.is(CbcGcModItems.TEST_TUBE.get()),"output must be our 2D tube");
        helper.assertTrue(output.has(CbcGcModDataComponents.STRAIN_ID.get()),"pathogen identity must live in tube");
        helper.assertTrue(output.has(CbcGcModDataComponents.PATHOGEN_CONFIG.get()),"genome must live in tube");
        helper.assertValueEqual(output.getMaxStackSize(),1,"pathogens never stack");
        helper.assertTrue(be.getItem(8).isEmpty(),"receiver transferred, not duplicated");
        for(int i=5;i<8;i++)helper.assertValueEqual(CbcGcTestTubeItem.fluid(be.getItem(i)).getAmount(),250,"legacy paid assembly does not charge new fluids");
        helper.assertValueEqual(CbcGcTestTubeItem.handler(output).fill(new FluidStack(Fluids.WATER,250),FluidAction.EXECUTE),0,
                "fluid must not overwrite pathogen");
        helper.succeed();
    }
}
