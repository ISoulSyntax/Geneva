package net.mcreator.cbcgc.gametest;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.block.entity.CbcGcImmuneStationBlockEntity;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu;
import net.mcreator.cbcgc.network.CbcGcFormulaPayload;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcImmuneStationGameTests {
    private record Setup(CbcGcImmuneStationBlockEntity be,ServerPlayer player,CbcGcImmuneStationMenu menu,CbcGcImmuneData store) {}
    private static Setup setup(GameTestHelper h) {
        var pos=new BlockPos(4,1,4);
        h.setBlock(pos,CbcGcModBlocks.IMMUNE_STATION.get().defaultBlockState());
        var be=(CbcGcImmuneStationBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(pos));
        var player=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"immune"));
        player.setPos(be.getBlockPos().getX()+.5,be.getBlockPos().getY()+1,be.getBlockPos().getZ()+.5);
        var menu=new CbcGcImmuneStationMenu(8,player.getInventory(),be);player.containerMenu=menu;
        return new Setup(be,player,menu,CbcGcImmuneData.get(h.getLevel()));
    }
    private static void supply(Setup f,CbcGcImmuneFormula recipe) {
        for(int i=1;i<=3;i++)f.be.setItem(i,recipe.ingredient(i));
    }
    private static void inject(GameTestHelper h,Setup f) {
        var ampoule=f.be.removeItem(4,1);var dose=CbcGcImmuneDose.get(ampoule);
        var syringe=new ItemStack(CbcGcModItems.SYRINGE.get());
        var p=f.player;
        p.getCooldowns().removeCooldown(syringe.getItem());
        p.setItemInHand(InteractionHand.MAIN_HAND,syringe);p.setItemInHand(InteractionHand.OFF_HAND,ampoule);
        syringe.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);
        h.assertTrue(ampoule.isEmpty() && dose!=null && dose.equals(CbcGcImmuneDose.get(syringe)),"sealed dose transferred");
        var restored=ItemStack.parse(p.registryAccess(),syringe.save(p.registryAccess())).orElseThrow();
        p.setItemInHand(InteractionHand.MAIN_HAND,restored);p.setShiftKeyDown(true);
        restored.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);
        h.assertTrue(!CbcGcSyringePathogens.filled(restored) && restored.is(CbcGcModItems.SYRINGE),"same empty syringe");
    }
    private static void report(Setup f,UUID... ids) {
        for(var id:ids)f.store.registerNewStrain(id);
        var donor=UUID.randomUUID();
        var blood=new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),donor,"Donor",0xAB1030,1,
                Optional.of(f.store.capture(donor,List.of(ids))));
        f.be.setItem(0,CbcGcMedicalReport.create(blood,f.store.analyze(blood).orElseThrow()));
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void serumUsesSecondEntryPersistsPaidWorkAndCuresOnlyAfterFiveMinutes(GameTestHelper h) {
        var f=setup(h);var first=UUID.randomUUID();var second=UUID.randomUUID();
        report(f,first,second);supply(f,CbcGcImmuneFormula.SERUM);
        int mask=f.store.strainCode(second).orElseThrow().stream().mapToInt(i->1<<i).sum();
        h.assertFalse(f.menu.start(f.player,new CbcGcFormulaPayload(8,UUID.randomUUID(),mask)),"foreign target");
        h.assertFalse(f.menu.start(f.player,new CbcGcFormulaPayload(8,first,1<<25)),"outside grid");
        var order=new CbcGcFormulaPayload(8,second,mask);
        h.assertTrue(f.menu.start(f.player,order) && !f.menu.start(f.player,order),"one paid run");
        var reg=h.getLevel().registryAccess();
        var tag=f.be.getUpdateTag(reg);
        h.assertFalse(tag.contains("Target") || tag.contains("Selection") || tag.contains("Items"),"private selection");
        f.be.setSpeed(256);f.be.serverTick();
        f.be.loadWithComponents(f.be.saveWithoutMetadata(reg),reg);f.be.setSpeed(0);f.be.serverTick();
        h.assertTrue(f.menu.progress()==1 && f.menu.total()==2400 && f.be.removeItem(0,1).isEmpty(),"locked and paused");
        f.be.setSpeed(256);for(int i=1;i<2400;i++)f.be.serverTick();
        var dose=CbcGcImmuneDose.get(f.be.getItem(4));
        h.assertTrue(dose!=null && dose.target().equals(second) && !f.be.getItem(0).isEmpty(),"second target and sheet retained");
        long now=System.currentTimeMillis();var rows=new ListTag();
        var bp=CbcGcPathogenBlueprint.parse("chassis=genome:dsdna,capsid:brick,envelope:naked,surface:classic;modules=cough:1").orElseThrow();
        for(var id:List.of(first,second))rows.add(CbcGcInfection.create(id,bp,now).save());
        f.player.getPersistentData().put(CbcGcInfections.KEY,rows);
        inject(h,f);
        h.assertTrue(CbcGcImmuneData.infectionMultiplier(f.player,second)==0,"immediate shield");
        f.store.tickImmunity(f.player.getUUID(),List.of(),298000);
        CbcGcInfections.tick(f.player,now,20);
        h.assertTrue(CbcGcInfections.list(f.player,now).size()==2,"not premature");
        CbcGcInfections.tick(f.player,now,20);
        var remaining=CbcGcInfections.list(f.player,now);
        h.assertTrue(remaining.size()==1 && remaining.getFirst().strainId().equals(first),"only the selected entry cleared");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void missStillCostsResourcesAndProducesAnInjectableAmpoule(GameTestHelper h) {
        var f=setup(h);var id=UUID.randomUUID();report(f,id);supply(f,CbcGcImmuneFormula.SERUM);
        var secret=f.store.strainCode(id).orElseThrow();
        int mask=java.util.stream.IntStream.range(0,25).filter(i->!secret.contains(i)).limit(5).map(i->1<<i).sum();
        h.assertTrue(f.menu.start(f.player,new CbcGcFormulaPayload(8,id,mask)),"miss accepted");
        for(int i=1;i<=3;i++)h.assertTrue(f.be.getItem(i).isEmpty(),"same debit");
        f.be.setSpeed(256);for(int i=0;i<2400;i++)f.be.serverTick();
        var item=f.be.getItem(4);
        h.assertTrue(item.is(CbcGcModItems.SERUM_AMPOULE) && !item.save(f.player.registryAccess()).toString().contains("Rank"),"opaque miss");
        inject(h,f);
        h.assertFalse(CbcGcImmuneData.symptomsSuppressed(f.player,id),"zero shared pairs");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void vaccineDebitsGridCoordinatesAndLastsTwelveHoursOnline(GameTestHelper h) {
        var f=setup(h);var id=f.player.getUUID();
        var innate=f.store.playerCode(id);
        int pair=java.util.stream.IntStream.range(12,25).filter(i->!innate.contains(i)).findFirst().orElseThrow();
        var order=new CbcGcFormulaPayload(8,Util.NIL_UUID,1<<pair);
        supply(f,new CbcGcImmuneFormula(0));
        h.assertFalse(f.menu.start(f.player,order),"insufficient kits");
        supply(f,new CbcGcImmuneFormula(pair));
        h.assertTrue(f.menu.start(f.player,order) && f.menu.total()==3600,"no report required");
        f.be.setSpeed(-128);for(int i=0;i<7199;i++)f.be.serverTick();
        h.assertTrue(f.be.working() && f.be.getItem(4).isEmpty(),"half speed takes twice as long in reverse");
        f.be.serverTick();
        inject(h,f);f.store.death(id);
        h.assertTrue(f.store.vaccineTimers(id).get(pair)==43_200_000L && f.store.displayedCode(id).contains(pair),"survives death");
        f.store.tickImmunity(id,List.of(),43_200_000L);
        h.assertTrue(f.store.displayedCode(id).equals(innate),"expiry leaves original code");
        h.succeed();
    }
}
