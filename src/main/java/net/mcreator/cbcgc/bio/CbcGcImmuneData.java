package net.mcreator.cbcgc.bio;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Server-only world storage. Looking up an old strain never creates a code for it. */
public final class CbcGcImmuneData extends SavedData {
    private final Map<UUID, List<Integer>> players = new HashMap<>();
    private final Map<UUID, List<Integer>> strains = new HashMap<>();
    private final Map<UUID,CbcGcAcquiredImmunity> acquired=new HashMap<>();
    public record BloodSnapshot(UUID donor, List<Integer> immuneCode, List<UUID> strains, Map<UUID,Integer> protections, Map<UUID,String> genomeTypes, long collectedAtMillis) {
        public BloodSnapshot(UUID donor,List<Integer> immuneCode,List<UUID> strains,Map<UUID,Integer> protections) {
            this(donor,immuneCode,strains,protections,Map.of(),0);
        }
        public BloodSnapshot(UUID donor,List<Integer> immuneCode,List<UUID> strains,Map<UUID,Integer> protections,Map<UUID,String> genomeTypes) {
            this(donor,immuneCode,strains,protections,genomeTypes,0);
        }
        public BloodSnapshot {
            immuneCode = List.copyOf(immuneCode);
            strains = List.copyOf(strains);
            protections = Map.copyOf(protections);
            genomeTypes = Map.copyOf(genomeTypes);
            if (donor == null || collectedAtMillis<0 || !CbcGcImmuneCodes.valid(immuneCode, 5, 7)
                    || strains.size() > CbcGcInfections.MAX_STRAINS || strains.stream().distinct().count() != strains.size()
                    || !strains.containsAll(protections.keySet()) || !strains.containsAll(genomeTypes.keySet())
                    || genomeTypes.values().stream().anyMatch(value -> !value.matches("[a-z0-9_]{1,64}"))
                    || protections.values().stream().anyMatch(value -> value < 0 || value > 100))
                throw new IllegalArgumentException("Invalid blood snapshot");
        }
    }
    private final Map<UUID, BloodSnapshot> snapshots = new HashMap<>();
    private record MolecularSnapshot(Map<UUID,Integer> loads,long worldTime) {
        private MolecularSnapshot {
            loads=Map.copyOf(loads);
            if(worldTime<0 || loads.size()>CbcGcInfections.MAX_STRAINS || loads.values().stream()
                    .anyMatch(n->n<0 || n>net.mcreator.cbcgc.diagnostic.MolecularLoadRules.MAX_UNITS))
                throw new IllegalArgumentException("Invalid molecular snapshot");
        }
    }
    private final Map<UUID,MolecularSnapshot> molecularSnapshots=new HashMap<>();
    private final SecureRandom random = new SecureRandom();

