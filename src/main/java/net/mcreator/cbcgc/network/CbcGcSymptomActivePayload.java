package net.mcreator.cbcgc.network;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server-owned transient camera/input attack; never accepted from a client. */
public record CbcGcSymptomActivePayload(String symptom,int level,int ticks,float yaw,float pitch) implements CustomPacketPayload {
    public CbcGcSymptomActivePayload(String symptom,int level,int ticks){this(symptom,level,ticks,0,0);}
    public static final Type<CbcGcSymptomActivePayload> TYPE=
            new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","symptom_active"));
    public static final StreamCodec<io.netty.buffer.ByteBuf,CbcGcSymptomActivePayload> STREAM_CODEC=
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8,CbcGcSymptomActivePayload::symptom,
                    ByteBufCodecs.VAR_INT,CbcGcSymptomActivePayload::level,
                    ByteBufCodecs.VAR_INT,CbcGcSymptomActivePayload::ticks,
                    ByteBufCodecs.FLOAT,CbcGcSymptomActivePayload::yaw,
                    ByteBufCodecs.FLOAT,CbcGcSymptomActivePayload::pitch,CbcGcSymptomActivePayload::new);
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
