package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CbcGcJournalDrawPayload(int containerId,UUID journalId,int page,int sequence,
        boolean erase,List<Segment> segments,UUID sheet) implements CustomPacketPayload {
    public CbcGcJournalDrawPayload(int containerId,UUID journalId,int page,int sequence,boolean erase,List<Segment> segments) {
        this(containerId,journalId,page,sequence,erase,segments,new UUID(0,0));
    }
    public CbcGcJournalDrawPayload {segments=List.copyOf(segments);}
    public static final Type<CbcGcJournalDrawPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","journal_draw"));
    public static final StreamCodec<ByteBuf,CbcGcJournalDrawPayload> STREAM_CODEC=StreamCodec.of((b,p)->{
        b.writeInt(p.containerId);b.writeLong(p.journalId.getMostSignificantBits());b.writeLong(p.journalId.getLeastSignificantBits());
        b.writeInt(p.page);b.writeInt(p.sequence);b.writeBoolean(p.erase);
        b.writeLong(p.sheet.getMostSignificantBits());b.writeLong(p.sheet.getLeastSignificantBits());
        if(p.segments.size()>CbcGcJournalDrawing.MAX_SEGMENTS)throw new IllegalArgumentException("Too many segments");
        b.writeByte(p.segments.size());
        for(var s:p.segments){b.writeShort(s.x1());b.writeShort(s.y1());b.writeShort(s.x2());b.writeShort(s.y2());}
    },b->{
        int menu=b.readInt();UUID id=new UUID(b.readLong(),b.readLong());
        int page=b.readInt(),seq=b.readInt();boolean erase=b.readBoolean();
        UUID sheet=new UUID(b.readLong(),b.readLong());int count=b.readUnsignedByte();
        if(count>CbcGcJournalDrawing.MAX_SEGMENTS)throw new IllegalArgumentException("Too many segments");
        var segments=new ArrayList<Segment>();
        for(int i=0;i<count;i++)segments.add(new Segment(b.readShort(),b.readShort(),b.readShort(),b.readShort()));
        return new CbcGcJournalDrawPayload(menu,id,page,seq,erase,segments,sheet);
    });
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
