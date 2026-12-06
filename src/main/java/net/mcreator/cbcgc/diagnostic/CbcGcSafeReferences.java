package net.mcreator.cbcgc.diagnostic;

import java.util.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;

/** Inert opaque calibration tokens. Actual targets stay in overworld SavedData, not item/block packets. */
public final class CbcGcSafeReferences extends SavedData {
    public static final String KEY="cbc_gc_safe_reference";
    private record Entry(UUID token,Optional<UUID> target){}
    private final Map<UUID,Entry> specimens=new HashMap<>();
    private final Map<UUID,Entry> tokens=new HashMap<>();
    public static CbcGcSafeReferences get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CbcGcSafeReferences::new,CbcGcSafeReferences::load),"cbc_gc_safe_references");
    }
    public static Optional<UUID> token(ItemStack stack) {
        if(!stack.is(CbcGcModItems.SAFE_REFERENCE))return Optional.empty();
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY);
        return data.hasUUID("Token")?Optional.of(data.getUUID("Token")):Optional.empty();
    }
    public boolean known(UUID token){return tokens.containsKey(token);}
    public Optional<UUID> target(UUID token) {
        var entry=tokens.get(token);return entry==null?Optional.empty():entry.target();
    }
    /** Same specimen always returns the same opaque reference; repeated work cannot enumerate a mixture. */
    public ItemStack prepare(ServerLevel level,ItemStack tube) {
        if(!tube.is(CbcGcModItems.TEST_TUBE) || !CbcGcTubePathogens.validContents(tube))return ItemStack.EMPTY;
        var blood=CbcGcTubePathogens.blood(tube);
        var analysis=CbcGcImmuneData.get(level).analyze(blood);
        if(analysis.isEmpty())return ItemStack.EMPTY;
        var specimen=blood.snapshotId().orElseThrow();
        var entry=specimens.get(specimen);
        if(entry==null) {
            var candidates=new TreeSet<UUID>();
            analysis.get().strains().forEach(s->candidates.add(s.genome()));
            CbcGcTubePathogens.contents(tube).forEach(t->candidates.add(t.strain()));
            entry=new Entry(UUID.randomUUID(),candidates.stream().findFirst());
            specimens.put(specimen,entry);tokens.put(entry.token(),entry);setDirty();
        }
        var result=new ItemStack(CbcGcModItems.SAFE_REFERENCE.get());
        var tag=new CompoundTag();tag.putUUID("Token",entry.token());
        CustomData.update(DataComponents.CUSTOM_DATA,result,root->root.put(KEY,tag));
        return result;
    }
    public static CbcGcSafeReferences load(CompoundTag tag,HolderLookup.Provider provider) {
        var data=new CbcGcSafeReferences();
        var list=tag.getList("Entries",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size();i++) {
            var row=list.getCompound(i);
            if(!row.hasUUID("Specimen") || !row.hasUUID("Token"))continue;
            var entry=new Entry(row.getUUID("Token"),row.hasUUID("Target")?Optional.of(row.getUUID("Target")):Optional.empty());
            if(data.specimens.containsKey(row.getUUID("Specimen")) || data.tokens.containsKey(entry.token()))continue;
            data.specimens.put(row.getUUID("Specimen"),entry);data.tokens.put(entry.token(),entry);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider) {
        var rows=new ListTag();
        specimens.forEach((specimen,entry)->{
            var row=new CompoundTag();row.putUUID("Specimen",specimen);row.putUUID("Token",entry.token());
            entry.target().ifPresent(target->row.putUUID("Target",target));rows.add(row);
        });
        tag.put("Entries",rows);return tag;
    }
}
