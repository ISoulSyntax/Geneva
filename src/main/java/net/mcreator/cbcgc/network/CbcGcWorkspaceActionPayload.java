package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Small commands only; clients cannot replace the shared graph or another player's positions. */
public record CbcGcWorkspaceActionPayload(int containerId,int sequence,int action,int module,int slot,int target,int targetSlot,
                                         double x,double y) implements CustomPacketPayload {
    public static final int BEGIN=0,MOVE=1,END=2,CONNECT=3,DISCONNECT=4,PLACE=5;
    public static final Type<CbcGcWorkspaceActionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","workspace_action"));
    public static final StreamCodec<ByteBuf,CbcGcWorkspaceActionPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeInt(p.containerId);b.writeInt(p.sequence);b.writeByte(p.action);b.writeInt(p.module);b.writeInt(p.slot);
        b.writeInt(p.target);b.writeInt(p.targetSlot);b.writeDouble(p.x);b.writeDouble(p.y);
    },b->new CbcGcWorkspaceActionPayload(b.readInt(),b.readInt(),b.readUnsignedByte(),b.readInt(),b.readInt(),b.readInt(),b.readInt(),b.readDouble(),b.readDouble()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
