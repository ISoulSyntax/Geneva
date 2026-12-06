package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-authoritative remaining lock duration for the vomiting attack. Zero clears the client lock. */
public record CbcGcVomitingLockPayload(int ticks) implements CustomPacketPayload {
    public static final Type<CbcGcVomitingLockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","vomiting_lock"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcVomitingLockPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT,CbcGcVomitingLockPayload::ticks,CbcGcVomitingLockPayload::new);
    public CbcGcVomitingLockPayload { ticks=Math.max(0,Math.min(20*10,ticks)); }
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
