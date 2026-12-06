package net.mcreator.cbcgc.network;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record CbcGcExaminationActionPayload(UUID session,int action) implements CustomPacketPayload {
    public static final int ACCEPT=0,CANCEL=1,PRINT=2,LEFT=3,RIGHT=4;
    public static final Type<CbcGcExaminationActionPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","examination_action"));
    public static final StreamCodec<ByteBuf,CbcGcExaminationActionPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeLong(p.session.getMostSignificantBits());b.writeLong(p.session.getLeastSignificantBits());b.writeByte(p.action);
    },b->new CbcGcExaminationActionPayload(new UUID(b.readLong(),b.readLong()),b.readUnsignedByte()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
