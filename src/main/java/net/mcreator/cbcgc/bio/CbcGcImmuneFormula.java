package net.mcreator.cbcgc.bio;

import java.util.UUID;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.Util;
import net.minecraft.world.item.*;

/** Shared by the server, the controls and JEI. Rows a–e and columns 1–5 set the two kit counts. */
public record CbcGcImmuneFormula(int pair) {
    public static final CbcGcImmuneFormula SERUM=new CbcGcImmuneFormula(-1);
    public CbcGcImmuneFormula {
        if(pair< -1 || pair>=25)throw new IllegalArgumentException("Invalid grid cell");
    }
    public boolean vaccine(){return pair>=0;}
    public int ticks(){return vaccine()?3600:2400;}
    public ItemStack ingredient(int slot) {
        return switch(slot) {
            case 0 -> vaccine()?ItemStack.EMPTY:new ItemStack(Items.PAPER);
            case 1 -> vaccine()?new ItemStack(CbcGcModItems.PURIFIED_AMINO_ACID_KIT.get(),1+pair/5)
                    :new ItemStack(CbcGcModItems.PRECISION_AMINO_ACID_KIT.get());
            case 2 -> vaccine()?new ItemStack(CbcGcModItems.PURIFIED_NUCLEOTIDE_KIT.get(),1+pair%5)
                    :new ItemStack(CbcGcModItems.PRECISION_NUCLEOTIDE_KIT.get());
            case 3 -> new ItemStack(CbcGcModItems.PHARMACY.get("sterile_ampoule").get());
            case 4 -> (vaccine()?CbcGcModItems.VACCINE_AMPOULE:CbcGcModItems.SERUM_AMPOULE).get().getDefaultInstance();
            default -> ItemStack.EMPTY;
        };
    }
    public static CbcGcImmuneFormula selection(UUID target,int mask) {
        if(mask<=0 || mask>>>25!=0)return null;
        int n=Integer.bitCount(mask);
        if(Util.NIL_UUID.equals(target))return n==1?new CbcGcImmuneFormula(Integer.numberOfTrailingZeros(mask)):null;
        return n==4 || n==5?SERUM:null;
    }
}
