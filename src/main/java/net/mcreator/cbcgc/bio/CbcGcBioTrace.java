package net.mcreator.cbcgc.bio;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Public strain configuration only; no hidden immune/compatibility code is copied into items. */
public record CbcGcBioTrace(UUID strain,String config,long expiresAt) {
    public static final Codec<CbcGcBioTrace> CODEC=RecordCodecBuilder.create(i->i.group(
            UUIDUtil.CODEC.fieldOf("strain").forGetter(CbcGcBioTrace::strain),
            Codec.string(1,8192).validate(s->CbcGcPathogenBlueprint.parse(s).isPresent()
                    ?com.mojang.serialization.DataResult.success(s):com.mojang.serialization.DataResult.error(()->"Invalid blueprint"))
                    .fieldOf("config").forGetter(CbcGcBioTrace::config),
            Codec.LONG.validate(n->n>0?com.mojang.serialization.DataResult.success(n):com.mojang.serialization.DataResult.error(()->"Invalid expiration"))
                    .fieldOf("expires").forGetter(CbcGcBioTrace::expiresAt)).apply(i,CbcGcBioTrace::new));
    public static final Codec<java.util.List<CbcGcBioTrace>> LIST_CODEC=CODEC.listOf(0,8);
    public CbcGcBioTrace {
        var blueprint=CbcGcPathogenBlueprint.parse(config);
        if(strain==null || expiresAt<1 || blueprint.isEmpty()) throw new IllegalArgumentException("Invalid biological trace");
        config=blueprint.orElseThrow().config();
    }
    public CbcGcPathogenBlueprint blueprint(){return CbcGcPathogenBlueprint.parse(config).orElseThrow();}
    public CbcGcInfection infection(long now){return CbcGcInfection.create(strain,blueprint(),now);}
    public boolean alive(long now){return expiresAt>now;}
    public static CbcGcBioTrace from(CbcGcInfection infection,long expires){return new CbcGcBioTrace(infection.strainId(),infection.blueprint().config(),expires);}
    public CompoundTag save(){var t=new CompoundTag();t.putUUID("Strain",strain);t.putString("Config",config);t.putLong("Expires",expiresAt);return t;}
    public static java.util.Optional<CbcGcBioTrace> load(CompoundTag t) {
        try{return java.util.Optional.of(new CbcGcBioTrace(t.getUUID("Strain"),t.getString("Config"),t.getLong("Expires")));}
        catch(RuntimeException e){return java.util.Optional.empty();}
    }
    /** Earliest expiration wins; merge is bounded and never silently replaces a UUID with another configuration. */
    public static java.util.List<CbcGcBioTrace> merge(java.util.List<CbcGcBioTrace> a,java.util.List<CbcGcBioTrace> b,long now) {
        var out=new java.util.LinkedHashMap<UUID,CbcGcBioTrace>();
        for(var list:java.util.List.of(a,b)) for(var trace:list) if(trace.alive(now)) {
            var previous=out.get(trace.strain);
            if(previous!=null) {
                if(previous.config.equals(trace.config) && trace.expiresAt<previous.expiresAt) out.put(trace.strain,trace);
            } else if(out.size()<8) out.put(trace.strain,trace);
        }
        return java.util.List.copyOf(out.values());
    }
}
