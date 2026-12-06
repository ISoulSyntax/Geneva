package net.mcreator.cbcgc.bio;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CbcGcImmuneDataTest {
    @Test void savesCodesAndFrozenBloodSnapshot() {
        var data = new CbcGcImmuneData();
        var donor = UUID.randomUUID();
        var strain = UUID.randomUUID();
        var old = UUID.randomUUID();
        assertTrue(data.strainCode(old).isEmpty());
        data.registerNewStrain(strain);
        var original = data.strainCode(strain).orElseThrow();
        data.registerNewStrain(strain);
        assertEquals(original, data.strainCode(strain).orElseThrow());
        var code = data.playerCode(donor);
        var sample = data.capture(donor, List.of(strain, old), java.util.Map.of(strain,"dsdna"), 1_700_000_000_000L);
        var saved = data.save(new CompoundTag(), null);
        var loaded = CbcGcImmuneData.load(saved, null);
        assertEquals(code, loaded.playerCode(donor));
        assertEquals(original, loaded.strainCode(strain).orElseThrow());
        assertTrue(loaded.strainCode(old).isEmpty());
        assertEquals(new CbcGcImmuneData.BloodSnapshot(donor, code, List.of(strain, old),
                        java.util.Map.of(strain, CbcGcImmuneCodes.protectionPercent(code, original)),java.util.Map.of(strain,"dsdna"),1_700_000_000_000L),
                loaded.snapshot(sample).orElseThrow());
        var blood = new CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                donor, "donor", 0xAA0000, 1, java.util.Optional.of(sample));
        var result = loaded.analyze(blood).orElseThrow();
        assertEquals(1_700_000_000_000L,result.collectedAtMillis());
        assertEquals("14.11.2023 22:13 UTC",CbcGcMedicalReport.formatDate(result.collectedAtMillis()));
        assertEquals(code, result.immuneCode());
        assertEquals(CbcGcImmuneCodes.protectionPercent(code, original),
                result.strains().getFirst().protectionPercent().orElseThrow());
        assertEquals(old, result.strains().get(1).genome());
        assertEquals("dsdna",result.strains().getFirst().genomeType().orElseThrow());
        assertTrue(result.strains().get(1).genomeType().isEmpty());
        assertTrue(result.strains().get(1).protectionPercent().isEmpty());
        var wrongDonor = new CbcGcBloodSample(blood.donorType(), UUID.randomUUID(), "other", blood.rgb(), 1,
                java.util.Optional.of(sample));
        assertTrue(loaded.analyze(wrongDonor).isEmpty());
    }
    @Test void oldSnapshotsKeepUnknownTime() {
        var data=new CbcGcImmuneData();var donor=UUID.randomUUID();
        var sample=data.capture(donor,List.of());
        var loaded=CbcGcImmuneData.load(data.save(new CompoundTag(),null),null);
        assertEquals(0,loaded.snapshot(sample).orElseThrow().collectedAtMillis());
        assertEquals("",CbcGcMedicalReport.formatDate(0));
    }
}
