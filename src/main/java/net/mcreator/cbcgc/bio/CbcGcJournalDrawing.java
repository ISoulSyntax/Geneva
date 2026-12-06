package net.mcreator.cbcgc.bio;

import java.util.List;
import net.minecraft.nbt.CompoundTag;

/** Bounded monochrome graphite canvas, independent for each physical book page. */
public final class CbcGcJournalDrawing {
    public static final java.util.UUID PAGE=new java.util.UUID(0,0);
    public static final int MAX_CANVASES=48;
    public static int storedCanvases(CompoundTag journal) {
        int count=journal.getCompound("Drawings").size();
        var notes=journal.getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i=0;i<notes.size();i++)if(notes.getCompound(i).getByteArray("Ink").length==BYTES)count++;
        return count;
    }
    public static boolean blank(byte[] pixels){for(byte b:pixels)if(b!=0)return false;return true;}
    public static boolean canStore(CompoundTag journal,int page,java.util.UUID sheet,byte[] pixels) {
        return blank(pixels) || !blank(read(journal,page,sheet)) || storedCanvases(journal)<MAX_CANVASES;
    }
    public static boolean isPage(java.util.UUID sheet){return PAGE.equals(sheet);}
    public static CompoundTag note(CompoundTag journal,java.util.UUID sheet) {
        var notes=journal.getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND);
        for(int i=0;i<notes.size();i++) {
            var n=notes.getCompound(i);
            if(n.hasUUID("Id") && n.getUUID("Id").equals(sheet))return n;
        }
        return null;
    }
    public static byte[] read(CompoundTag journal,int page,java.util.UUID sheet) {
        if(isPage(sheet))return read(journal,page);
        var n=note(journal,sheet);
        byte[] bytes=n==null?new byte[0]:n.getByteArray("Ink");
        return bytes.length==BYTES?bytes.clone():new byte[BYTES];
    }
    public static void write(CompoundTag journal,int page,java.util.UUID sheet,byte[] pixels) {
        if(isPage(sheet)){write(journal,page,pixels);return;}
        var n=note(journal,sheet);
        if(n==null || pixels.length!=BYTES)throw new IllegalArgumentException("Unknown sheet");
        boolean blank=true;for(byte b:pixels)if(b!=0){blank=false;break;}
        if(blank)n.remove("Ink");else n.putByteArray("Ink",pixels.clone());
    }
    public static final int WIDTH=296,HEIGHT=428,BYTES=(WIDTH*HEIGHT+7)/8,MAX_SEGMENTS=64;
    public record Segment(int x1,int y1,int x2,int y2) {
        public boolean valid(){return inside(x1,y1) && inside(x2,y2);}
    }
    public static boolean inside(int x,int y){return x>=0 && x<WIDTH && y>=0 && y<HEIGHT;}
    public static boolean valid(int page,List<Segment> segments) {
        return page>=0 && page<CbcGcJournalSheets.MAX_PAGES && !segments.isEmpty()
                && segments.size()<=MAX_SEGMENTS && segments.stream().allMatch(Segment::valid);
    }
    public static byte[] read(CompoundTag journal,int page) {
        byte[] bytes=journal.getCompound("Drawings").getByteArray(Integer.toString(page));
        return bytes.length==BYTES?bytes.clone():new byte[BYTES];
    }
    public static void write(CompoundTag journal,int page,byte[] pixels) {
        if(page<0 || page>=CbcGcJournalSheets.MAX_PAGES || pixels.length!=BYTES)throw new IllegalArgumentException();
        var drawings=journal.getCompound("Drawings").copy();
        boolean blank=true;for(byte b:pixels)if(b!=0){blank=false;break;}
        if(blank)drawings.remove(Integer.toString(page));
        else drawings.putByteArray(Integer.toString(page),pixels.clone());
        journal.put("Drawings",drawings);
    }
    public static boolean pixel(byte[] pixels,int x,int y) {
        int bit=y*WIDTH+x;return (pixels[bit>>3]&(1<<(bit&7)))!=0;
    }
    public static void apply(byte[] pixels,Segment segment,boolean erase) {
        if(pixels.length!=BYTES || !segment.valid())throw new IllegalArgumentException();
        int x=segment.x1,y=segment.y1,dx=Math.abs(segment.x2-x),dy=-Math.abs(segment.y2-y);
        int sx=x<segment.x2?1:-1,sy=y<segment.y2?1:-1,error=dx+dy;
        while(true) {
            int radius=erase?9:1;
            for(int oy=-radius;oy<=radius;oy++)for(int ox=-radius;ox<=radius;ox++)
                if(ox*ox+oy*oy<=radius*radius && inside(x+ox,y+oy)) {
                    int bit=(y+oy)*WIDTH+x+ox,mask=1<<(bit&7);
                    if(erase)pixels[bit>>3]&=(byte)~mask;else pixels[bit>>3]|=(byte)mask;
                }
            if(x==segment.x2 && y==segment.y2)break;
            int twice=2*error;
            if(twice>=dy){error+=dy;x+=sx;}
            if(twice<=dx){error+=dx;y+=sy;}
        }
    }
    private CbcGcJournalDrawing(){ }
}
