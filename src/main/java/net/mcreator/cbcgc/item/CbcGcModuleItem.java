package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcModuleData;
import net.mcreator.cbcgc.bio.CbcGcSymptomModules;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import java.util.List;

public final class CbcGcModuleItem extends Item {
    public CbcGcModuleItem() { super(new Properties().stacksTo(1)); }
    public static CbcGcModuleData data(ItemStack stack) {
        if (!stack.is(CbcGcModItems.PATHOGEN_MODULE.get())) return null;
        var data = stack.get(CbcGcModDataComponents.PATHOGEN_MODULE.get());
        return data != null && data.valid() ? data : null;
    }
    public static ItemStack create(CbcGcModuleData data) {
        if (!data.valid()) throw new IllegalArgumentException("Invalid module data");
        var stack = new ItemStack(CbcGcModItems.PATHOGEN_MODULE.get());
        stack.set(CbcGcModDataComponents.PATHOGEN_MODULE.get(),data);
        return stack;
    }
    /** Recipe identity ignores provenance but must distinguish the module ID and physical level. */
    public static String variantKey(ItemStack stack) {
        var data = data(stack);
        return data == null ? "" : data.moduleId() + "/" + data.level();
    }
    @Override
    public Component getName(ItemStack stack) {
        var data = data(stack);
        return data == null ? super.getName(stack) : Component.translatable("item.cbc_gc.pathogen_module.named",
                Component.translatable("module.cbc_gc." + data.moduleId()),new String[]{"I","II","III","IV","V"}[data.level()-1]);
    }
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var data = data(stack);
        if (data == null) { lines.add(Component.translatable("tooltip.cbc_gc.module.invalid").withStyle(ChatFormatting.RED)); return; }
        var symptom = CbcGcSymptomModules.find(data.moduleId());
        if(data.moduleId().equals("uv_resistance"))lines.add(Component.translatable("tooltip.cbc_gc.uv_resistance",data.level()*5).withStyle(ChatFormatting.GRAY));
        if (symptom != null) {
            lines.add(Component.translatable(symptom.severity().translationKey()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable(symptom.descriptionKey(data.level())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.cbc_gc.symptom.analysis", symptom.severity().nucleotideTier()).withStyle(ChatFormatting.BLUE));
            if(!net.mcreator.cbcgc.bio.CbcGcSymptomDebug.supports(data.moduleId(),data.level()))
                lines.add(Component.translatable("tooltip.cbc_gc.symptom.pending").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (net.mcreator.cbcgc.bio.CbcGcProgressionModules.contains(data.moduleId())) {
            lines.add(Component.translatable(net.mcreator.cbcgc.bio.CbcGcProgressionModules.descriptionKey(data.moduleId(), data.level()))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.cbc_gc.progression.analysis").withStyle(ChatFormatting.BLUE));
            if(!data.moduleId().equals("antiseptic_resistance"))lines.add(Component.translatable("tooltip.cbc_gc.progression.pending").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (data.moduleId().equals("livestock_transmission")) {
            lines.add(Component.translatable("tooltip.cbc_gc.module.livestock_transmission").withStyle(ChatFormatting.GRAY));
        }
        if(java.util.Set.of("air_transmission","contact_transmission","object_transmission","water_transmission","blood_transmission").contains(data.moduleId()))
            lines.add(Component.translatable("tooltip.cbc_gc.route."+data.moduleId()+"."+data.level()).withStyle(ChatFormatting.GRAY));
        lines.add(data.sourceMob().equals(CbcGcModuleData.CRAFTED_SOURCE)
                ? Component.translatable("tooltip.cbc_gc.module.crafted").withStyle(ChatFormatting.DARK_GRAY)
                : Component.literal(data.sourceMob().toString()).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable(data.level()<5?"lab.cbc_gc.upgrade_hint":"lab.cbc_gc.max").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.cbc_gc.module.consumed").withStyle(ChatFormatting.RED));
    }
}
