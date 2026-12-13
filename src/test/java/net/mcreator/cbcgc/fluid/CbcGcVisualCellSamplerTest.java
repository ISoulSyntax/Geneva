package net.mcreator.cbcgc.fluid;

import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;

class CbcGcVisualCellSamplerTest {
    @Test void denseFirstChunkDoesNotStarveOtherChunks() {
        var sampler=new CbcGcVisualCellSampler(512);
        sampler.reset(100);
        for(long key=0;key<4096;key++)sampler.offer(key);
        sampler.shuffle();
        var unique=new HashSet<Long>();
        int[] chunks=new int[8];
        for(int i=0;i<sampler.size();i++) {
            long key=sampler.key(i);
            assertTrue(unique.add(key));
            chunks[(int)(key/512)]++;
        }
        assertEquals(512,sampler.size());
        for(int count:chunks)assertTrue(count>25 && count<110);
        // Even the first client-limited subset spans all source chunks.
        var firstChunks=new HashSet<Long>();
        for(int i=0;i<36;i++)firstChunks.add(sampler.key(i)/512);
        assertEquals(8,firstChunks.size());
    }
    @Test void resetClearsPreviousWorldKeysAndSmallSamplesKeepEveryCell() {
        var sampler=new CbcGcVisualCellSampler(16);
        for(int i=0;i<100;i++)sampler.offer(i);
        sampler.reset(9);
        assertEquals(0,sampler.size());
        assertThrows(IndexOutOfBoundsException.class,()->sampler.key(0));
        sampler.offer(200);sampler.offer(201);sampler.shuffle();
        assertEquals(2,sampler.size());
        assertEquals(401,sampler.key(0)+sampler.key(1));
    }
}
