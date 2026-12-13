package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.mcreator.cbcgc.menu.WorkbenchSupply;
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
        apply(CbcGcBioWorkbenchLayout.bounds(layout),true);
    }

    public void apply(ResponsiveLayoutEngine.LayoutBounds bounds,boolean structureVisible) {
        restore();
        for(int i=0;i<4;i++)move(i,structureVisible?bounds.chassisSlots().get(i):new CbcGcBioWorkbenchLayout.Point(-10000,-10000));
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.REAGENT_COUNT;i++)
            move(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i,bounds.armSlot(i));
        for(var supply:WorkbenchSupply.values())move(supply.slot,bounds.operationSlots().get(supply.ordinal()));
        move(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT,bounds.operationSlots().get(3));
        for(int i=0;i<36;i++)move(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE+i,bounds.playerSlots().get(i));
    }

    public void restore() {
        for (int i=0;i<originals.size();i++) menu.slots.set(i,originals.get(i));
    }

    private void move(int index,CbcGcBioWorkbenchLayout.Point p) {
        menu.slots.set(index,new CbcGcRelocatedSlot(originals.get(index),p.x(),p.y()));
    }
}
