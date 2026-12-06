package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Authoritative bounded page reply; does not resend all journal sheets on each stroke. */
public record CbcGcJournalDrawingPayload(int containerId,UUID journalId,int page,int sequence,byte[] pixels,UUID sheet) implements CustomPacketPayload {
    public CbcGcJournalDrawingPayload(int containerId,UUID journalId,int page,int sequence,byte[] pixels) {
        this(containerId,journalId,page,sequence,pixels,new UUID(0,0));
    }
    public static final Type<CbcGcJournalDrawingPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","journal_drawing"));
    public static final StreamCodec<ByteBuf,CbcGcJournalDrawingPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeInt(p.containerId);b.writeLong(p.journalId.getMostSignificantBits());b.writeLong(p.journalId.getLeastSignificantBits());
        b.writeInt(p.page);b.writeInt(p.sequence);
        b.writeLong(p.sheet.getMostSignificantBits());b.writeLong(p.sheet.getLeastSignificantBits());
        if(p.pixels.length!=CbcGcJournalDrawing.BYTES)throw new IllegalArgumentException();
        b.writeBytes(p.pixels);
    },b->{
        int menu=b.readInt();UUID id=new UUID(b.readLong(),b.readLong());int page=b.readInt(),seq=b.readInt();
        UUID sheet=new UUID(b.readLong(),b.readLong());
        byte[] bytes=new byte[CbcGcJournalDrawing.BYTES];b.readBytes(bytes);
        return new CbcGcJournalDrawingPayload(menu,id,page,seq,bytes,sheet);
    });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
