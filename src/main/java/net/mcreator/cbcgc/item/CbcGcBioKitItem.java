package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcBioQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import java.util.List;

public final class CbcGcBioKitItem extends Item {
    public enum Kind { AMINO, NUCLEOTIDE }
    private final Kind kind;
    private final CbcGcBioQuality quality;
    public CbcGcBioKitItem(Kind kind, CbcGcBioQuality quality) {
        super(new Properties()); this.kind = kind; this.quality = quality;
    }
    public Kind kind() { return kind; }
    public CbcGcBioQuality quality() { return quality; }
    public static CbcGcBioKitItem kit(ItemStack stack, Kind kind) {
        return stack.getItem() instanceof CbcGcBioKitItem kit && kit.kind == kind ? kit : null;
    }
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.cbc_gc.bio_kit." + (kind == Kind.AMINO ? "chassis" : "modules"),
                quality.lossPercent()).withStyle(ChatFormatting.GRAY));
        if (kind == Kind.NUCLEOTIDE) {
            lines.add(Component.translatable("tooltip.cbc_gc.analysis.tier." + (quality.ordinal()+1)).withStyle(ChatFormatting.BLUE));
        }
    }
}
