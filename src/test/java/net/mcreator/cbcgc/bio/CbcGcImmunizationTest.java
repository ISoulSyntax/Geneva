package net.mcreator.cbcgc.bio;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcImmunizationTest {
    private static final long MINUTE=60_000L;
    private final UUID player=UUID.randomUUID(),target=UUID.randomUUID(),other=UUID.randomUUID();
    private final List<Integer> base=List.of(0,1,2,3,4),code=List.of(0,5,6,9,10);
    private CompoundTag row(UUID id,List<Integer> values) {
        var row=new CompoundTag();row.putUUID("Id",id);row.putIntArray("Code",values);return row;
    }
    private CbcGcImmuneData store() {
        var root=new CompoundTag();var people=new ListTag();var targets=new ListTag();
        people.add(row(player,base));targets.add(row(target,code));targets.add(row(other,List.of(0,1,2,3)));
        root.put("Players",people);root.put("Strains",targets);return CbcGcImmuneData.load(root,null);
    }
    private CbcGcBloodSample sample(UUID id){
        return new CbcGcBloodSample(ResourceLocation.withDefaultNamespace("player"),player,"Alex",0xff0000,1,Optional.of(id));
    }
    @Test void overlapUsesStrongerPairWithoutErasingMemoryAndOldSheetsStayFrozen() {
        var data=store();
        data.acquired(player).tick(base,List.of(new CbcGcAcquiredImmunity.Exposure(target,1,code,20,1)),90*MINUTE);
        assertEquals(.3,data.protection(player,target),1e-8);
        var old=sample(data.capture(player,List.of(target)));
        data.vaccinate(player,5);data.vaccinate(player,6);
        assertEquals(.6,data.protection(player,target),1e-8);
        assertEquals(7,data.displayedCode(player).size());
        data.vaccinate(player,5);data.vaccinate(player,7);
        assertEquals(Set.of(5,7),data.vaccineTimers(player).keySet());
        data.death(player);
        data=CbcGcImmuneData.load(data.save(new CompoundTag(),null),null);
        assertEquals(.4,data.protection(player,target),1e-8);
        var report=data.analyze(old).orElseThrow().strains().getFirst();
        assertEquals(20,report.innatePercent().orElseThrow());assertEquals(30,report.protectionPercent().orElseThrow());
        data.tickImmunity(player,List.of(),720*MINUTE-1);
        assertEquals(2,data.vaccineTimers(player).size());
        data.tickImmunity(player,List.of(),1);
        assertTrue(data.vaccineTimers(player).isEmpty());
        assertTrue(data.protection(player,target)>.2 && data.protection(player,target)<.3);
    }
    @Test void ninePairsSurviveReloadAndMissingHistoricalBaselineIsNeverReconstructed() {
        var data=store();
        for(int id:List.of(5,6))data.acquired(player).tick(base,
                List.of(new CbcGcAcquiredImmunity.Exposure(UUID.randomUUID(),1,List.of(id),20,1)),180*MINUTE);
        data.vaccinate(player,7);data.vaccinate(player,8);
        var blood=sample(data.capture(player,List.of(target)));
        var saved=data.save(new CompoundTag(),null);
        var restored=CbcGcImmuneData.load(saved,null);
        assertEquals(9,restored.analyze(blood).orElseThrow().immuneCode().size());
        assertEquals(9,restored.displayedCode(player).size());
        var snapshot=saved.getList("BloodSnapshots",Tag.TAG_COMPOUND).getCompound(0);
        snapshot.getList("Strains",Tag.TAG_COMPOUND).getCompound(0).remove("Innate");
        snapshot.putIntArray("Code",base);
        assertTrue(CbcGcImmuneData.load(saved,null).analyze(blood).orElseThrow().strains().getFirst().innatePercent().isEmpty());
    }
    @Test void partialClocksDoNotCureOrStackAndDeathRemovesThem() {
        var catalog=Map.of(target,code);
        for(int rank=1;rank<=4;rank++) {
            var state=new CbcGcImmunization();
            state.apply(target,rank);state.apply(target,rank-1);
            assertEquals(rank*.1,state.shield(target,code,catalog),1e-8);
            assertTrue(state.advance((10L<<(rank-1))*MINUTE-1).isEmpty());
            assertTrue(state.suppresses(target));assertFalse(state.suppresses(other));
            assertTrue(state.advance(1).isEmpty());assertTrue(state.empty());
            state.apply(target,rank);state.death();assertTrue(state.empty());
        }
    }
    @Test void exactFourSurvivesReloadAndAnotherDoseCannotDelayCureOrReplayTicket() {
        var data=store();
        var ticket=data.sealSerum(other,15);
        data=CbcGcImmuneData.load(data.save(new CompoundTag(),null),null);
        data.useSerum(player,other,ticket);
        data.tickImmunity(player,List.of(),4*MINUTE);
        data.useSerum(player,other,data.sealSerum(other,15));
        data=CbcGcImmuneData.load(data.save(new CompoundTag(),null),null);
        assertTrue(data.tickImmunity(player,List.of(),MINUTE-1).isEmpty());
        assertEquals(Set.of(other),data.tickImmunity(player,List.of(),1));
        assertTrue(data.tickImmunity(player,List.of(),240*MINUTE).isEmpty());
        data.useSerum(player,other,ticket);
        assertTrue(data.tickImmunity(player,List.of(),5*MINUTE).isEmpty());
        data.useSerum(player,other,data.sealSerum(other,31));
        assertTrue(data.tickImmunity(player,List.of(),5*MINUTE).isEmpty(),"extra guess cannot count as exact");
    }
    @Test void crossProtectionEndsThirtyMinutesAfterInjectionAndFullShieldAtFourHours() {
        var state=new CbcGcImmunization();var catalog=Map.of(target,code);
        state.apply(target,5);
        assertEquals(Set.of(target),state.advance(5*MINUTE));
        assertEquals(.3,state.shield(other,List.of(0,5,6,15,16),catalog));
        state.advance(25*MINUTE);
        assertEquals(0,state.shield(other,code,catalog));
        state.advance(210*MINUTE-1);
        assertEquals(1,state.shield(target,code,catalog));
        state.advance(1);assertTrue(state.empty());
    }
}
