package net.mcreator.cbcgc.client.ui;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.mcreator.cbcgc.menu.ModuleConnectionRules;
import net.mcreator.cbcgc.network.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkspacePayloadTest {
    @Test void commandRoundTripPreservesTargetPortSequenceAndCoordinates() {
        var buffer=Unpooled.buffer();
        try {
            var input=new CbcGcWorkspaceActionPayload(7,12,CbcGcWorkspaceActionPayload.CONNECT,2,1,5,0,320.25,145.5);
            CbcGcWorkspaceActionPayload.STREAM_CODEC.encode(buffer,input);
            assertEquals(input,CbcGcWorkspaceActionPayload.STREAM_CODEC.decode(buffer));
            assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void snapshotRoundTripHasFixedBoundedArraysAndAcknowledgement() {
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try {
            int[] p=new int[ModuleConnectionRules.COUNT*2],locks=new int[ModuleConnectionRules.COUNT];
            p[0]=320250;locks[0]=2;
            var input=new CbcGcWorkspaceSnapshotPayload(8,21,17,p,locks,"E 0 1 0 0 0\n");
            CbcGcWorkspaceSnapshotPayload.STREAM_CODEC.encode(buffer,input);
            var output=CbcGcWorkspaceSnapshotPayload.STREAM_CODEC.decode(buffer);
            assertEquals(input.containerId(),output.containerId());assertEquals(input.revision(),output.revision());
            assertEquals(17,output.acknowledged());assertArrayEquals(p,output.positions());assertArrayEquals(locks,output.locks());
            assertEquals(input.links(),output.links());assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void snapshotRejectsUnboundedOrTruncatedInput() {
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try {
            assertThrows(IllegalArgumentException.class,()->CbcGcWorkspaceSnapshotPayload.STREAM_CODEC.encode(buffer,
                    new CbcGcWorkspaceSnapshotPayload(1,1,1,new int[0],new int[0],"")));
            buffer.clear();
            assertThrows(IndexOutOfBoundsException.class,()->CbcGcWorkspaceSnapshotPayload.STREAM_CODEC.decode(buffer));
        } finally {buffer.release();}
    }
}
