package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Zero unsubscribes; a fresh non-zero value identifies one client world and visibility interval. */
public record CbcGcOverlaySubscription(int generation) implements CustomPacketPayload {
    public static final Type<CbcGcOverlaySubscription> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","overlay_subscription"));
    public static final StreamCodec<ByteBuf,CbcGcOverlaySubscription> STREAM_CODEC=StreamCodec.of(
            (b,p)->b.writeInt(p.generation),b->new CbcGcOverlaySubscription(b.readInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