    public static CbcGcImmuneData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CbcGcImmuneData::new, CbcGcImmuneData::load), "cbc_gc_immune_codes");
    }

    public List<Integer> playerCode(UUID player) {
        var code = players.get(player);
        if (code == null) {
            code = CbcGcImmuneCodes.generate(random, CbcGcImmuneCodes.BASE_SIZE);
            players.put(player, code);
            setDirty();
        }
        return code;
    }

    /** Called only when a new strain is actually created, never on lookup. */
    public void registerNewStrain(UUID strain) {
        if (!strains.containsKey(strain)) {
            strains.put(strain, CbcGcImmuneCodes.generate(random, CbcGcImmuneCodes.BASE_SIZE));
            setDirty();
        }
    }

    public Optional<List<Integer>> strainCode(UUID strain) {
        return Optional.ofNullable(strains.get(strain));
    }
    public CbcGcAcquiredImmunity acquired(UUID player) {return acquired.computeIfAbsent(player,id->new CbcGcAcquiredImmunity());}
    public double protection(UUID player,UUID strain) {
        var code=strainCode(strain);
        return code.isEmpty()?0:acquired(player).protection(playerCode(player),code.get());
    }
    public static double protection(LivingEntity entity,UUID strain) {
        return entity instanceof ServerPlayer player?get(player.serverLevel()).protection(player.getUUID(),strain):0;
    }
    public void tickImmunity(UUID player,List<CbcGcInfection> infections,long millis) {
        if(millis<=0)return;
        var innate=playerCode(player);var exposures=new java.util.ArrayList<CbcGcAcquiredImmunity.Exposure>();
        for(var infection:infections)if(!infection.cleared()) {
            var code=strainCode(infection.strainId());
            if(code.isPresent())exposures.add(new CbcGcAcquiredImmunity.Exposure(infection.strainId(),infection.symptomSeed(),code.get(),
                    CbcGcImmuneCodes.protectionPercent(innate,code.get()),
                    infection.blueprint().hostResponse().recognition()*infection.blueprint().hostResponse().immuneResponse()
                            *infection.immuneActivityRatio(millis)));
        }
        if(!exposures.isEmpty() || acquired.containsKey(player)) {acquired(player).tick(innate,exposures,millis);setDirty();}
    }
    public void death(UUID player) {if(acquired.containsKey(player)){acquired.get(player).death();setDirty();}}

    /** Old strains and non-player entities retain their existing infection chance. */
    public static double infectionMultiplier(LivingEntity target, UUID strain) {
        if (!(target instanceof ServerPlayer player)) return 1.0;
        var data = get(player.serverLevel());
        var code = data.strainCode(strain);
        return code.isEmpty() ? 1.0 : 1.0-data.protection(player.getUUID(),strain);
    }

    public UUID capture(UUID donor, List<UUID> activeStrains) {
        return capture(donor,activeStrains,Map.of());
    }
    public UUID capture(UUID donor, List<UUID> activeStrains, Map<UUID,String> genomeTypes) {
        return capture(donor,activeStrains,genomeTypes,0);
    }
    public UUID capture(UUID donor, List<UUID> activeStrains, Map<UUID,String> genomeTypes, long collectedAtMillis) {
        var immune = acquired(donor).code(playerCode(donor));
        var protections = new HashMap<UUID,Integer>();
        for (var id : activeStrains)
            strainCode(id).ifPresent(code -> protections.put(id, (int)Math.round(protection(donor,id)*100)));
        var snapshot = new BloodSnapshot(donor, immune, activeStrains, protections,genomeTypes,collectedAtMillis);
        UUID id;
        do { id = UUID.randomUUID(); } while (snapshots.containsKey(id));
        snapshots.put(id, snapshot);
        setDirty();
        return id;
    }

    public Optional<BloodSnapshot> snapshot(UUID id) {
        return Optional.ofNullable(snapshots.get(id));
    }
    /** Extend the existing draw snapshot only; no changes to syringe interaction or donor disease state. */
    public UUID captureQuantified(UUID donor,List<CbcGcInfection> infections,Map<UUID,String> genomeTypes,long now,long worldTime) {
        infections=infections.stream().filter(i->!i.cleared()).toList();
        var liveIds=infections.stream().map(CbcGcInfection::strainId).collect(java.util.stream.Collectors.toSet());
        genomeTypes=genomeTypes.entrySet().stream().filter(e->liveIds.contains(e.getKey()))
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,Map.Entry::getValue));
        var id=capture(donor,infections.stream().map(CbcGcInfection::strainId).toList(),genomeTypes,now);
        var loads=new HashMap<UUID,Integer>();
        for(var infection:infections)loads.put(infection.strainId(),infection.molecularUnits());
        molecularSnapshots.put(id,new MolecularSnapshot(loads,Math.max(0,worldTime)));setDirty();return id;
    }
    public java.util.OptionalInt molecularLoad(CbcGcBloodSample sample,UUID target) {
        if(analyze(sample).isEmpty())return java.util.OptionalInt.empty();
        var frozen=molecularSnapshots.get(sample.snapshotId().orElseThrow());
        return frozen==null?java.util.OptionalInt.empty():java.util.OptionalInt.of(frozen.loads().getOrDefault(target,0));
    }
    public java.util.OptionalLong molecularTime(CbcGcBloodSample sample) {
        if(analyze(sample).isEmpty())return java.util.OptionalLong.empty();
        var frozen=molecularSnapshots.get(sample.snapshotId().orElseThrow());
        return frozen==null?java.util.OptionalLong.empty():java.util.OptionalLong.of(frozen.worldTime());
    }

    /** Only the permitted diagnostic output leaves this class, never compatibility pairs. */
    public record AnalysisEntry(UUID genome, Optional<Integer> protectionPercent, Optional<String> genomeType) { }
    public record BloodAnalysis(UUID donor, List<Integer> immuneCode, List<AnalysisEntry> strains, long collectedAtMillis) {
        public BloodAnalysis {
            immuneCode = List.copyOf(immuneCode);
            strains = List.copyOf(strains);
        }
    }
    public Optional<BloodAnalysis> analyze(CbcGcBloodSample sample) {
        if (sample == null || sample.snapshotId().isEmpty()) return Optional.empty();
        var snapshot = snapshots.get(sample.snapshotId().get());
        if (snapshot == null || !snapshot.donor().equals(sample.donor())) return Optional.empty();
        var entries = snapshot.strains().stream().map(id -> new AnalysisEntry(id,
                Optional.ofNullable(snapshot.protections().get(id)),Optional.ofNullable(snapshot.genomeTypes().get(id)))).toList();
        return Optional.of(new BloodAnalysis(snapshot.donor(), snapshot.immuneCode(), entries,snapshot.collectedAtMillis()));
    }

    public static CbcGcImmuneData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new CbcGcImmuneData();
        readEntries(tag.getList("Players", Tag.TAG_COMPOUND), data.players, 5, 7);
        readEntries(tag.getList("Strains", Tag.TAG_COMPOUND), data.strains, 1, 5);
        var memories=tag.getList("Acquired",Tag.TAG_COMPOUND);
        for(int i=0;i<memories.size();i++) {
            var row=memories.getCompound(i);
            if(row.hasUUID("Id") && data.players.containsKey(row.getUUID("Id")))
                data.acquired.putIfAbsent(row.getUUID("Id"),CbcGcAcquiredImmunity.load(row.getCompound("Memory"),data.players.get(row.getUUID("Id"))));
        }
        var samples = tag.getList("BloodSnapshots", Tag.TAG_COMPOUND);
        for (int i = 0; i < samples.size(); i++) {
            var entry = samples.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Donor")) continue;
            var code = Arrays.stream(entry.getIntArray("Code")).boxed().toList();
            var ids = new java.util.ArrayList<UUID>();
            var protections = new HashMap<UUID,Integer>();
            var genomeTypes = new HashMap<UUID,String>();
            var saved = entry.getList("Strains", Tag.TAG_COMPOUND);
            if (saved.size() > CbcGcInfections.MAX_STRAINS) continue;
            for (int n = 0; n < saved.size(); n++) {
                var strain = saved.getCompound(n);
                if (strain.hasUUID("Id")) {
                    var id = strain.getUUID("Id");
                    ids.add(id);
                    if (strain.contains("Protection", Tag.TAG_INT)) protections.put(id, strain.getInt("Protection"));
                    if (strain.contains("GenomeType",Tag.TAG_STRING)) genomeTypes.put(id,strain.getString("GenomeType"));
                }
            }
            if (ids.size() != saved.size()) continue;
            try { data.snapshots.putIfAbsent(entry.getUUID("Id"), new BloodSnapshot(entry.getUUID("Donor"), code, ids, protections,genomeTypes,
                    entry.contains("CollectedAtMillis",Tag.TAG_LONG)?entry.getLong("CollectedAtMillis"):0)); }
            catch (IllegalArgumentException ignored) { }
            if(data.snapshots.containsKey(entry.getUUID("Id")) && entry.getBoolean("MolecularComplete")
                    && entry.contains("CollectedWorldTime",Tag.TAG_LONG)) {
                var loads=new HashMap<UUID,Integer>();boolean valid=true;
                var rows=entry.getList("MolecularLoads",Tag.TAG_COMPOUND);
                for(int n=0;n<rows.size();n++) {
                    var row=rows.getCompound(n);
                    if(!row.hasUUID("Id") || !row.contains("Units",Tag.TAG_INT)
                            || loads.putIfAbsent(row.getUUID("Id"),row.getInt("Units"))!=null){valid=false;break;}
                }
                if(valid && rows.size()==ids.size() && loads.keySet().equals(new java.util.HashSet<>(ids)))try {
                    data.molecularSnapshots.put(entry.getUUID("Id"),new MolecularSnapshot(loads,entry.getLong("CollectedWorldTime")));
                } catch(IllegalArgumentException ignored) { }
            }
        }
        return data;
    }

    private static void readEntries(ListTag entries, Map<UUID, List<Integer>> destination, int min, int max) {
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            if (!entry.hasUUID("Id")) continue;
            var code = Arrays.stream(entry.getIntArray("Code")).boxed().toList();
            if (CbcGcImmuneCodes.valid(code, min, max)) destination.putIfAbsent(entry.getUUID("Id"), code);
        }
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Version", 2);
        tag.put("Players", writeEntries(players));
        tag.put("Strains", writeEntries(strains));
        var memories=new ListTag();acquired.forEach((id,memory)->{
            var row=new CompoundTag();row.putUUID("Id",id);row.put("Memory",memory.save());memories.add(row);
        });tag.put("Acquired",memories);
        var samples = new ListTag();
        snapshots.forEach((id, snapshot) -> {
            var entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putUUID("Donor", snapshot.donor());
            entry.putIntArray("Code", snapshot.immuneCode());
            if(snapshot.collectedAtMillis()>0)entry.putLong("CollectedAtMillis",snapshot.collectedAtMillis());
            var ids = new ListTag();
            for (var strain : snapshot.strains()) {
                var item = new CompoundTag(); item.putUUID("Id", strain);
                if (snapshot.protections().containsKey(strain)) item.putInt("Protection", snapshot.protections().get(strain));
                if (snapshot.genomeTypes().containsKey(strain)) item.putString("GenomeType",snapshot.genomeTypes().get(strain));
                ids.add(item);
            }
            entry.put("Strains", ids);
            var molecular=molecularSnapshots.get(id);
            if(molecular!=null) {
                entry.putBoolean("MolecularComplete",true);entry.putLong("CollectedWorldTime",molecular.worldTime());
                var rows=new ListTag();
                molecular.loads().forEach((strain,units)->{
                    var row=new CompoundTag();row.putUUID("Id",strain);row.putInt("Units",units);rows.add(row);
                });
                entry.put("MolecularLoads",rows);
            }
            samples.add(entry);
        });
        tag.put("BloodSnapshots", samples);
        return tag;
    }

    private static ListTag writeEntries(Map<UUID, List<Integer>> entries) {
        var list = new ListTag();
        entries.forEach((id, code) -> {
            var entry = new CompoundTag();
            entry.putUUID("Id", id);
            entry.putIntArray("Code", code);
            list.add(entry);
        });
        return list;
    }
}
