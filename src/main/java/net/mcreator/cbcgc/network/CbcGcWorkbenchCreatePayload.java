package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.mcreator.cbcgc.menu.ModuleConnectionRules;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Bounded snapshot of the actual active graph, validated atomically against server slots. */
public record CbcGcWorkbenchCreatePayload(int containerId,int[] edges) implements CustomPacketPayload {
    public static final Type<CbcGcWorkbenchCreatePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","workbench_create"));
    public static final StreamCodec<ByteBuf,CbcGcWorkbenchCreatePayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        if(p.edges.length>ModuleConnectionRules.MAX_EDGES)throw new IllegalArgumentException("Too many edges");
        b.writeInt(p.containerId);b.writeByte(p.edges.length);
        for(int edge:p.edges)b.writeInt(edge);
    },b->{
        int menu=b.readInt(),count=b.readUnsignedByte();
        if(count>ModuleConnectionRules.MAX_EDGES)throw new IllegalArgumentException("Too many edges");
        int[] edges=new int[count];for(int i=0;i<count;i++)edges[i]=b.readInt();
        return new CbcGcWorkbenchCreatePayload(menu,edges);
    });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
