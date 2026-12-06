package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcBloodMarkPayload(double x,double y,double z,int seed) implements CustomPacketPayload {
    public static final Type<CbcGcBloodMarkPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","blood_mark"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcBloodMarkPayload> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.DOUBLE,CbcGcBloodMarkPayload::x,ByteBufCodecs.DOUBLE,CbcGcBloodMarkPayload::y,
            ByteBufCodecs.DOUBLE,CbcGcBloodMarkPayload::z,ByteBufCodecs.INT,CbcGcBloodMarkPayload::seed,CbcGcBloodMarkPayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
