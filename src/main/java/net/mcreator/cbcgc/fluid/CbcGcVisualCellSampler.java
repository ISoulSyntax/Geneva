package net.mcreator.cbcgc.fluid;

import java.util.Random;

/** Bounded reservoir for visual events only. Never mutates the gas field. */
public final class CbcGcVisualCellSampler {
    private final long[] keys;
    private final Random random=new Random(0);
    private int seen,size;
    public CbcGcVisualCellSampler(int capacity) {
        if(capacity<=0)throw new IllegalArgumentException("capacity");
        keys=new long[capacity];
    }
    public void reset(long seed) { seen=size=0;random.setSeed(seed); }
    public void offer(long key) {
        int index=seen<keys.length?seen:random.nextInt(seen+1);
        seen++;
        if(index<keys.length) { keys[index]=key;size=Math.min(seen,keys.length); }
    }
    public void shuffle() {
        // Client birth limits must not reintroduce a first-chunk preference.
        for(int i=size-1;i>0;i--) {
            int j=random.nextInt(i+1);
            long key=keys[i];keys[i]=keys[j];keys[j]=key;
        }
    }
    public int size() { return size; }
    public long key(int index) {
        if(index<0 || index>=size)throw new IndexOutOfBoundsException(index);
        return keys[index];
    }
}
