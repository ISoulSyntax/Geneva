package net.mcreator.cbcgc.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** C2S: только направление собственного оружия. Нет позиции, цели, урона или расхода. */
public record CbcGcFlameAimPayload(long sequence,float yaw,float pitch) implements CustomPacketPayload {
    public static final Type<CbcGcFlameAimPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","flame_aim"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcFlameAimPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcFlameAimPayload decode(RegistryFriendlyByteBuf b) { return new CbcGcFlameAimPayload(b.readVarLong(),b.readFloat(),b.readFloat()); }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcFlameAimPayload p) { b.writeVarLong(p.sequence); b.writeFloat(p.yaw); b.writeFloat(p.pitch); }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
