package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.mcreator.cbcgc.item.CbcGcLabJournalItem;
import net.mcreator.cbcgc.network.CbcGcJournalOpenPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

/** The paper slot is transient and returned on close; the open journal cannot be moved. */
public final class CbcGcLabJournalMenu extends AbstractContainerMenu {
    private final Container paper=new SimpleContainer(1);
    private final InteractionHand hand;
    private final UUID journalId;
    private CompoundTag data;
    private final int lockedIndex;
    private int bookmark=-1;
    private net.minecraft.world.item.component.CustomData validated;
    private int lastMoveSequence;
    private int lastDrawSequence,drawCost;
    private long drawTick=-1;

    public CbcGcLabJournalMenu(int id,Inventory inventory,FriendlyByteBuf buf) {
        this(id,inventory,buf.readBoolean()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND,readData(buf));
    }
    private CbcGcLabJournalMenu(int id,Inventory inventory,InteractionHand hand,CompoundTag data) {
        this(id,inventory,hand,data.hasUUID("Id")?data.getUUID("Id"):new UUID(0,0),data);
    }
    private static CompoundTag readData(FriendlyByteBuf buf) {
        var tag=buf.readNbt();return tag==null?new CompoundTag():tag;
    }
    public CbcGcLabJournalMenu(int id,Inventory inventory,InteractionHand hand,UUID journalId,CompoundTag data) {
        super(CbcGcModMenus.LAB_JOURNAL.get(),id);
        this.hand=hand;this.journalId=journalId;this.data=data.copy();
        lockedIndex=hand==InteractionHand.MAIN_HAND?inventory.selected:-1;
        // Legacy transient slot remains inaccessible off-screen for in-flight menus/tests.
        addSlot(new Slot(paper,0,-10000,-10000) {
            @Override public boolean mayPlace(ItemStack stack) {
                return stack.is(net.minecraft.world.item.Items.PAPER)
                        && net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(stack).hasUUID("Snapshot");
            }
            @Override public int getMaxStackSize(){return 1;}
        });
        for(int row=0;row<3;row++)for(int col=0;col<9;col++) addSlot(new Slot(inventory,9+row*9+col,91+col*18,261+row*18));
        for(int col=0;col<9;col++) {
            final int index=col;
            addSlot(new Slot(inventory,col,91+col*18,319) {
                @Override public boolean mayPickup(Player player){return index!=lockedIndex;}
                @Override public boolean mayPlace(ItemStack stack){return index!=lockedIndex;}
            });
        }
    }
    public CompoundTag journalData(){
        var result=data.copy();
        if(bookmark>=0)result.putInt("CurrentPage",bookmark);
        return result;
    }
    public boolean bookmark(int page) {
        if(page<0 || page>=net.mcreator.cbcgc.bio.CbcGcJournalSheets.MAX_PAGES)return false;
        bookmark=page;
        return true;
    }
    public InteractionHand hand(){return hand;}
    public UUID journalId(){return journalId;}
    public boolean draw(Player player,net.mcreator.cbcgc.network.CbcGcJournalDrawPayload payload) {
        if(player.containerMenu!=this || payload.containerId()!=containerId || player.level().isClientSide || player.isSpectator()
                || !stillValid(player) || !journalId.equals(payload.journalId())
                || payload.sequence()<=lastDrawSequence
                || !net.mcreator.cbcgc.bio.CbcGcJournalDrawing.valid(payload.page(),payload.segments()))return false;
        long tick=player.level().getGameTime();
        if(drawTick!=tick){drawTick=tick;drawCost=0;}
        // Bound both bandwidth and raster work even for malformed/spammed input.
        int cost=0;
        for(var s:payload.segments())cost+=Math.max(Math.abs(s.x2()-s.x1()),Math.abs(s.y2()-s.y1()))+1;
        boolean accepted=cost+drawCost<=4096;
        lastDrawSequence=payload.sequence();
        var book=player.getItemInHand(hand);
        var tag=CbcGcLabJournalItem.data(book);
        var note=net.mcreator.cbcgc.bio.CbcGcJournalDrawing.isPage(payload.sheet())?null:
                net.mcreator.cbcgc.bio.CbcGcJournalDrawing.note(tag,payload.sheet());
        if(!net.mcreator.cbcgc.bio.CbcGcJournalDrawing.isPage(payload.sheet())
                && (note==null || note.getInt("Page")!=payload.page()))return false;
        var pixels=net.mcreator.cbcgc.bio.CbcGcJournalDrawing.read(tag,payload.page(),payload.sheet());
        if(accepted) {
            drawCost+=cost;
            var before=pixels.clone();
            for(var segment:payload.segments())net.mcreator.cbcgc.bio.CbcGcJournalDrawing.apply(pixels,segment,payload.erase());
            accepted=net.mcreator.cbcgc.bio.CbcGcJournalDrawing.canStore(tag,payload.page(),payload.sheet(),pixels);
            if(accepted) {
                net.mcreator.cbcgc.bio.CbcGcJournalDrawing.write(tag,payload.page(),payload.sheet(),pixels);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        book,root->root.put("cbc_gc_journal",tag));
                data=tag;player.getInventory().setChanged();
            } else pixels=before;
        }
        if(player instanceof ServerPlayer server)
            PacketDistributor.sendToPlayer(server,new net.mcreator.cbcgc.network.CbcGcJournalDrawingPayload(
                    containerId,journalId,payload.page(),payload.sequence(),pixels,payload.sheet()));
        return accepted;
    }
    public void acceptData(CompoundTag updated){if(updated.hasUUID("Id") && updated.getUUID("Id").equals(journalId))data=updated.copy();}
    public boolean sheetAction(Player player,net.mcreator.cbcgc.network.CbcGcJournalSheetPayload payload) {
        if(player.containerMenu!=this || player.level().isClientSide || player.isSpectator() || !stillValid(player))return false;
        var book=player.getItemInHand(hand);
        var placement=new net.mcreator.cbcgc.bio.CbcGcJournalSheets.Placement(payload.page(),payload.x(),payload.y(),payload.angle(),payload.pinned(),payload.scale());
        boolean changed=false;
        switch(payload.operation()) {
            case 0 -> {
                var carried=getCarried();
                if(CbcGcLabJournalItem.validatedReport(player,carried)==null)return false;
                var id=net.mcreator.cbcgc.bio.CbcGcJournalSheets.insert(book,carried,placement,player.registryAccess());
                if(id.isPresent()) {
                    carried.shrink(1);if(carried.isEmpty())setCarried(ItemStack.EMPTY);changed=true;
                }
            }
            case 1 -> {
                if(payload.sequence()==0 || payload.sequence()>lastMoveSequence) {
                    changed=net.mcreator.cbcgc.bio.CbcGcJournalSheets.move(book,payload.note(),placement);
                    if(payload.sequence()>0)lastMoveSequence=payload.sequence();
                }
            }
            case 2 -> changed=net.mcreator.cbcgc.bio.CbcGcJournalSheets.pin(book,payload.note(),payload.pinned());
            case 3 -> {
                if(!getCarried().isEmpty())return false;
                var sheet=net.mcreator.cbcgc.bio.CbcGcJournalSheets.extract(book,payload.note(),player.registryAccess());
                if(!sheet.isEmpty()){setCarried(sheet);changed=true;}
            }
            case 4 -> {
                // Avoid both a full journal reply and a vanilla slot update on every page turn.
                return bookmark(payload.page());
            }
            default -> {return false;}
        }
        if(changed) {
            player.getInventory().setChanged();data=CbcGcLabJournalItem.data(book);broadcastChanges();
        }
        if(player instanceof ServerPlayer server && (changed || (payload.operation()==1 && payload.sequence()>0))) {
            var reply=CbcGcLabJournalItem.data(book);
            reply.putInt("_ServerMoveSequence",lastMoveSequence);
            if(payload.operation()==1 && payload.sequence()>0) {
                reply.putInt("_MoveSequence",payload.sequence());
                reply.putUUID("_MoveNote",payload.note());
                reply.putBoolean("_MoveAccepted",changed);
            }
            PacketDistributor.sendToPlayer(server,new CbcGcJournalOpenPayload(hand==InteractionHand.OFF_HAND,reply));
        }
        return changed;
    }
    @Override public boolean clickMenuButton(Player player,int id) {
        // Retired copy-by-button protocol: never create new copied reports.
        return false;
    }
    @Override public boolean stillValid(Player player) {
        var stack=player.getItemInHand(hand);
        if(!stack.is(net.mcreator.cbcgc.init.CbcGcModItems.LAB_JOURNAL))return false;
        var component=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if(component==null)return false;
        if(component==validated)return true;
        var tag=CbcGcLabJournalItem.data(stack);
        if(!tag.hasUUID("Id") || !tag.getUUID("Id").equals(journalId))return false;
        validated=component;
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(index<0 || index>=slots.size())return ItemStack.EMPTY;
        var slot=slots.get(index);if(!slot.hasItem() || !slot.mayPickup(player))return ItemStack.EMPTY;
        var stack=slot.getItem();var original=stack.copy();
        if(index==0) {if(!moveItemStackTo(stack,1,slots.size(),true))return ItemStack.EMPTY;}
        else return ItemStack.EMPTY; // Never hide shift-clicked reports in the retired off-screen slot.
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        return original;
    }
    @Override public void removed(Player player) {
        if(!player.level().isClientSide && bookmark>=0 && stillValid(player)) {
            var book=player.getItemInHand(hand);
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    book,root->root.getCompound("cbc_gc_journal").putInt("CurrentPage",bookmark));
            player.getInventory().setChanged();
        }
        super.removed(player);
        if(!player.level().isClientSide)clearContainer(player,paper);
    }
}
