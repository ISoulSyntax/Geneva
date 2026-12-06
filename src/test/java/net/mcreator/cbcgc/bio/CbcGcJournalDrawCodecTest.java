package net.mcreator.cbcgc.bio;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.mcreator.cbcgc.network.CbcGcJournalDrawPayload;
import net.mcreator.cbcgc.network.CbcGcJournalDrawingPayload;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcJournalDrawCodecTest {
    @Test void boundedStrokePacketRoundTrips() {
        var packet=new CbcGcJournalDrawPayload(4,UUID.randomUUID(),31,42,true,
                List.of(new CbcGcJournalDrawing.Segment(0,0,295,427)),UUID.randomUUID());
        var buffer=Unpooled.buffer();
        try {
            CbcGcJournalDrawPayload.STREAM_CODEC.encode(buffer,packet);
            assertEquals(packet,CbcGcJournalDrawPayload.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
    @Test void pageReplyHasFixedBoundedSize() {
        var buffer=Unpooled.buffer();
        var pixels=new byte[CbcGcJournalDrawing.BYTES];pixels[100]=17;
        var packet=new CbcGcJournalDrawingPayload(5,UUID.randomUUID(),3,7,pixels,UUID.randomUUID());
        try {
            CbcGcJournalDrawingPayload.STREAM_CODEC.encode(buffer,packet);
            assertEquals(CbcGcJournalDrawing.BYTES+44,buffer.readableBytes());
            var decoded=CbcGcJournalDrawingPayload.STREAM_CODEC.decode(buffer);
            assertEquals(packet.journalId(),decoded.journalId());assertEquals(3,decoded.page());
            assertEquals(packet.sheet(),decoded.sheet());
            assertArrayEquals(pixels,decoded.pixels());
        } finally {buffer.release();}
    }
}
