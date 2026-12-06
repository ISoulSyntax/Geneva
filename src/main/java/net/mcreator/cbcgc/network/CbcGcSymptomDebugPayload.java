package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Debug UI request/response; the server validates the held debug item and catalog ID. */
public record CbcGcSymptomDebugPayload(boolean open,String symptom,int level) implements CustomPacketPayload {
    public static final Type<CbcGcSymptomDebugPayload> TYPE=
            new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","symptom_debug"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcSymptomDebugPayload> STREAM_CODEC=
            StreamCodec.composite(ByteBufCodecs.BOOL,CbcGcSymptomDebugPayload::open,
                    ByteBufCodecs.STRING_UTF8,CbcGcSymptomDebugPayload::symptom,
                    ByteBufCodecs.VAR_INT,CbcGcSymptomDebugPayload::level,CbcGcSymptomDebugPayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
