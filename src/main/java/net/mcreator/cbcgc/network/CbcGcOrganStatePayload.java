package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only the affected player's own gameplay state, not infection identifiers or secret codes. */
public record CbcGcOrganStatePayload(int respiratory,int nervous,int circulatory,int digestive,double stamina,boolean locked,int delayTicks) implements CustomPacketPayload {
    public CbcGcOrganStatePayload(int respiratory,int nervous,int circulatory,int digestive,double stamina,boolean locked) {
        this(respiratory,nervous,circulatory,digestive,stamina,locked,0);
    }
    public static final Type<CbcGcOrganStatePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","organ_state"));
    public static final StreamCodec<ByteBuf,CbcGcOrganStatePayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcOrganStatePayload decode(ByteBuf buffer) {
            return new CbcGcOrganStatePayload(ByteBufCodecs.VAR_INT.decode(buffer),ByteBufCodecs.VAR_INT.decode(buffer),
                    ByteBufCodecs.VAR_INT.decode(buffer),ByteBufCodecs.VAR_INT.decode(buffer),
                    buffer.readDouble(),buffer.readBoolean(),ByteBufCodecs.VAR_INT.decode(buffer));
        }
        @Override public void encode(ByteBuf buffer,CbcGcOrganStatePayload value) {
            ByteBufCodecs.VAR_INT.encode(buffer,value.respiratory());ByteBufCodecs.VAR_INT.encode(buffer,value.nervous());
            ByteBufCodecs.VAR_INT.encode(buffer,value.circulatory());ByteBufCodecs.VAR_INT.encode(buffer,value.digestive());
            buffer.writeDouble(value.stamina());buffer.writeBoolean(value.locked());ByteBufCodecs.VAR_INT.encode(buffer,value.delayTicks());
        }
    };
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
