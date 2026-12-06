package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.minecraft.world.inventory.Slot;

/**
 * Replaces only the client menu's slot views; the slot numbers and containers
 * remain unchanged. Call only when the screen has no active drag operation.
 */
public final class CbcGcBioWorkbenchSlotLayout {
    private final CbcGcBioWorkbenchMenu menu;
    private final List<Slot> originals;

    public CbcGcBioWorkbenchSlotLayout(CbcGcBioWorkbenchMenu menu) {
        this.menu = menu;
        this.originals = new ArrayList<>(menu.slots);
    }

    public void apply(CbcGcBioWorkbenchLayout.Layout layout) {
        restore();
        for (int i=0;i<4;i++) move(i,CbcGcBioWorkbenchLayout.chassisSlot(layout,i));
        for (int i=0;i<4;i++)
            move(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i,CbcGcBioWorkbenchLayout.operationSlot(layout,i));
        for (int i=0;i<2;i++)
            move(CbcGcBioWorkbenchBlockEntity.AMINO_SLOT+i,CbcGcBioWorkbenchLayout.operationSlot(layout,4+i));
        move(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT,CbcGcBioWorkbenchLayout.operationSlot(layout,6));
        for (int i=0;i<36;i++)
            move(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE+i,CbcGcBioWorkbenchLayout.playerSlot(layout,i));
    }

    public void apply(ResponsiveLayoutEngine.LayoutBounds bounds,boolean structureVisible) {
        restore();
        for(int i=0;i<4;i++)move(i,structureVisible?bounds.chassisSlots().get(i):new CbcGcBioWorkbenchLayout.Point(-10000,-10000));
        for(int i=0;i<4;i++)move(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i,bounds.operationSlots().get(i));
        for(int i=0;i<2;i++)move(CbcGcBioWorkbenchBlockEntity.AMINO_SLOT+i,bounds.operationSlots().get(4+i));
        move(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT,bounds.operationSlots().get(6));
        for(int i=0;i<36;i++)move(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE+i,bounds.playerSlots().get(i));
    }

    public void restore() {
        for (int i=0;i<originals.size();i++) menu.slots.set(i,originals.get(i));
    }

    private void move(int index,CbcGcBioWorkbenchLayout.Point p) {
        menu.slots.set(index,new CbcGcRelocatedSlot(originals.get(index),p.x(),p.y()));
    }
}
