package net.mcreator.cbcgc.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

/** Server validates the active menu, held journal, item and all placement bounds. */
public record CbcGcJournalSheetPayload(int containerId,int operation,UUID note,int page,int x,int y,int angle,boolean pinned,int scale,int sequence) implements CustomPacketPayload {
    public CbcGcJournalSheetPayload(int containerId,int operation,UUID note,int page,int x,int y,int angle,boolean pinned,int scale) {
        this(containerId,operation,note,page,x,y,angle,pinned,scale,0);
    }
    public CbcGcJournalSheetPayload(int containerId,int operation,UUID note,int page,int x,int y,int angle,boolean pinned) {
        this(containerId,operation,note,page,x,y,angle,pinned,700);
    }
    public static final Type<CbcGcJournalSheetPayload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cbc_gc","journal_sheet"));
    public static final StreamCodec<ByteBuf,CbcGcJournalSheetPayload> STREAM_CODEC=StreamCodec.of(
            (buf,p)->{ByteBufCodecs.VAR_INT.encode(buf,p.containerId);ByteBufCodecs.VAR_INT.encode(buf,p.operation);
                UUIDUtil.STREAM_CODEC.encode(buf,p.note);ByteBufCodecs.VAR_INT.encode(buf,p.page);
                ByteBufCodecs.VAR_INT.encode(buf,p.x);ByteBufCodecs.VAR_INT.encode(buf,p.y);
                ByteBufCodecs.VAR_INT.encode(buf,p.angle);ByteBufCodecs.BOOL.encode(buf,p.pinned);ByteBufCodecs.VAR_INT.encode(buf,p.scale);ByteBufCodecs.VAR_INT.encode(buf,p.sequence);},
            buf->new CbcGcJournalSheetPayload(ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),
                UUIDUtil.STREAM_CODEC.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.BOOL.decode(buf),ByteBufCodecs.VAR_INT.decode(buf),ByteBufCodecs.VAR_INT.decode(buf)));
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
