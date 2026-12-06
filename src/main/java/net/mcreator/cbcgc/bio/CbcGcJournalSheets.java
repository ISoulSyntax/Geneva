package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.item.CbcGcLabJournalItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

import java.util.Optional;
import java.util.UUID;

/** Server-side physical sheets, separate from legacy copied reports and aliases. */
public final class CbcGcJournalSheets {
    public static final int MAX_SHEETS=64, MAX_PAGES=32, COORD_MAX=1000, MAX_ANGLE=20;
    private static final String SHEETS="PhysicalSheets";

    public static final int MIN_SCALE=450, MAX_SCALE=1200, DEFAULT_SCALE=700;
    public record Placement(int page,int x,int y,int angle,boolean pinned,int scale) {
        public Placement(int page,int x,int y,int angle,boolean pinned) {
            this(page,x,y,angle,pinned,DEFAULT_SCALE);
        }
        public boolean valid() {
            return page>=0 && page<MAX_PAGES && x>=0 && x<=COORD_MAX && y>=0 && y<=COORD_MAX
                    && angle>=-MAX_ANGLE && angle<=MAX_ANGLE && scale>=MIN_SCALE && scale<=MAX_SCALE;
        }
    }
    private static ListTag sheets(CompoundTag journal) {return journal.getList(SHEETS,Tag.TAG_COMPOUND).copy();}
    private static int index(ListTag sheets,UUID id) {
        for(int i=0;i<sheets.size();i++)if(sheets.getCompound(i).hasUUID("Id") && sheets.getCompound(i).getUUID("Id").equals(id))return i;
        return -1;
    }
    private static void store(ItemStack journal,CompoundTag data,ListTag sheets) {
        data.put(SHEETS,sheets);
        CustomData.update(DataComponents.CUSTOM_DATA,journal,root->root.put("cbc_gc_journal",data));
    }
    private static void writePlacement(CompoundTag note,Placement placement) {
        note.putInt("Page",placement.page());note.putInt("X",placement.x());note.putInt("Y",placement.y());
        note.putInt("Angle",placement.angle());note.putBoolean("Pinned",placement.pinned());note.putInt("Scale",placement.scale());
    }
    /** Caller must first validate the report and remove one sheet from the source only after success. */
    public static Optional<UUID> insert(ItemStack journal,ItemStack sheet,Placement placement,HolderLookup.Provider registries) {
        if(!placement.valid() || !sheet.is(Items.PAPER) || !CbcGcMedicalReport.get(sheet).hasUUID("Snapshot"))return Optional.empty();
        var data=CbcGcLabJournalItem.data(journal);
        if(!data.hasUUID("Id"))return Optional.empty();
        var ink=sheet.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getByteArray("cbc_gc_journal_ink");
        if(ink.length==CbcGcJournalDrawing.BYTES && !CbcGcJournalDrawing.blank(ink)
                && CbcGcJournalDrawing.storedCanvases(data)>=CbcGcJournalDrawing.MAX_CANVASES)return Optional.empty();
        var notes=sheets(data);if(notes.size()>=MAX_SHEETS)return Optional.empty();
        UUID id;do{id=UUID.randomUUID();}while(index(notes,id)>=0);
        var note=new CompoundTag();note.putUUID("Id",id);writePlacement(note,placement);
        var stored=sheet.copyWithCount(1);
        if(stored.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains("cbc_gc_journal_ink"))
            CustomData.update(DataComponents.CUSTOM_DATA,stored,root->root.remove("cbc_gc_journal_ink"));
        note.put("Item",stored.save(registries));notes.add(note);
        if(ink.length==CbcGcJournalDrawing.BYTES && !CbcGcJournalDrawing.blank(ink))note.putByteArray("Ink",ink);
        store(journal,data,notes);return Optional.of(id);
    }
    /** Moving a pinned note requires an explicit unpin operation first. */
    public static boolean move(ItemStack journal,UUID id,Placement placement) {
        if(!placement.valid())return false;
        var data=CbcGcLabJournalItem.data(journal);var notes=sheets(data);int i=index(notes,id);
        if(i<0 || notes.getCompound(i).getBoolean("Pinned"))return false;
        var note=notes.getCompound(i).copy();writePlacement(note,placement);
        // Most recently moved note is drawn above earlier notes; list order is the z-order.
        notes.remove(i);notes.add(note);store(journal,data,notes);return true;
    }
    public static boolean pin(ItemStack journal,UUID id,boolean pinned) {
        var data=CbcGcLabJournalItem.data(journal);var notes=sheets(data);int i=index(notes,id);
        if(i<0)return false;
        var note=notes.getCompound(i).copy();note.putBoolean("Pinned",pinned);notes.set(i,note);
        store(journal,data,notes);return true;
    }
    /** A pinned sheet must be unpinned before extraction. */
    public static ItemStack extract(ItemStack journal,UUID id,HolderLookup.Provider registries) {
        var data=CbcGcLabJournalItem.data(journal);var notes=sheets(data);int i=index(notes,id);
        if(i<0 || notes.getCompound(i).getBoolean("Pinned"))return ItemStack.EMPTY;
        var item=ItemStack.parseOptional(registries,notes.getCompound(i).getCompound("Item"));
        if(item.isEmpty() || item.getCount()!=1 || !item.is(Items.PAPER))return ItemStack.EMPTY;
        byte[] ink=notes.getCompound(i).getByteArray("Ink");
        CustomData.update(DataComponents.CUSTOM_DATA,item,root->{
            root.remove("cbc_gc_journal_ink");
            if(ink.length==CbcGcJournalDrawing.BYTES)root.putByteArray("cbc_gc_journal_ink",ink);
        });
        notes.remove(i);store(journal,data,notes);return item;
    }
    private CbcGcJournalSheets() { }
}
