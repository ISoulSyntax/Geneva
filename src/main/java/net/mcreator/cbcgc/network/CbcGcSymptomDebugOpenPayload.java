package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server acknowledgement that opens the debug catalog. */
public record CbcGcSymptomDebugOpenPayload() implements CustomPacketPayload {
    public static final Type<CbcGcSymptomDebugOpenPayload> TYPE=
            new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","symptom_debug_open"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcSymptomDebugOpenPayload> STREAM_CODEC=
            StreamCodec.unit(new CbcGcSymptomDebugOpenPayload());
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
