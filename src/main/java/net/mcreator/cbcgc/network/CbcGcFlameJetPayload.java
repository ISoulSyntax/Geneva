package net.mcreator.cbcgc.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public record CbcGcFlameJetPayload(int owner,Vec3 start,Vec3 end,float pressure,boolean impact) implements CustomPacketPayload {
    public static final Type<CbcGcFlameJetPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","flame_jet"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcFlameJetPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcFlameJetPayload decode(RegistryFriendlyByteBuf b) {
            return new CbcGcFlameJetPayload(b.readVarInt(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
                    new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readBoolean());
        }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcFlameJetPayload p) {
            b.writeVarInt(p.owner);
            b.writeDouble(p.start.x); b.writeDouble(p.start.y); b.writeDouble(p.start.z);
            b.writeDouble(p.end.x); b.writeDouble(p.end.y); b.writeDouble(p.end.z);
            b.writeFloat(p.pressure); b.writeBoolean(p.impact);
        }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
