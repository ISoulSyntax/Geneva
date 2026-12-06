package net.mcreator.cbcgc.network;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Sender can retrieve only their own underarm item; no target or client-owned result is accepted. */
public record CbcGcThermometerRemovePayload() implements CustomPacketPayload {
    public static final Type<CbcGcThermometerRemovePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","thermometer_remove"));
    public static final StreamCodec<ByteBuf,CbcGcThermometerRemovePayload> STREAM_CODEC=
            StreamCodec.of((b,p)->{},b->new CbcGcThermometerRemovePayload());
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
