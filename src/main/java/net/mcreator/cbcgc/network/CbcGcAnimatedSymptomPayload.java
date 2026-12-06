package net.mcreator.cbcgc.network;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-to-trackers animation state; UUID prevents reusing an old entity ID after despawn. */
public record CbcGcAnimatedSymptomPayload(int entityId,UUID entityUuid,String symptom,int level,
        int total,int remaining,float yaw,float pitch) implements CustomPacketPayload {
    public static final Type<CbcGcAnimatedSymptomPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","animated_symptom"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcAnimatedSymptomPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcAnimatedSymptomPayload decode(RegistryFriendlyByteBuf b) {
            return new CbcGcAnimatedSymptomPayload(b.readVarInt(),b.readUUID(),b.readUtf(32),b.readVarInt(),
                    b.readVarInt(),b.readVarInt(),b.readFloat(),b.readFloat());
        }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcAnimatedSymptomPayload p) {
            b.writeVarInt(p.entityId); b.writeUUID(p.entityUuid); b.writeUtf(p.symptom,32); b.writeVarInt(p.level);
            b.writeVarInt(p.total); b.writeVarInt(p.remaining); b.writeFloat(p.yaw); b.writeFloat(p.pitch);
        }
    };
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
