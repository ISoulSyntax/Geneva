package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcBreathingInputPayload(int session,int cycle,int action) implements CustomPacketPayload {
    public static final Type<CbcGcBreathingInputPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","breathing_input"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcBreathingInputPayload> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,CbcGcBreathingInputPayload::session,ByteBufCodecs.VAR_INT,CbcGcBreathingInputPayload::cycle,
            ByteBufCodecs.VAR_INT,CbcGcBreathingInputPayload::action,CbcGcBreathingInputPayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
