package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcTransmissionDebugGameTests {
    private static final String BODY="chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=";
    private static CbcGcBioTrace trace(String modules){return new CbcGcBioTrace(java.util.UUID.randomUUID(),BODY+modules,Long.MAX_VALUE);}
    private static final class Viewer extends net.neoforged.neoforge.common.util.FakePlayer {
        final java.util.List<Component> messages=new java.util.ArrayList<>();int sounds;Component hud;
        Viewer(ServerLevel level){super(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"bio-monitor"));setGameMode(GameType.SURVIVAL);}
        @Override public void sendSystemMessage(Component message){messages.add(message);}
        @Override public void displayClientMessage(Component message,boolean actionbar){if(actionbar)hud=message;else messages.add(message);}
        @Override public void playNotifySound(SoundEvent sound,SoundSource source,float volume,float pitch){sounds++;}
    }
    private static Viewer viewer(GameTestHelper h,LivingEntity source) {
        var p=new Viewer(h.getLevel());p.setPos(source.getX()+1,source.getY(),source.getZ());
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.TRANSMISSION_DEBUG.get()));return p;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void airForecastReflectsUvWithoutChangingExposureOrRollChance(GameTestHelper h) {
        long now=System.currentTimeMillis();var golem=h.spawn(EntityType.IRON_GOLEM,2,2,2);var trace=trace("air_transmission:3");
        CbcGcInfections.transmit(golem,trace.infection(now),now);CbcGcInfections.debugFinishIncubation(golem,now);
        var p=viewer(h,golem);p.tickCount=0;
        var infection=CbcGcInfections.list(golem,now).getFirst();
        var before=p.getPersistentData().getCompound(CbcGcTransmission.KEY).copy();
        var unlit=CbcGcTransmissionDebug.airStatus(p,golem,infection,0,now);
        var lamp=CbcGcUvLampGameTests.lamp(h,new net.minecraft.core.BlockPos(3,5,2),net.minecraft.world.level.block.state.properties.AttachFace.CEILING,net.minecraft.core.Direction.NORTH,now);
        var lit=CbcGcTransmissionDebug.airStatus(p,golem,infection,20,now);
        var plainArgs=((net.minecraft.network.chat.contents.TranslatableContents)unlit.getContents()).getArgs();
        var litArgs=((net.minecraft.network.chat.contents.TranslatableContents)lit.getContents()).getArgs();
        h.assertTrue(CbcGcUvLight.airMultiplier(p,20,now)==.5,"real lamp illuminates viewer");
        h.assertTrue(!plainArgs[3].equals(litArgs[3]),"ETA changes under UV");
        h.assertTrue(plainArgs[1].equals(litArgs[1]),"roll chance unchanged");
        h.assertTrue(before.equals(p.getPersistentData().getCompound(CbcGcTransmission.KEY)),"diagnostics remain read-only");
        h.assertTrue(CbcGcTransmissionDebug.airEta(0,0,0,1)==11 && CbcGcTransmissionDebug.airEta(0,0,0,.5)==25,"full and reduced dose rates");
        h.assertTrue(CbcGcTransmissionDebug.airEta(0,600,0,.5)==30,"cooldown can dominate ETA");
        lamp.refreshCharge(now+1_800_000);
        h.assertTrue(CbcGcUvLight.airMultiplier(p,40,now+1_800_000)==1,"expired lamp no longer changes forecast");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void incubationSkipIsPerStrainAndDoesNotSkipLatencyOrSymptomTimer(GameTestHelper h) {
        long now=System.currentTimeMillis();var source=h.spawn(EntityType.IRON_GOLEM,2,2,2);
        var active=trace("air_transmission:3");var latent=trace("air_transmission:3,latency:1");
        CbcGcInfections.transmit(source,active.infection(now),now);CbcGcInfections.transmit(source,latent.infection(now),now);
        h.assertValueEqual(CbcGcInfections.debugFinishIncubation(source,now),2,"finish both remaining incubations");
        for(var infection:CbcGcInfections.list(source,now)) {
            h.assertTrue(infection.snapshot(now).phase()==(infection.strainId().equals(active.strain())?CbcGcDiseaseCourse.Phase.ACTIVE:CbcGcDiseaseCourse.Phase.LATENT),"latency is preserved rather than skipped");
            h.assertValueEqual(infection.onlineTicksUntilCheck(),6000,"does not force a symptom check or reset its interval");
        }
        h.assertValueEqual(CbcGcInfections.debugFinishIncubation(source,now),0,"repeat click does not advance active disease");
        h.assertValueEqual(CbcGcInfections.debugFinishIncubation(h.spawn(EntityType.COW,4,2,2),now),0,"does not create infection on clean target");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void ironGolemAirReallyAccumulatesAndInfectsSurvivalWhileCreativeShowsReason(GameTestHelper h) {
        long now=System.currentTimeMillis();var golem=h.spawn(EntityType.IRON_GOLEM,2,2,2);var trace=trace("air_transmission:5");
        CbcGcInfections.transmit(golem,trace.infection(now),now);CbcGcInfections.debugFinishIncubation(golem,now);
        var p=viewer(h,golem);p.setGameMode(GameType.CREATIVE);
        CbcGcTransmissionEvents.process(p,0,now);
        h.assertTrue(p.getPersistentData().getCompound(CbcGcTransmission.KEY).isEmpty(),"creative has no exposure by design");
        h.assertTrue(CbcGcTransmissionDebug.eligibility(p).getString().contains("creative"),"diagnostics explicitly explain creative immunity");
        p.setGameMode(GameType.SURVIVAL);
        for(int tick=0;tick<=200;tick+=20){p.getRandom().setSeed(0);CbcGcTransmissionEvents.process(p,tick,now);}
        h.assertTrue(CbcGcTransmissionDebug.dose(p,trace.strain(),200)==100,"golem, not just livestock, delivers full airborne dose");
        h.assertFalse(CbcGcTransmission.has(p,trace.strain(),now),"failed first roll does not infect");
        for(int tick=220;tick<=800;tick+=20){p.getRandom().setSeed(4096);CbcGcTransmissionEvents.process(p,tick,now);}
        h.assertTrue(CbcGcTransmission.has(p,trace.strain(),now),"golem infects unprotected survival player on next successful roll");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void selectedTargetHudAndRealRollAndSymptomNotificationsAreHeldItemOnly(GameTestHelper h) {
        long now=System.currentTimeMillis();var golem=h.spawn(EntityType.IRON_GOLEM,2,2,2);var trace=trace("air_transmission:5,cough:1");
        CbcGcInfections.transmit(golem,trace.infection(now),now);
        var p=viewer(h,golem);h.getLevel().addFreshEntity(p);
        try {
            p.setGameMode(GameType.CREATIVE);CbcGcTransmissionDebug.select(p,golem,InteractionHand.MAIN_HAND);
            h.assertTrue(CbcGcTransmissionDebug.watched(p)==golem,"click selects exact target UUID");
            h.assertTrue(CbcGcTransmission.contagious(CbcGcInfections.list(golem,now).getFirst(),now),"authorized click actually finishes incubation");
            p.setGameMode(GameType.SURVIVAL);p.tickCount=10;CbcGcTransmissionDebug.tick(new net.neoforged.neoforge.event.tick.EntityTickEvent.Post(p));
            h.assertTrue(p.hud!=null,"held monitor shows actionbar countdown");
            int messages=p.messages.size(),sounds=p.sounds;
            CbcGcTransmission.immediate(p,trace,.25,now,.99);
            h.assertValueEqual(p.messages.size(),messages+1,"failed real roll emits one message");h.assertValueEqual(p.sounds,sounds+1,"failed real roll emits one sound");
            CbcGcTransmission.immediate(p,trace,.25,now,0);
            h.assertValueEqual(p.messages.size(),messages+2,"successful real roll emits one message too");
            var infection=CbcGcInfections.list(golem,now).getFirst();
            CbcGcTransmissionDebug.symptoms(new CbcGcSymptomCheckEvent(golem,infection,infection.snapshot(now)));
            h.assertValueEqual(p.messages.size(),messages+3,"selected mob symptom check notifies observer");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            CbcGcTransmissionDebug.symptoms(new CbcGcSymptomCheckEvent(golem,infection,infection.snapshot(now)));
            h.assertValueEqual(p.messages.size(),messages+3,"putting tool away silences monitoring");
        } finally {p.discard();}
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void inspectionDoesNotChangeDoseAndNonOperatorCannotSkipIncubation(GameTestHelper h) {
        long now=System.currentTimeMillis();var golem=h.spawn(EntityType.IRON_GOLEM,2,2,2);var trace=trace("air_transmission:3");
        CbcGcInfections.transmit(golem,trace.infection(now),now);var p=viewer(h,golem);
        CbcGcTransmissionDebug.select(p,golem,InteractionHand.MAIN_HAND);
        h.assertTrue(CbcGcInfections.list(golem,now).getFirst().snapshot(now).phase()==CbcGcDiseaseCourse.Phase.INCUBATION,"survival non-op cannot accelerate somebody's infection");
        CbcGcTransmission.dose(p,trace,CbcGcTransmission.Route.AIR,1,false,0,now,.99);
        var before=p.getPersistentData().getCompound(CbcGcTransmission.KEY).copy();
        for(int n=0;n<20;n++){CbcGcTransmissionDebug.report(p,golem);CbcGcTransmissionDebug.airStatus(p,golem,CbcGcInfections.list(golem,now).getFirst(),200,now);}
        h.assertTrue(before.equals(p.getPersistentData().getCompound(CbcGcTransmission.KEY)),"reading report cannot alter dose/cooldowns or roll chances");h.succeed();
    }
}
