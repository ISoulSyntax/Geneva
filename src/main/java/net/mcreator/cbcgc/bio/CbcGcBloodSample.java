package net.mcreator.cbcgc.bio;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Immutable provenance for future analysis. No strain data or unlocks are invented here. */
public record CbcGcBloodSample(ResourceLocation donorType,UUID donor,String donorName,int rgb,long collectedAt,Optional<UUID> snapshotId) {
    public CbcGcBloodSample(ResourceLocation donorType,UUID donor,String donorName,int rgb,long collectedAt) {
        this(donorType,donor,donorName,rgb,collectedAt,Optional.empty());
    }
    public CbcGcBloodSample {
        Objects.requireNonNull(donorType); Objects.requireNonNull(donor); Objects.requireNonNull(donorName);
        Objects.requireNonNull(snapshotId);
        if(donorName.length()>256 || rgb<0 || rgb>0xFFFFFF || collectedAt<0) throw new IllegalArgumentException("Invalid blood sample");
    }
    public static final Codec<CbcGcBloodSample> CODEC=RecordCodecBuilder.create(instance->instance.group(
            ResourceLocation.CODEC.fieldOf("donor_type").forGetter(CbcGcBloodSample::donorType),
            UUIDUtil.CODEC.fieldOf("donor").forGetter(CbcGcBloodSample::donor),
            Codec.string(0,256).fieldOf("donor_name").forGetter(CbcGcBloodSample::donorName),
            Codec.intRange(0,0xFFFFFF).fieldOf("rgb").forGetter(CbcGcBloodSample::rgb),
            Codec.LONG.validate(value->value>=0 ? com.mojang.serialization.DataResult.success(value)
                    : com.mojang.serialization.DataResult.error(()->"Negative sample time"))
                    .fieldOf("collected_at").forGetter(CbcGcBloodSample::collectedAt),
            UUIDUtil.CODEC.optionalFieldOf("snapshot_id").forGetter(CbcGcBloodSample::snapshotId)
    ).apply(instance,CbcGcBloodSample::new));
    public static final StreamCodec<ByteBuf,CbcGcBloodSample> STREAM_CODEC=ByteBufCodecs.fromCodec(CODEC);
}
