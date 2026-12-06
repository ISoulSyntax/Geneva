package net.mcreator.cbcgc.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** S2C only: a block-owned jet has no entity/aim packets and uses its own server trace. */
public record CbcGcFlameStandPayload(BlockPos pos,Vec3 start,Vec3 end,float pressure,boolean active) implements CustomPacketPayload {
    public static final Type<CbcGcFlameStandPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","flame_stand"));
    public static final StreamCodec<RegistryFriendlyByteBuf,CbcGcFlameStandPayload> STREAM_CODEC=new StreamCodec<>() {
        @Override public CbcGcFlameStandPayload decode(RegistryFriendlyByteBuf b) {
            return new CbcGcFlameStandPayload(b.readBlockPos(),new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),
                    new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),b.readFloat(),b.readBoolean());
        }
        @Override public void encode(RegistryFriendlyByteBuf b,CbcGcFlameStandPayload p) {
            b.writeBlockPos(p.pos); b.writeDouble(p.start.x); b.writeDouble(p.start.y); b.writeDouble(p.start.z);
            b.writeDouble(p.end.x); b.writeDouble(p.end.y); b.writeDouble(p.end.z); b.writeFloat(p.pressure); b.writeBoolean(p.active);
        }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
