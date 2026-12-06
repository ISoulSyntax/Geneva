package net.mcreator.cbcgc.client.ui;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.mcreator.cbcgc.network.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExaminationPayloadTest {
    @Test void commandTokenAndActionRoundTrip() {
        var buffer=Unpooled.buffer();
        try {
            var p=new CbcGcExaminationActionPayload(UUID.randomUUID(),2);
            CbcGcExaminationActionPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,CbcGcExaminationActionPayload.STREAM_CODEC.decode(buffer));assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void stateRoundTripPreservesRolesWithoutNeedingHiddenBlueprints() {
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try {
            var p=new CbcGcExaminationStatePayload(UUID.randomUUID(),2,3,true,"patient","doctor",0,20,1);
            CbcGcExaminationStatePayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,CbcGcExaminationStatePayload.STREAM_CODEC.decode(buffer));assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void wornThermometerSyncContainsAttachmentIdentityButNoCountdownOrReading() {
        var buffer=Unpooled.buffer();
        try {
            var p=new CbcGcThermometerWearPayload(7,UUID.randomUUID(),true);
            CbcGcThermometerWearPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(21,buffer.readableBytes());
            assertEquals(p,CbcGcThermometerWearPayload.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void retrievalCommandCannotChooseSomebodyElseOrSupplyAResult() {
        var buffer=Unpooled.buffer();
        try {
            var p=new CbcGcThermometerRemovePayload();
            CbcGcThermometerRemovePayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(0,buffer.readableBytes());
            assertEquals(p,CbcGcThermometerRemovePayload.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
}
