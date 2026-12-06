package net.mcreator.cbcgc.network;
import java.util.UUID;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Public attachment only: no progress, temperature, countdown or completion flag. */
public record CbcGcThermometerWearPayload(int entity,UUID player,boolean wearing) implements CustomPacketPayload {
    public static final Type<CbcGcThermometerWearPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","thermometer_wear"));
    public static final StreamCodec<ByteBuf,CbcGcThermometerWearPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeInt(p.entity);b.writeLong(p.player.getMostSignificantBits());b.writeLong(p.player.getLeastSignificantBits());b.writeBoolean(p.wearing);
    },b->new CbcGcThermometerWearPayload(b.readInt(),new UUID(b.readLong(),b.readLong()),b.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
