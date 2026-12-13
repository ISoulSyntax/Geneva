package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.bio.CbcGcTubePathogens;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;

import static net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity.*;

/** Slot filters, server payment and the client checklist share these definitions. */
public enum WorkbenchSupply {
    TUBE(PATHOGEN_TUBE_SLOT,"tube",-1),
    AMINO(AMINO_SLOT,"amino",DATA_AMINO_COST),
    NUCLEOTIDE(NUCLEOTIDE_SLOT,"nucleotide",DATA_NUCLEOTIDE_COST);

    public final int slot;
    public final String key;
    private final int costIndex;

    WorkbenchSupply(int slot,String key,int costIndex) {
        this.slot=slot;this.key=key;this.costIndex=costIndex;
    }

    public boolean accepts(ItemStack stack) {
        return switch(this) {
            case TUBE -> stack.is(CbcGcModItems.TEST_TUBE) && !CbcGcTubePathogens.filled(stack);
            case AMINO -> CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.AMINO)!=null;
            case NUCLEOTIDE -> CbcGcBioKitItem.kit(stack,CbcGcBioKitItem.Kind.NUCLEOTIDE)!=null;
        };
    }

    public int required(ContainerData data) {return this==TUBE?1:data.get(costIndex);}
    public int available(ItemStack stack) {return accepts(stack)?stack.getCount():0;}
    public boolean satisfied(ItemStack stack,ContainerData data) {return available(stack)>=required(data);}
}
