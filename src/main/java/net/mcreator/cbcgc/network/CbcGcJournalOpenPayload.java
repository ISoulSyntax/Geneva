package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcJournalOpenPayload(boolean offhand, CompoundTag data) implements CustomPacketPayload {
    public static final Type<CbcGcJournalOpenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc", "journal_open"));
    public static final StreamCodec<ByteBuf,CbcGcJournalOpenPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CbcGcJournalOpenPayload::offhand, ByteBufCodecs.COMPOUND_TAG, CbcGcJournalOpenPayload::data, CbcGcJournalOpenPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
