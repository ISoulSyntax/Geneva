package net.mcreator.cbcgc.network;

import java.util.List;
import java.util.ArrayList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** S2C: серверная геометрия той же струи, которая участвует в попаданиях. */
public record CbcGcFlamePathPayload(int owner,float pressure,List<Vec3> points) implements CustomPacketPayload {
    public CbcGcFlamePathPayload { points=List.copyOf(points); if(points.size()<2 || points.size()>17) throw new IllegalArgumentException("flame path size"); }
    public static final Type<CbcGcFlamePathPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","flame_path"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcFlamePathPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcFlamePathPayload decode(RegistryFriendlyByteBuf b) {
            int owner=b.readVarInt(); float pressure=b.readFloat(); int count=b.readVarInt();
            if(count<2 || count>17) throw new IllegalArgumentException("flame path size");
            var points=new ArrayList<Vec3>(count);
            for(int i=0;i<count;i++) points.add(new Vec3(b.readDouble(),b.readDouble(),b.readDouble()));
            return new CbcGcFlamePathPayload(owner,pressure,points);
        }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcFlamePathPayload p) {
            b.writeVarInt(p.owner); b.writeFloat(p.pressure); b.writeVarInt(p.points.size());
            for(Vec3 v:p.points) { b.writeDouble(v.x); b.writeDouble(v.y); b.writeDouble(v.z); }
        }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
