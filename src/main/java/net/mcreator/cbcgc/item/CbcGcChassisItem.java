package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcChassisModifiers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/**
 * Компонент строения патогена для био-верстака.
 *
 * <p>Слот определяется типом, вариант — строкой (dsdna, icosahedral, lipid...).
 * Сам предмет ничего не делает; его читает {@code CbcGcBioWorkbenchBlockEntity}.
 * Модификаторы характеристик берутся из {@link CbcGcChassisModifiers}, чтобы
 * подсказка совпадала с реальным расчётом статов.
 */
public class CbcGcChassisItem extends Item {

    public enum SlotType {
        GENOME,
        CAPSID,
        ENVELOPE,
        SURFACE
    }

    private final SlotType slotType;
    private final String variant;

    public CbcGcChassisItem(SlotType slotType, String variant, Properties properties) {
        super(properties);
        this.slotType = slotType;
        this.variant = variant;
    }

    public SlotType getSlotType() {
        return slotType;
    }

    public String getVariant() {
        return variant;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.slot." + slotType.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.desc." + variant)
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));

        CbcGcChassisModifiers.Modifiers mods = CbcGcChassisModifiers.of(slotType, variant);
        int before = tooltip.size();
        addInt(tooltip, "tooltip.cbc_gc.chassis.threshold", mods.threshold(), true);
        addMul(tooltip, "tooltip.cbc_gc.chassis.incubation", mods.incubation(), false);
        addMul(tooltip, "tooltip.cbc_gc.chassis.replication", mods.replication(), true);
        addInt(tooltip, "tooltip.cbc_gc.chassis.environment", mods.environment(), true);
        addInt(tooltip, "tooltip.cbc_gc.chassis.immune", mods.immune(), true);
        addInt(tooltip, "tooltip.cbc_gc.chassis.drug", mods.drug(), true);
        addMul(tooltip, "tooltip.cbc_gc.chassis.mutation", mods.mutation(), false);
        if(mods.mutation()>1) tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.mutation_cap").withStyle(ChatFormatting.DARK_GRAY));
        addInt(tooltip,"tooltip.cbc_gc.chassis.compatibility_delta",CbcGcChassisModifiers.compatibilityDelta(slotType,variant),true);
        String special=switch(variant) {
            case "ssrna_rt" -> "retro_rules";
            case "helical" -> "helical_rules";
            case "bullet" -> "bullet_rules";
            case "brick" -> "brick_rules";
            case "conical" -> "conical_phases";
            case "double_lock" -> "double_lock_rules";
            default -> "";
        };
        if(!special.isEmpty()) tooltip.add(Component.translatable("tooltip.cbc_gc.chassis."+special).withStyle(ChatFormatting.YELLOW));
        if(java.util.Set.of("dsrna","ssrna_rt","conical","pseudo","bullet","brick").contains(variant))
            tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.pending_effect").withStyle(ChatFormatting.DARK_GRAY));
        if (mods.capsHardLimit()) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.cap")
                    .withStyle(ChatFormatting.RED));
        }
        if (tooltip.size() == before) {
            tooltip.add(Component.translatable("tooltip.cbc_gc.chassis.neutral")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static void addInt(List<Component> tooltip, String key, int value, boolean higherIsBetter) {
        if (value == 0) {
            return;
        }
        boolean good = (value > 0) == higherIsBetter;
        tooltip.add(Component.translatable(key, (value > 0 ? "+" : "-") + Math.abs(value))
                .withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static void addMul(List<Component> tooltip, String key, double value, boolean higherIsBetter) {
        if (Math.abs(value - 1.0) < 0.0001) {
            return;
        }
        boolean good = (value > 1.0) == higherIsBetter;
        tooltip.add(Component.translatable(key, "x" + number(value))
                .withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.2f", value);
        text = text.replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }
}
