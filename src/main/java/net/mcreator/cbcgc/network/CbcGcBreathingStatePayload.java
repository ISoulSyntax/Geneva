package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcBreathingStatePayload(int session,int level,int cycle,int tick,int successes,int flags) implements CustomPacketPayload {
    public static final Type<CbcGcBreathingStatePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","breathing_state"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcBreathingStatePayload> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::session,ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::level,
            ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::cycle,ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::tick,
            ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::successes,ByteBufCodecs.VAR_INT,CbcGcBreathingStatePayload::flags,CbcGcBreathingStatePayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
