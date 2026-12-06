package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Refresh only: cannot open a screen remotely or perform mutations. */
public record CbcGcProgressionDebugRequest(int targetId) implements CustomPacketPayload {
    public static final Type<CbcGcProgressionDebugRequest> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","progression_debug_request"));
    public static final StreamCodec<ByteBuf,CbcGcProgressionDebugRequest> STREAM_CODEC=
            ByteBufCodecs.VAR_INT.map(CbcGcProgressionDebugRequest::new,CbcGcProgressionDebugRequest::targetId);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
