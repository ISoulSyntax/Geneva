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
    private final Map<UUID,CbcGcImmunization> treatments=new HashMap<>();
    private final Map<UUID,Map<UUID,Integer>> innateSnapshots=new HashMap<>();
    private record Batch(UUID target,int rank) {}
    private final Map<UUID,Batch> batches=new HashMap<>();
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
            if (donor == null || collectedAtMillis<0 || !CbcGcImmuneCodes.valid(immuneCode, 5, 9)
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
    // Keep the original file and its sample UUIDs intact. Only the small, frequently
    // changing memory table needs to be written when online time advances.
    private LiveMemory live;
    private final class LiveMemory extends SavedData {
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
            writeMemory(tag);
            return tag;
        }
    }

    public static CbcGcImmuneData get(ServerLevel level) {
        return open(level.getServer().overworld().getDataStorage());
    }

    public static CbcGcImmuneData open(net.minecraft.world.level.storage.DimensionDataStorage storage) {
        var data=storage.computeIfAbsent(
                new SavedData.Factory<>(CbcGcImmuneData::new, CbcGcImmuneData::load), "cbc_gc_immune_codes");
        if(data.live==null) {
            data.live=storage.computeIfAbsent(new SavedData.Factory<>(()->data.new LiveMemory(),(tag,lookup)->{
                data.readMemory(tag);
                return data.new LiveMemory();
            }),"cbc_gc_live_memory");
        }
        return data;
    }
    private void memoryChanged() {
        if(live==null)setDirty();
        else live.setDirty();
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
    private List<Integer> withVaccines(UUID player,List<Integer> base) {
        var state=treatments.get(player);
        if(state==null || state.pairs().isEmpty())return base;
        var result=new java.util.LinkedHashSet<>(base);result.addAll(state.pairs());
        return List.copyOf(result);
    }
    public List<Integer> displayedCode(UUID player){return withVaccines(player,acquired(player).code(playerCode(player)));}
    public Map<Integer,Long> vaccineTimers(UUID player) {
        var state=treatments.get(player);
        return state==null?Map.of():state.timers();
    }
    public void vaccinate(UUID player,int pair) {
        if(pair<0 || pair>=CbcGcImmuneCodes.PAIR_COUNT || playerCode(player).contains(pair))return;
        treatments.computeIfAbsent(player,id->new CbcGcImmunization()).vaccinate(pair);
        memoryChanged();
    }
    /** A random, single-use ticket looks identical for every outcome, including a miss. */
    public UUID sealSerum(UUID target,int selection) {
        var code=strains.getOrDefault(target,List.of());
        int matches=0;
        for(int pair:code)if((selection & (1<<pair))!=0)matches++;
        int rank=matches>0 && matches==code.size() && matches==Integer.bitCount(selection)?5:Math.min(4,matches);
        UUID ticket=UUID.randomUUID();
        batches.put(ticket,new Batch(target,rank));setDirty();
        return ticket;
    }
    public void useSerum(UUID player,UUID target,UUID ticket) {
        var batch=batches.get(ticket);
        if(batch==null || !batch.target().equals(target))return;
        batches.remove(ticket);setDirty();
        if(batch.rank()==0)return;
        playerCode(player);
        treatments.computeIfAbsent(player,id->new CbcGcImmunization()).apply(target,batch.rank());
        memoryChanged();
    }
    public static boolean symptomsSuppressed(LivingEntity entity,UUID target) {
        if(!(entity instanceof ServerPlayer player))return false;
        var state=get(player.serverLevel()).treatments.get(player.getUUID());
        return state!=null && state.suppresses(target);
    }
    public double protection(UUID player,UUID strain) {
        var code=strainCode(strain);
        return code.isEmpty()?0:acquired(player).protection(withVaccines(player,playerCode(player)),code.get());
    }
    public static double protection(LivingEntity entity,UUID strain) {
        return entity instanceof ServerPlayer player?get(player.serverLevel()).protection(player.getUUID(),strain):0;
    }
    public java.util.Set<UUID> tickImmunity(UUID player,List<CbcGcInfection> infections,long millis) {
        if(millis<=0)return java.util.Set.of();
        var treatment=treatments.get(player);
        var cured=treatment==null?java.util.Set.<UUID>of():treatment.advance(millis);
        if(treatment!=null) {
            if(treatment.empty())treatments.remove(player);
            memoryChanged();
        }
        var innate=playerCode(player);var exposures=new java.util.ArrayList<CbcGcAcquiredImmunity.Exposure>();
        for(var infection:infections)if(!infection.cleared() && !cured.contains(infection.strainId())) {
            var code=strainCode(infection.strainId());
            if(code.isPresent())exposures.add(new CbcGcAcquiredImmunity.Exposure(infection.strainId(),infection.symptomSeed(),code.get(),
                    CbcGcImmuneCodes.protectionPercent(innate,code.get()),
                    infection.blueprint().hostResponse().recognition()*infection.blueprint().hostResponse().immuneResponse()
                            *infection.immuneActivityRatio(millis)));
        }
        if(!exposures.isEmpty() || acquired.containsKey(player) && acquired.get(player).needsDecay()) {
            acquired(player).tick(innate,exposures,millis);
            memoryChanged();
        }
        return cured;
    }
    public void death(UUID player) {
        if(acquired.containsKey(player)){acquired.get(player).death();memoryChanged();}
        var state=treatments.get(player);
        if(state!=null){state.death();if(state.empty())treatments.remove(player);memoryChanged();}
    }

    /** Old strains and non-player entities retain their existing infection chance. */
    public static double infectionMultiplier(LivingEntity target, UUID strain) {
        if (!(target instanceof ServerPlayer player)) return 1.0;
        var data = get(player.serverLevel());
        var code = data.strainCode(strain);
        if(code.isEmpty())return 1;
        var state=data.treatments.get(player.getUUID());
        double serum=state==null?0:state.shield(strain,code.get(),data.strains);
        return Math.max(0,1.0-data.protection(player.getUUID(),strain)-serum);
    }

    public UUID capture(UUID donor, List<UUID> activeStrains) {
        return capture(donor,activeStrains,Map.of());
    }
    public UUID capture(UUID donor, List<UUID> activeStrains, Map<UUID,String> genomeTypes) {
        return capture(donor,activeStrains,genomeTypes,0);
    }
    public UUID capture(UUID donor, List<UUID> activeStrains, Map<UUID,String> genomeTypes, long collectedAtMillis) {
        var immune = displayedCode(donor);
        var innate=playerCode(donor).subList(0,CbcGcImmuneCodes.BASE_SIZE);
        var baseline=new HashMap<UUID,Integer>();
        var protections = new HashMap<UUID,Integer>();
        for (var id : activeStrains)
            strainCode(id).ifPresent(code -> {
                protections.put(id, (int)Math.round(protection(donor,id)*100));
                baseline.put(id,CbcGcImmuneCodes.protectionPercent(innate,code));
            });
        var snapshot = new BloodSnapshot(donor, immune, activeStrains, protections,genomeTypes,collectedAtMillis);
        UUID id;
        do { id = UUID.randomUUID(); } while (snapshots.containsKey(id));
        snapshots.put(id, snapshot);
        innateSnapshots.put(id,Map.copyOf(baseline));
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
    public record AnalysisEntry(UUID genome, Optional<Integer> protectionPercent, Optional<String> genomeType,
                                Optional<Integer> innatePercent) { }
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
        var baseline=innateSnapshots.getOrDefault(sample.snapshotId().get(),Map.of());
        var entries = snapshot.strains().stream().map(id -> new AnalysisEntry(id,
                Optional.ofNullable(snapshot.protections().get(id)),Optional.ofNullable(snapshot.genomeTypes().get(id)),
                Optional.ofNullable(baseline.get(id)))).toList();
        return Optional.of(new BloodAnalysis(snapshot.donor(), snapshot.immuneCode(), entries,snapshot.collectedAtMillis()));
    }

    private void readMemory(CompoundTag tag) {
        if(tag.contains("Immunizations",Tag.TAG_LIST)) {
            treatments.clear();
            var rows=tag.getList("Immunizations",Tag.TAG_COMPOUND);
            for(int i=0;i<rows.size();i++) {
                var row=rows.getCompound(i);
                if(!row.hasUUID("Player"))continue;
                var id=row.getUUID("Player");
                if(players.containsKey(id))treatments.put(id,CbcGcImmunization.load(row,players.get(id),strains.keySet()));
            }
        }
        var memories=tag.getList("Acquired",Tag.TAG_COMPOUND);
        for(int i=0;i<memories.size();i++) {
            var row=memories.getCompound(i);
            if(row.hasUUID("Id") && players.containsKey(row.getUUID("Id")))
                acquired.put(row.getUUID("Id"),CbcGcAcquiredImmunity.load(row.getCompound("Memory"),players.get(row.getUUID("Id"))));
        }
    }

    public static CbcGcImmuneData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new CbcGcImmuneData();
        readEntries(tag.getList("Players", Tag.TAG_COMPOUND), data.players, 5, 7);
        readEntries(tag.getList("Strains", Tag.TAG_COMPOUND), data.strains, 1, 5);
        var batches=tag.getList("SerumBatches",Tag.TAG_COMPOUND);
        for(int i=0;i<batches.size();i++) {
            var row=batches.getCompound(i);
            if(row.hasUUID("Ticket") && row.hasUUID("Target") && row.getInt("Rank")>=0 && row.getInt("Rank")<=5)
                data.batches.put(row.getUUID("Ticket"),new Batch(row.getUUID("Target"),row.getInt("Rank")));
        }
        data.readMemory(tag);
        var samples = tag.getList("BloodSnapshots", Tag.TAG_COMPOUND);
        for (int i = 0; i < samples.size(); i++) {
            var entry = samples.getCompound(i);
            if (!entry.hasUUID("Id") || !entry.hasUUID("Donor")) continue;
            var code = Arrays.stream(entry.getIntArray("Code")).boxed().toList();
            var ids = new java.util.ArrayList<UUID>();
            var protections = new HashMap<UUID,Integer>();
            var baseline=new HashMap<UUID,Integer>();
            var genomeTypes = new HashMap<UUID,String>();
            var saved = entry.getList("Strains", Tag.TAG_COMPOUND);
            if (saved.size() > CbcGcInfections.MAX_STRAINS) continue;
            for (int n = 0; n < saved.size(); n++) {
                var strain = saved.getCompound(n);
                if (strain.hasUUID("Id")) {
                    var id = strain.getUUID("Id");
                    ids.add(id);
                    if (strain.contains("Protection", Tag.TAG_INT)) protections.put(id, strain.getInt("Protection"));
                    if(strain.contains("Innate",Tag.TAG_INT) && strain.getInt("Innate")>=0 && strain.getInt("Innate")<=100)
                        baseline.put(id,strain.getInt("Innate"));
                    if (strain.contains("GenomeType",Tag.TAG_STRING)) genomeTypes.put(id,strain.getString("GenomeType"));
                }
            }
            if (ids.size() != saved.size()) continue;
            try { data.snapshots.putIfAbsent(entry.getUUID("Id"), new BloodSnapshot(entry.getUUID("Donor"), code, ids, protections,genomeTypes,
                    entry.contains("CollectedAtMillis",Tag.TAG_LONG)?entry.getLong("CollectedAtMillis"):0)); }
            catch (IllegalArgumentException ignored) { }
            if(!baseline.isEmpty() && data.snapshots.containsKey(entry.getUUID("Id")))
                data.innateSnapshots.putIfAbsent(entry.getUUID("Id"),Map.copyOf(baseline));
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

    private void writeMemory(CompoundTag tag) {
        var slots=new ListTag();
        treatments.forEach((id,state)->{
            var row=state.save();row.putUUID("Player",id);slots.add(row);
        });
        tag.put("Immunizations",slots);
        var memories=new ListTag();acquired.forEach((id,memory)->{
            var row=new CompoundTag();row.putUUID("Id",id);row.put("Memory",memory.save());memories.add(row);
        });tag.put("Acquired",memories);
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Version", 3);
        var pending=new ListTag();
        batches.forEach((ticket,batch)->{
            var row=new CompoundTag();row.putUUID("Ticket",ticket);row.putUUID("Target",batch.target());
            row.putInt("Rank",batch.rank());pending.add(row);
        });
        tag.put("SerumBatches",pending);
        tag.put("Players", writeEntries(players));
        tag.put("Strains", writeEntries(strains));
        // A complete fallback for old worlds, standalone exports and missing sidecars.
        writeMemory(tag);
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
                var innate=innateSnapshots.getOrDefault(id,Map.of()).get(strain);
                if(innate!=null)item.putInt("Innate",innate);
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
