package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.weapon.CbcGcFlameCharring;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.*;
import java.util.function.Consumer;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcFlameEffectsGameTests {
    @GameTest(template="empty",timeoutTicks=40)
    public static void gasSpritesPreserveEveryAgentVaporColor(GameTestHelper helper) {
        for(var agent:net.mcreator.cbcgc.fluid.CbcGcCwaFluids.agents()) {
            if(agent.vapor()==null) continue;
            int rgb=net.mcreator.cbcgc.fluid.CbcGcGasMath.vaporColor(agent.effect().value().getColor(),55);
            int index=net.mcreator.cbcgc.particle.CbcGcVaporPalette.nearest(rgb);
            helper.assertTrue(net.mcreator.cbcgc.particle.CbcGcVaporPalette.color(index)==rgb,
                    "baked gas sprite must exactly preserve colour for "+agent.agentKey());
        }
        helper.succeed();
    }
    private static net.neoforged.neoforge.common.util.FakePlayer player(GameTestHelper helper) {
        return new net.neoforged.neoforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"char-test"));
    }
    private static BlockHitResult hit(BlockPos pos) { return new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false); }
    private static void configured(GameTestHelper helper,int threshold,Runnable action) {
        boolean enabled=CbcGcFlamethrowerConfig.charBlocks(); int ticks=CbcGcFlamethrowerConfig.charContactTicks();
        var rule=helper.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK); boolean fire=rule.get();
        try {
            rule.set(true,helper.getLevel().getServer());
            CbcGcFlamethrowerConfig.configure("charBlocks","true",false);
            CbcGcFlamethrowerConfig.configure("charContactTicks",Integer.toString(threshold),false);
            action.run();
        } finally {
            rule.set(fire,helper.getLevel().getServer());
            CbcGcFlamethrowerConfig.configure("charBlocks",Boolean.toString(enabled),false);
            CbcGcFlamethrowerConfig.configure("charContactTicks",Integer.toString(ticks),false);
        }
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameCharTargetsOnlyTimberAndPreservesAxis(GameTestHelper helper) {
        var log=Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,Direction.Axis.X);
        var result=CbcGcFlameCharring.result(log);
        helper.assertTrue(result.is(CbcGcModBlocks.CHARRED_LOG.get()) && result.getValue(RotatedPillarBlock.AXIS)==Direction.Axis.X,"charred log retains orientation");
        helper.assertTrue(CbcGcFlameCharring.result(Blocks.SPRUCE_PLANKS.defaultBlockState()).is(CbcGcModBlocks.CHARRED_PLANKS.get()),"planks char");
        for(var block:new Block[]{Blocks.STONE,Blocks.CHEST,Blocks.BEDROCK,Blocks.CRIMSON_PLANKS,Blocks.WARPED_STEM,
                CbcGcModBlocks.BIO_WORKBENCH.get(),CbcGcModBlocks.CHARRED_LOG.get()})
            helper.assertTrue(CbcGcFlameCharring.result(block.defaultBlockState())==null,"non timber/machines already charred are not replaced");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameCharRequiresDistinctContactTicks(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(3,1,3));
        var player=player(helper); var weapon=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        helper.setBlock(new BlockPos(3,1,3),Blocks.OAK_LOG);
        configured(helper,3,()-> {
            for(int i=0;i<20;i++) helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"same tick packets cannot accelerate charring");
        });
        helper.runAtTickTime(5,()->configured(helper,3,()->helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"second tick still uncharred")));
        helper.runAtTickTime(6,()->configured(helper,3,()-> {
            helper.assertTrue(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"third contact chars log");
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(CbcGcModBlocks.CHARRED_LOG.get()),"persistent charred block placed");
            helper.succeed();
        }));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameCharRespectsToggleAndFireRule(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(3,1,3)); helper.setBlock(new BlockPos(3,1,3),Blocks.OAK_PLANKS);
        var player=player(helper); var weapon=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        configured(helper,1,()-> {
            CbcGcFlamethrowerConfig.configure("charBlocks","false",false);
            helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"config disables block conversion");
            CbcGcFlamethrowerConfig.configure("charBlocks","true",false);
            var rule=helper.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK); boolean old=rule.get();
            try {
                rule.set(false,helper.getLevel().getServer());
                helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"doFireTick false disables conversion");
                helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.OAK_PLANKS),"block is unchanged");
            } finally { rule.set(old,helper.getLevel().getServer()); }
        });
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void flameCharHonorsBreakAndPlaceProtection(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(3,1,3)); helper.setBlock(new BlockPos(3,1,3),Blocks.OAK_LOG);
        var player=player(helper); var weapon=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        Consumer<BlockEvent.BreakEvent> denyBreak=event->{ if(event.getPos().equals(pos)) event.setCanceled(true); };
        Consumer<BlockEvent.EntityPlaceEvent> denyPlace=event->{ if(event.getPos().equals(pos)) event.setCanceled(true); };
        configured(helper,1,()-> {
            NeoForge.EVENT_BUS.addListener(denyBreak);
            try { helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"break protection blocks charring"); }
            finally { NeoForge.EVENT_BUS.unregister(denyBreak); }
            NeoForge.EVENT_BUS.addListener(denyPlace);
            try { helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"place protection restores snapshot"); }
            finally { NeoForge.EVENT_BUS.unregister(denyPlace); }
            helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.OAK_LOG),"protected block preserved");
            helper.assertTrue(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"same contact succeeds after protection listeners are removed");
        });
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=70)
    public static void flameCharHeatExpiresAndDoesNotTransferToNewBlock(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(3,1,3)); helper.setBlock(new BlockPos(3,1,3),Blocks.OAK_LOG);
        var player=player(helper); var weapon=new ItemStack(CbcGcModItems.FLAMETHROWER.get());
        configured(helper,2,()->CbcGcFlameCharring.contact(player,weapon,hit(pos)));
        helper.runAtTickTime(45,()->configured(helper,2,()-> {
            helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"old heat expires");
            helper.setBlock(new BlockPos(3,1,3),Blocks.BIRCH_LOG);
        }));
        helper.runAtTickTime(46,()->configured(helper,2,()-> {
            helper.assertFalse(CbcGcFlameCharring.contact(player,weapon,hit(pos)),"replacement block does not inherit prior heat");
            helper.succeed();
        }));
    }
}
