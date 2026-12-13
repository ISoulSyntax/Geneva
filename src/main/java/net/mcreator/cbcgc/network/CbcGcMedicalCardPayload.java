package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Sent only to the holder on use. No information is stored on the tradeable item. */
public record CbcGcMedicalCardPayload(String code,CompoundTag timers) implements CustomPacketPayload {
    public static final Type<CbcGcMedicalCardPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","medical_card"));
    public static final StreamCodec<ByteBuf,CbcGcMedicalCardPayload> STREAM_CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(64),CbcGcMedicalCardPayload::code,ByteBufCodecs.COMPOUND_TAG,
            CbcGcMedicalCardPayload::timers,CbcGcMedicalCardPayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
