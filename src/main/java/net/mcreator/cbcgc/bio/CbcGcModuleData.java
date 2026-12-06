package net.mcreator.cbcgc.bio;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** Item provenance is immutable; gameplay properties always come from the server catalogue. */
public record CbcGcModuleData(String moduleId, int level, ResourceLocation sourceMob, boolean unique, int dataVersion) {
    public CbcGcModuleData {
        moduleId = CbcGcPathogenModules.canonicalId(moduleId);
    }
    /** Legacy crafting provenance is retained for existing physical items; no new crafting recipes exist. */
    public static final ResourceLocation CRAFTED_SOURCE = ResourceLocation.fromNamespaceAndPath("cbc_gc", "crafting");
    public static final int VERSION = 1;
    public static final Codec<CbcGcModuleData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.string(1,128).fieldOf("module_id").forGetter(CbcGcModuleData::moduleId),
            Codec.intRange(1,5).fieldOf("level").forGetter(CbcGcModuleData::level),
            ResourceLocation.CODEC.fieldOf("source_mob").forGetter(CbcGcModuleData::sourceMob),
            Codec.BOOL.fieldOf("unique").forGetter(CbcGcModuleData::unique),
            Codec.INT.fieldOf("data_version").forGetter(CbcGcModuleData::dataVersion)
    ).apply(i,CbcGcModuleData::new));
    public static final StreamCodec<ByteBuf,CbcGcModuleData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,CbcGcModuleData::moduleId,
            ByteBufCodecs.VAR_INT,CbcGcModuleData::level,
            ResourceLocation.STREAM_CODEC,CbcGcModuleData::sourceMob,
            ByteBufCodecs.BOOL,CbcGcModuleData::unique,
            ByteBufCodecs.VAR_INT,CbcGcModuleData::dataVersion,CbcGcModuleData::new);

    public boolean valid() {
        // This catalogue currently has no implemented unique modules. A flag cannot invent one.
        return moduleId != null && sourceMob != null && dataVersion == VERSION && !unique
                && level >= 1 && level <= 5 && CbcGcPathogenModules.indexOf(moduleId) >= 0
                && (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(sourceMob)
                    || (sourceMob.equals(CRAFTED_SOURCE) && CbcGcSymptomModules.find(moduleId) != null))
                && !sourceMob.equals(ResourceLocation.withDefaultNamespace("player"));
    }
}
