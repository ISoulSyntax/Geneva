package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.config.CbcGcBioConfig;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcSyringeSkillGameTests {
    private static Player user(GameTestHelper h,int count) {
        var p=h.makeMockPlayer(GameType.SURVIVAL); var at=h.absolutePos(new BlockPos(4,1,2));
        p.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        p.getPersistentData().putInt(CbcGcSyringeSkill.COUNT,count); return p;
    }
    private static CbcGcSyringeItem syringe() { return (CbcGcSyringeItem)CbcGcModItems.SYRINGE.get(); }
    private static void painlessRoll(GameTestHelper h) {
        // Seed only this fixture's server roll; no production-only test branch or RNG bypass.
        for(long seed=0;seed<1000;seed++) if(net.minecraft.util.RandomSource.create(seed).nextInt(100)>=10) {
            h.getLevel().random.setSeed(seed); return;
        }
        throw new AssertionError("No painless seed");
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void skillUsesApprovedThresholdsAndDamageEndpoints(GameTestHelper h) {
        int[] thresholds={0,20,40,80,160,320};
        for(int i=0;i<thresholds.length;i++) {
            h.assertValueEqual(CbcGcSyringeSkill.level(thresholds[i]),i,"approved level threshold");
            if(i>0) h.assertValueEqual(CbcGcSyringeSkill.level(thresholds[i]-1),i-1,"threshold is not reached early");
            if(i>0) h.assertTrue(CbcGcBioConfig.syringeDamageChance(i)<=CbcGcBioConfig.syringeDamageChance(i-1),"damage chances never increase");
        }
        h.assertValueEqual(CbcGcBioConfig.syringeDamageChance(0),100,"beginner always damages");
        h.assertValueEqual(CbcGcBioConfig.syringeDamageChance(5),10,"expert has ten percent damage chance");
        var random=net.minecraft.util.RandomSource.create(7); int hurt=0;
        for(int i=0;i<10000;i++) if(CbcGcSyringeSkill.shouldDamage(320,random)) hurt++;
        h.assertTrue(hurt>800 && hurt<1200,"seeded expert rolls follow ten percent");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void successfulMobDrawAddsSkillButRepeatedDonorDoesNot(GameTestHelper h) {
        var p=user(h,19); var donor=h.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true);
        h.assertTrue(syringe().draw(p,donor,InteractionHand.MAIN_HAND).consumesAction(),"valid mob blood draw");
        h.assertValueEqual(CbcGcSyringeSkill.count(p),20,"successful draw reaches next threshold");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        p.getCooldowns().removeCooldown(CbcGcModItems.SYRINGE.get());
        h.assertTrue(syringe().draw(p,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"same mob cannot farm skill");
        h.assertValueEqual(CbcGcSyringeSkill.count(p),20,"rejected draw grants no skill");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void playerAndSelfBloodNeverTrainSkill(GameTestHelper h) {
        var p=user(h,0);
        h.assertTrue(syringe().draw(p,p,InteractionHand.MAIN_HAND).consumesAction(),"self sampling still works");
        h.assertValueEqual(CbcGcSyringeSkill.count(p),0,"self blood never trains skill");
        var collector=user(h,0);
        var donor=user(h,0); var at=h.absolutePos(new BlockPos(4,1,4));
        donor.setPos(at.getX()+.5,at.getY(),at.getZ()+.5);
        boolean pvp=h.getLevel().getServer().isPvpAllowed();
        try {
            h.getLevel().getServer().setPvpAllowed(true);
            h.assertTrue(syringe().draw(collector,donor,InteractionHand.MAIN_HAND).consumesAction(),"other player's donation works");
            h.assertValueEqual(CbcGcSyringeSkill.count(collector),0,"player donor never trains collector");
        } finally { h.getLevel().getServer().setPvpAllowed(pvp); }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void painlessDrawProducesBloodAndSkillWithoutDamageSideEffects(GameTestHelper h) {
        var p=user(h,320); var donor=h.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true);
        float health=donor.getHealth(); var movement=new net.minecraft.world.phys.Vec3(.1,0,.2); donor.setDeltaMovement(movement);
        int hurtTime=donor.invulnerableTime;
        painlessRoll(h);
        h.assertTrue(syringe().draw(p,donor,InteractionHand.MAIN_HAND).consumesAction(),"no-damage roll is a successful sample");
        h.assertTrue(donor.getHealth()==health && donor.getDeltaMovement().equals(movement)
                && donor.invulnerableTime==hurtTime,"painless draw causes no health, velocity or hurt-timer changes");
        h.assertTrue(CbcGcSyringeItem.sample(p.getMainHandItem())!=null && CbcGcBloodSampling.mobSampled(donor),"actual sample and one-donation flag still produced");
        h.assertValueEqual(CbcGcSyringeSkill.count(p),321,"painless success also grants one skill use");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void painlessDrawHonorsImmunityAndIncomingProtection(GameTestHelper h) {
        var p=user(h,320); var donor=h.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true); donor.setInvulnerable(true);
        painlessRoll(h);
        h.assertTrue(syringe().draw(p,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"painless roll cannot bypass invulnerability");
        donor.setInvulnerable(false);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> protection=event->{
            if(event.getEntity()==donor) event.setCanceled(true);
        };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS; bus.addListener(protection);
        try {
            painlessRoll(h);
            h.assertTrue(syringe().draw(p,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"cancellable protection denies painless sampling");
        } finally { bus.unregister(protection); }
        h.assertValueEqual(CbcGcSyringeSkill.count(p),320,"denied sample grants no skill");
        h.assertTrue(CbcGcSyringeItem.sample(p.getMainHandItem())==null && !CbcGcBloodSampling.mobSampled(donor),"protection preserves syringe and donor's sample");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void skillSurvivesCloneAndSaturatesWithoutOverflow(GameTestHelper h) {
        var old=user(h,160);
        var copy=user(h,0);
        CbcGcSyringeSkill.clone(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(copy,old,true));
        h.assertValueEqual(CbcGcSyringeSkill.count(copy),160,"death respawn keeps skill");
        var entity=h.spawn(EntityType.COW,new BlockPos(4,1,4));
        copy.getPersistentData().putInt(CbcGcSyringeSkill.COUNT,Integer.MAX_VALUE);
        CbcGcSyringeSkill.completed(copy,entity);
        h.assertValueEqual(CbcGcSyringeSkill.count(copy),Integer.MAX_VALUE,"counter cannot overflow into negative skill");
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            var payload=new net.mcreator.cbcgc.network.CbcGcSyringeSkillPayload(160);
            net.mcreator.cbcgc.network.CbcGcSyringeSkillPayload.STREAM_CODEC.encode(buffer,payload);
            h.assertValueEqual(net.mcreator.cbcgc.network.CbcGcSyringeSkillPayload.STREAM_CODEC.decode(buffer).count(),160,"server-to-client tooltip data roundtrips");
        } finally { buffer.release(); }
        h.succeed();
    }
}
