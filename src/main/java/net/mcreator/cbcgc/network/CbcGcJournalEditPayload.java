package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public record CbcGcJournalEditPayload(boolean offhand, UUID journalId, String genome, String name) implements CustomPacketPayload {
    public static final Type<CbcGcJournalEditPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc", "journal_edit"));
    public static final StreamCodec<ByteBuf,CbcGcJournalEditPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CbcGcJournalEditPayload::offhand, UUIDUtil.STREAM_CODEC, CbcGcJournalEditPayload::journalId,
            ByteBufCodecs.STRING_UTF8, CbcGcJournalEditPayload::genome,
            ByteBufCodecs.STRING_UTF8, CbcGcJournalEditPayload::name, CbcGcJournalEditPayload::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
