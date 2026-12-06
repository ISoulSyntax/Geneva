package net.mcreator.cbcgc.init;

import net.mcreator.cbcgc.CbcGcMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.Map;

/**
 * Материал брони для ОЗК.
 *
 * <p>Свой материал нужен ради текстуры: {@link ArmorMaterial.Layer} с asset id
 * {@code cbc_gc:hazmat} ищет {@code assets/cbc_gc/textures/models/armor/hazmat_layer_1.png}.
 * Защита средняя между кожей и железом: костюм защищает не толщиной, а тем, что не пропускает
 * вещество.
 */
public final class CbcGcArmorMaterials {

    public static final DeferredRegister<ArmorMaterial> REGISTRY =
        DeferredRegister.create(Registries.ARMOR_MATERIAL, CbcGcMod.MODID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HAZMAT =
        REGISTRY.register("hazmat", () -> new ArmorMaterial(
            Map.of(
                ArmorItem.Type.HELMET, 1,
                ArmorItem.Type.CHESTPLATE, 6,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 2),
            10,
            SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.LEATHER),
            List.of(new ArmorMaterial.Layer(
                ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "hazmat"))),
            0.5F,
            0.0F));

    /**
     * S.E.V.A.: защита кольчужная (2/5/4/1), прочность незеритовая (множитель 37 —
     * как у незеритовой брони), звук железной брони, чинится своим сплавом.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SEVA =
        REGISTRY.register("seva", () -> new ArmorMaterial(
            Map.of(
                ArmorItem.Type.HELMET, 2,
                ArmorItem.Type.CHESTPLATE, 5,
                ArmorItem.Type.LEGGINGS, 4,
                ArmorItem.Type.BOOTS, 1),
            37,
            SoundEvents.ARMOR_EQUIP_IRON,
            () -> Ingredient.of(CbcGcModItems.SEVA_ALLOY.get()),
            List.of(new ArmorMaterial.Layer(
                ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "seva"))),
            0.0F,
            0.0F));

    private CbcGcArmorMaterials() {
    }
}
