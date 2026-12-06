package net.mcreator.cbcgc.bio;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcJournalDrawingTest {
    @Test void sheetDrawingIsIndependentOfPageAndOtherSheetsAndFollowsItsId() {
        var journal=new CompoundTag();var notes=new net.minecraft.nbt.ListTag();
        var first=new CompoundTag();var id=java.util.UUID.randomUUID();
        first.putUUID("Id",id);first.putInt("Page",2);notes.add(first);
        var second=new CompoundTag();var other=java.util.UUID.randomUUID();
        second.putUUID("Id",other);notes.add(second);journal.put("PhysicalSheets",notes);
        var pixels=new byte[CbcGcJournalDrawing.BYTES];
        CbcGcJournalDrawing.apply(pixels,new Segment(10,10,20,20),false);
        CbcGcJournalDrawing.write(journal,2,id,pixels);
        first.putInt("Page",9);
        assertArrayEquals(pixels,CbcGcJournalDrawing.read(journal.copy(),9,id));
        assertTrue(CbcGcJournalDrawing.blank(CbcGcJournalDrawing.read(journal,2)));
        assertTrue(CbcGcJournalDrawing.blank(CbcGcJournalDrawing.read(journal,9,other)));
    }
    @Test void canvasBudgetAllowsErasingAndExistingDrawingsAtCapacity() {
        var journal=new CompoundTag();var pages=new CompoundTag();
        var pixels=new byte[CbcGcJournalDrawing.BYTES];pixels[0]=1;
        for(int i=0;i<CbcGcJournalDrawing.MAX_CANVASES;i++)pages.putByteArray(Integer.toString(i),pixels);
        journal.put("Drawings",pages);
        assertTrue(CbcGcJournalDrawing.canStore(journal,0,CbcGcJournalDrawing.PAGE,pixels));
        assertFalse(CbcGcJournalDrawing.canStore(journal,0,java.util.UUID.randomUUID(),pixels));
        assertTrue(CbcGcJournalDrawing.canStore(journal,0,java.util.UUID.randomUUID(),new byte[CbcGcJournalDrawing.BYTES]));
    }
    @Test void continuousStrokeWorksInAllDirectionsAndAtEdges() {
        for(var line:List.of(new Segment(0,0,295,427),new Segment(295,427,0,0),
                new Segment(295,0,0,427),new Segment(0,20,295,20),new Segment(30,427,30,0))) {
            byte[] pixels=new byte[CbcGcJournalDrawing.BYTES];
            CbcGcJournalDrawing.apply(pixels,line,false);
            assertTrue(CbcGcJournalDrawing.pixel(pixels,line.x1(),line.y1()));
            assertTrue(CbcGcJournalDrawing.pixel(pixels,line.x2(),line.y2()));
            assertTrue(CbcGcJournalDrawing.pixel(pixels,(line.x1()+line.x2())/2,(line.y1()+line.y2())/2));
        }
    }
    @Test void eraserRemovesOnlyTouchedGraphite() {
        byte[] pixels=new byte[CbcGcJournalDrawing.BYTES];
        CbcGcJournalDrawing.apply(pixels,new Segment(10,40,200,40),false);
        CbcGcJournalDrawing.apply(pixels,new Segment(100,30,100,50),true);
        assertFalse(CbcGcJournalDrawing.pixel(pixels,100,40));
        assertTrue(CbcGcJournalDrawing.pixel(pixels,50,40));
        assertTrue(CbcGcJournalDrawing.pixel(pixels,150,40));
    }
    @Test void pageStorageIsIsolatedDefensiveAndClearsEmptyCanvases() {
        var data=new CompoundTag();byte[] pixels=new byte[CbcGcJournalDrawing.BYTES];
        CbcGcJournalDrawing.apply(pixels,new Segment(5,5,20,20),false);
        CbcGcJournalDrawing.write(data,0,pixels);
        assertArrayEquals(pixels,CbcGcJournalDrawing.read(data.copy(),0));
        assertArrayEquals(new byte[CbcGcJournalDrawing.BYTES],CbcGcJournalDrawing.read(data,1));
        pixels[0]=42;assertNotEquals(42,CbcGcJournalDrawing.read(data,0)[0]);
        CbcGcJournalDrawing.write(data,0,new byte[CbcGcJournalDrawing.BYTES]);
        assertTrue(data.getCompound("Drawings").isEmpty());
    }
    @Test void invalidPagesCoordinatesAndOversizedBatchesAreRejected() {
        var dot=List.of(new Segment(0,0,0,0));
        assertTrue(CbcGcJournalDrawing.valid(31,dot));
        assertFalse(CbcGcJournalDrawing.valid(-1,dot));assertFalse(CbcGcJournalDrawing.valid(32,dot));
        assertFalse(CbcGcJournalDrawing.valid(0,List.of()));
        assertFalse(CbcGcJournalDrawing.valid(0,java.util.Collections.nCopies(65,dot.getFirst())));
        assertFalse(CbcGcJournalDrawing.valid(0,List.of(new Segment(-1,0,0,0))));
        assertFalse(CbcGcJournalDrawing.valid(0,List.of(new Segment(0,0,296,428))));
    }
    @Test void boundedStorageAndMalformedOldCanvasCannotAllocateUnboundedMemory() {
        assertTrue(CbcGcJournalDrawing.BYTES*32<512*1024);
        var data=new CompoundTag();var pages=new CompoundTag();pages.putByteArray("0",new byte[]{1,2});
        data.put("Drawings",pages);
        assertArrayEquals(new byte[CbcGcJournalDrawing.BYTES],CbcGcJournalDrawing.read(data,0));
    }
}
