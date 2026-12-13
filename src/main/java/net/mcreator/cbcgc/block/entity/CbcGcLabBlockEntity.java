package net.mcreator.cbcgc.block.entity;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.mcreator.cbcgc.bio.CbcGcBloodSample;
import net.mcreator.cbcgc.bio.CbcGcTubePathogens;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** The public countertop is separate from the private inventory and paid work. */
public abstract class CbcGcLabBlockEntity extends KineticBlockEntity implements Container, MenuProvider {
    private final int[] shown;
    private final ItemStack[] display;
    private int tint=-1;
    private boolean running;
    private float shaft,tool;
    private final CbcGcLabDrive drive;
    private double fraction;

    protected CbcGcLabBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,int slots,CbcGcLabDrive drive) {
        super(type,pos,state);
        this.drive=drive;
        shown=new int[slots];
        display=new ItemStack[shown.length];
        java.util.Arrays.fill(display,ItemStack.EMPTY);
    }

    public abstract boolean working();
    public abstract void serverTick();
    @Override public final float calculateStressApplied(){return lastStressApplied=drive.impact;}
    protected final int driveSignal(){return CbcGcLabDrive.signal(getSpeed(),isOverStressed());}
    protected final void beginWork(){fraction=0;}
    /** Existing saves count whole ticks at rated speed. Carry fractional work across speed changes and saves. */
    protected final int advance(int progress,int total) {
        fraction+=CbcGcLabDrive.rate(getSpeed());
        if(fraction<1)return progress;
        fraction-=1;
        return Math.min(total,progress+1);
    }
    protected void clientTick() {}
    public final boolean powered() { return getSpeed()!=0 && !isOverStressed(); }
    public final ItemStack display(int slot) { return display[slot]; }
    public final boolean running() { return running && powered(); }
    public final float shaft(float partial) { return shaft+(powered()?partial*getSpeed()*.3f:0); }
    public final float tool(float partial) { return tool+(running()?partial*getSpeed()*.3f:0); }

    @Override public final void tick() {
        super.tick();
        if(level==null)return;
        if(level.isClientSide) {
            shaft=shaft(1)%360;
            tool=tool(1)%360;
            clientTick();
            return;
        }
        serverTick();
        if(refreshDisplay())sendData();
    }

    private boolean refreshDisplay() {
        var sample=CbcGcTubePathogens.blood(getItem(0));
        int rgb=sample==null?-1:sample.rgb();
        boolean changed=running!=working() || rgb!=tint;
        running=working();
        tint=rgb;
        for(int i=0;i<shown.length;i++) {
            int id=Item.getId(getItem(i).getItem());
            changed|=shown[i]!=id;
            shown[i]=id;
        }
        return changed;
    }

    @Override protected void write(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.write(tag,provider,packet);
        if(!packet) {
            if(working() && fraction>0)tag.putDouble("LabFraction",fraction);
            return;
        }
        // Build a fresh snapshot for new observers even between an inventory edit and the next tick.
        int[] icons=new int[shown.length];
        for(int i=0;i<icons.length;i++)icons[i]=Item.getId(getItem(i).getItem());
        tag.putIntArray("LabIcons",icons);
        tag.putBoolean("LabWorking",working());
        var sample=CbcGcTubePathogens.blood(getItem(0));
        if(sample!=null)tag.putInt("LabTint",sample.rgb());
    }

    @Override protected void read(CompoundTag tag,HolderLookup.Provider provider,boolean packet) {
        super.read(tag,provider,packet);
        if(!packet) {
            fraction=tag.getDouble("LabFraction");
            if(!(fraction>=0 && fraction<1))fraction=0;
            return;
        }
        running=tag.getBoolean("LabWorking");
        int[] icons=tag.getIntArray("LabIcons");
        for(int i=0;i<display.length;i++)
            display[i]=i<icons.length && icons[i]!=0?new ItemStack(Item.byId(icons[i])):ItemStack.EMPTY;
        // Render with the normal tube model and its colour handler. Never copy a donor or snapshot.
        if(!display[0].isEmpty() && tag.contains("LabTint"))
            display[0].set(CbcGcModDataComponents.BLOOD_SAMPLE,new CbcGcBloodSample(
                    ResourceLocation.withDefaultNamespace("player"),net.minecraft.Util.NIL_UUID,"",tag.getInt("LabTint")&0xffffff,0));
    }
}
