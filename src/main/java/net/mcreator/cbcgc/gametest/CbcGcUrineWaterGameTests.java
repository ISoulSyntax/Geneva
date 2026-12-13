package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModFluids;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reproduction checks only; no changes to urine/water mechanics. */
@GameTestHolder("cbc_gc")
@PrefixGameTestTemplate(false)
public final class CbcGcUrineWaterGameTests {
    private static net.minecraft.server.level.ServerPlayer player(GameTestHelper h) {
        var player=net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"urine-procedure"));
        player.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(),false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        player.getInventory().clearContent();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUCKET,2));
        player.setShiftKeyDown(true);
        return player;
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=40)
    public static void urineCollectionConsumesOneBucketAndGivesOneOnServer(GameTestHelper h) {
        var player=player(h);
        net.mcreator.cbcgc.procedures.MilkUrineProcedure.execute(h.getLevel(),0,0,0,player);
        net.mcreator.cbcgc.procedures.MilkUrineProcedure.execute(h.getLevel(),0,0,0,player);
        h.assertValueEqual(player.getInventory().countItem(net.minecraft.world.item.Items.BUCKET),2,
                "no early debit during the delay");
        h.assertValueEqual(player.getInventory().countItem(CbcGcModItems.URINE_BUCKET.get()),0,
                "filled bucket is delayed");
        h.runAfterDelay(12,()->{
            try {
                h.assertValueEqual(player.getInventory().countItem(net.minecraft.world.item.Items.BUCKET),1,"only one debit");
                h.assertValueEqual(player.getInventory().countItem(CbcGcModItems.URINE_BUCKET.get()),1,
                        "one delayed filled bucket is given on the server");
            } finally { player.discard(); }
            h.succeed();
        });
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=40)
    public static void changedBucketSlotCancelsWithoutLoss(GameTestHelper h) {
        var player=player(h);
        net.mcreator.cbcgc.procedures.MilkUrineProcedure.execute(h.getLevel(),0,0,0,player);
        player.getInventory().selected=1;
        h.runAfterDelay(12,()->{
            try {
                h.assertValueEqual(player.getInventory().countItem(net.minecraft.world.item.Items.BUCKET),2,"refund not needed");
                h.assertValueEqual(player.getInventory().countItem(CbcGcModItems.URINE_BUCKET.get()),0,"no free item");
            } finally {player.discard();}
            h.succeed();
        });
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=40)
    public static void urineCollectionRejectsOffThreadCallsBeforeInventoryAndQueue(GameTestHelper h) {
        var player=player(h);
        java.util.concurrent.CompletableFuture.runAsync(()->{
            net.mcreator.cbcgc.procedures.MilkUrineProcedure.execute(h.getLevel(),0,0,0,player);
        }).join();
        h.assertValueEqual(player.getInventory().countItem(net.minecraft.world.item.Items.BUCKET),2,
                "off-thread invocation cannot consume inventory");
        h.runAfterDelay(12,()->{
            try {
                h.assertValueEqual(player.getInventory().countItem(CbcGcModItems.URINE_BUCKET.get()),0,
                        "off-thread invocation cannot enqueue a deferred reward");
            } finally { player.discard(); }
            h.succeed();
        });
    }

    private static void pool(GameTestHelper h) {
        for(int x=1;x<=5;x++)for(int z=1;z<=5;z++) {
            h.setBlock(new BlockPos(x,1,z),Blocks.STONE);
            h.setBlock(new BlockPos(x,2,z),Blocks.WATER);
        }
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=160)
    public static void urineBucketCanBeEmptiedIntoWaterWithoutServerCrash(GameTestHelper h) {
        pool(h);
        var target=h.absolutePos(new BlockPos(3,2,3));
        var bucket=(BucketItem)CbcGcModItems.URINE_BUCKET.get();
        h.assertTrue(bucket.emptyContents(null,h.getLevel(),target,null),"bucket can be emptied into a water source");
        h.assertTrue(h.getLevel().getFluidState(target).getType()==CbcGcModFluids.URINE.get(),
                "real bucket placement produces urine, not a skipped test");
        h.runAfterDelay(120,()->{
            h.assertTrue(!h.getLevel().getFluidState(target).isEmpty(),"placed fluid survives scheduled fluid ticks");
            h.succeed();
        });
    }

    @GameTest(templateNamespace="cbc_gc",template="empty",timeoutTicks=160)
    public static void urineFlowOntoWaterSurvivesScheduledAndRandomTicks(GameTestHelper h) {
        pool(h);
        var source=h.absolutePos(new BlockPos(3,3,3));
        h.getLevel().setBlockAndUpdate(source,CbcGcModBlocks.URINE.get().defaultBlockState());
        var block=h.getLevel().getBlockState(source);
        block.randomTick(h.getLevel(),source,h.getLevel().random);
        h.runAfterDelay(120,()->{
            h.assertTrue(h.getLevel().getFluidState(source).getType()==CbcGcModFluids.URINE.get(),
                    "urine source above water remains valid after fluid simulation");
            h.succeed();
        });
    }
}
