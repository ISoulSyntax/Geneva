package net.mcreator.cbcgc.client.ui;

import io.netty.buffer.Unpooled;
import net.mcreator.cbcgc.menu.ModuleConnectionRules;
import net.mcreator.cbcgc.network.CbcGcWorkbenchCreatePayload;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkbenchCreateCodecTest {
    @Test void graphSnapshotRoundTripsWithoutTrustingClientResultFlag() {
        var buffer=Unpooled.buffer();
        try {
            int[] edges={ModuleConnectionRules.encode(0,1),ModuleConnectionRules.encode(1,2)};
            CbcGcWorkbenchCreatePayload.STREAM_CODEC.encode(buffer,new CbcGcWorkbenchCreatePayload(7,edges));
            var decoded=CbcGcWorkbenchCreatePayload.STREAM_CODEC.decode(buffer);
            assertEquals(7,decoded.containerId());assertArrayEquals(edges,decoded.edges());
        } finally {buffer.release();}
    }
    @Test void oversizedGraphIsRejectedBeforeAllocation() {
        var buffer=Unpooled.buffer();
        try {
            buffer.writeInt(7);buffer.writeByte(255);
            assertThrows(IllegalArgumentException.class,()->CbcGcWorkbenchCreatePayload.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
}
