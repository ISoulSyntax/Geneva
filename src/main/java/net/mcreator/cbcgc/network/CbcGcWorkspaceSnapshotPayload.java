package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.menu.ModuleConnectionRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Per-menu snapshot: positions, topology and lock states (0 free, 1 yours, 2 another viewer). */
public record CbcGcWorkspaceSnapshotPayload(int containerId,long revision,int acknowledged,int[] positions,int[] locks,String links)
        implements CustomPacketPayload {
    public static final Type<CbcGcWorkspaceSnapshotPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","workspace_snapshot"));
    public static final StreamCodec<FriendlyByteBuf,CbcGcWorkspaceSnapshotPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeInt(p.containerId);b.writeLong(p.revision);b.writeInt(p.acknowledged);
        if(p.positions.length!=ModuleConnectionRules.COUNT*2 || p.locks.length!=ModuleConnectionRules.COUNT)
            throw new IllegalArgumentException("Invalid workspace size");
        for(int v:p.positions)b.writeInt(v);
        for(int v:p.locks)b.writeByte(v);
        b.writeUtf(p.links,65536);
    },b->{
        int menu=b.readInt();long revision=b.readLong();int acknowledged=b.readInt();
        int[] positions=new int[ModuleConnectionRules.COUNT*2],locks=new int[ModuleConnectionRules.COUNT];
        for(int i=0;i<positions.length;i++)positions[i]=b.readInt();
        for(int i=0;i<locks.length;i++)locks[i]=b.readUnsignedByte();
        return new CbcGcWorkspaceSnapshotPayload(menu,revision,acknowledged,positions,locks,b.readUtf(65536));
    });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
