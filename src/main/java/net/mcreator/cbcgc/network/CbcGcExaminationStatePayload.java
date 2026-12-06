package net.mcreator.cbcgc.network;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
/** Only the examiner receives acoustic mode or an observed reflex movement. Neither is printed on paper. */
public record CbcGcExaminationStatePayload(UUID session,int kind,int stage,boolean examiner,String patient,String doctor,
                                          int elapsed,int observation,int side) implements CustomPacketPayload {
    public static final int PENDING=0,ACTIVE=1,ENDED=2,TAP=3;
    public static final Type<CbcGcExaminationStatePayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","examination_state"));
    public static final StreamCodec<FriendlyByteBuf,CbcGcExaminationStatePayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeUUID(p.session);b.writeByte(p.kind);b.writeByte(p.stage);b.writeBoolean(p.examiner);
        b.writeUtf(p.patient,64);b.writeUtf(p.doctor,64);b.writeInt(p.elapsed);b.writeInt(p.observation);b.writeInt(p.side);
    },b->new CbcGcExaminationStatePayload(b.readUUID(),b.readUnsignedByte(),b.readUnsignedByte(),b.readBoolean(),
            b.readUtf(64),b.readUtf(64),b.readInt(),b.readInt(),b.readInt()));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
