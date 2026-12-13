package net.mcreator.cbcgc.init;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Справочник химических формул веществ мода.
 *
 * <p>Ключ — путь (без неймспейса) записи в реестре: либо {@code <вещество>_bucket} для ведер-жидкостей,
 * либо само имя сыпучего вещества, либо {@code <вещество>_item} для записи зелья. Значение — готовая
 * строка формулы, которая подставляется в тултип через ключ {@code tooltip.cbc_gc.formula}.
 *
 * <p>Формулы набраны настоящими подстрочными цифрами (U+2080-U+2089) и знаком середины (U+00B7):
 * все эти символы есть в штатных битмапах шрифта Minecraft, поэтому строка отрисуется как обычный
 * текст, без плашек и пустых квадратов.
 *
 * <p>Для веществ, которые не являются отдельным соединением (смеси, растворы), записана либо
 * формула главного компонента, либо обобщённая запись со знаком «+».
 */
public class CbcGcChemicalFormulas {

    public static final Map<String, String> FORMULAS = Map.ofEntries(
        Map.entry("aspirin_substance", "C₉H₈O₄"),
        Map.entry("penicillin_v_substance", "C₁₆H₁₈N₂O₅S"),
        Map.entry("ondansetron_substance", "C₁₈H₁₉N₃O"),
        Map.entry("tranexamic_acid_substance", "C₈H₁₅NO₂"),
        Map.entry("paracetamol_substance", "C₈H₉NO₂"),
        Map.entry("dextromethorphan_substance", "C₁₈H₂₅NO"),
        Map.entry("favipiravir_substance", "C₅H₄FN₃O₂"),
        Map.entry("lamivudine_substance", "C₈H₁₁N₃O₃S"),
        Map.entry("filtered_water_bucket", "H\u2082O"),
        Map.entry("alumina", "Al\u2082O\u2083"),
        Map.entry("aluminum_plate", "Al"),
        Map.entry("rock_salt", "NaCl"),
        Map.entry("purified_salt", "NaCl"),
        Map.entry("starch", "(C\u2086H\u2081\u2080O\u2085)n"),
        Map.entry("cellulose", "(C\u2086H\u2081\u2080O\u2085)n"),
        Map.entry("glucose", "C\u2086H\u2081\u2082O\u2086"),
        // ------------------------------------------------------------------ ведра с жидкостями
        Map.entry("hydrogen_bucket", "H\u2082"),
        Map.entry("chlorine_bucket", "Cl\u2082"),
        Map.entry("nitrogen_bucket", "N\u2082"),
        Map.entry("chlorine_cyanide_bucket", "ClCN"),
        Map.entry("carbon_monoxide_bucket", "CO"),
        Map.entry("hydrogen_cyanide_bucket", "HCN"),
        Map.entry("phosgene_bucket", "COCl\u2082"),
        Map.entry("mustard_gas_bucket", "C\u2084H\u2088Cl\u2082S"),
        Map.entry("sodium_bucket", "Na"),
        Map.entry("salt_water_bucket", "NaCl\u00B7H\u2082O"),
        Map.entry("brine_bucket", "NaCl"),
        Map.entry("bleach_bucket", "NaClO"),
        Map.entry("apple_juice_bucket", "C\u2086H\u2081\u2082O\u2086"),
        Map.entry("vinegar_bucket", "CH\u2083COOH"),
        Map.entry("amygdalin_bucket", "C\u2082\u2080H\u2082\u2087NO\u2081\u2081"),
        Map.entry("methanol_bucket", "CH\u2083OH"),
        Map.entry("wood_alcohol_bucket", "CH\u2083OH"),
        Map.entry("urine_bucket", "(NH\u2082)\u2082CO + H\u2082O"),
        Map.entry("ammonia_bucket", "NH\u2083"),
        Map.entry("combustion_gel_bucket", "C\u2085-C\u2081\u2080H\u2081\u2082"),
        Map.entry("ammonium_nitrate_bucket", "NH\u2084NO\u2083"),
        Map.entry("methylamine_bucket", "CH\u2083NH\u2082"),
        Map.entry("hydrochloric_acid_bucket", "HCl"),
        Map.entry("pseudoephedrine_bucket", "C\u2081\u2080H\u2081\u2085NO"),
        Map.entry("sulfur_dioxide_bucket", "SO\u2082"),
        Map.entry("hydrogen_sulfite_bucket", "HSO\u2083\u207B"),
        Map.entry("thiodiglycol_bucket", "C\u2082H\u2086O\u2082S"),
        Map.entry("sodium_acetate_bucket", "CH\u2083COONa"),
        Map.entry("neutralized_acid_bucket", "HA + H\u2082O"),
        Map.entry("nitric_acid_bucket", "HNO\u2083"),
        Map.entry("distilled_water_bucket", "H\u2082O"),
        Map.entry("sodium_hydroxide_bucket", "NaOH"),
        Map.entry("soap_bucket", "RCOONa"),
        Map.entry("oleic_acid_bucket", "C\u2081\u2088H\u2083\u2084O\u2082"),
        Map.entry("glycerol_bucket", "C\u2083H\u2088O\u2083"),
        Map.entry("acetic_acid_bucket", "CH\u2083COOH"),
        Map.entry("acetone_bucket", "C\u2083H\u2086O"),
        Map.entry("formaldehyde_bucket", "CH\u2082O"),
        Map.entry("hydrogen_peroxide_bucket", "H\u2082O\u2082"),
        Map.entry("acetone_peroxide_bucket", "C\u2089H\u2081\u2088O\u2086"),
        Map.entry("chloroform_bucket", "CHCl\u2083"),
        Map.entry("ammonium_acetate_bucket", "CH\u2083COONH\u2084"),
        Map.entry("oxygen_bucket", "O\u2082"),
        Map.entry("napalm_bucket", "C\u2085-C\u2081\u2080H\u2081\u2082"),
        Map.entry("crystal_blue_bucket", "C\u2081\u2080H\u2081\u2085N"),
        Map.entry("sulfuric_acid_bucket", "H\u2082SO\u2084"),
        Map.entry("methane_bucket", "CH\u2084"),
        Map.entry("detergent_bucket", "RC\u2086H\u2084SO\u2083Na"),
        Map.entry("nitroglycerin_bucket", "C\u2083H\u2085N\u2083O\u2089"),
        Map.entry("peracetic_acid_bucket", "CH\u2083CO\u2083H"),

        // ---------------------------------------------------------- сыпучие вещества и слитки
        Map.entry("sulfur_crystal", "S\u2088"),
        Map.entry("sulfur_dust", "S\u2088"),
        Map.entry("silicon_crystal", "Si"),
        Map.entry("raw_bauxite", "Al\u2082O\u2083\u00B72H\u2082O"),
        Map.entry("bauxite_dust", "Al\u2082O\u2083\u00B72H\u2082O"),
        Map.entry("aluminum_ingot", "Al"),
        Map.entry("aluminum_dust", "Al"),
        Map.entry("alumisilicate_ingot", "Al\u2082O\u2083\u00B7SiO\u2082"),
        Map.entry("alumisulfate_ingot", "Al\u2082(SO\u2084)\u2083"),
        Map.entry("salt", "NaCl"),
        Map.entry("cyanide_dust", "NaCN"),
        Map.entry("phosphorus_dust", "P\u2084"),
        Map.entry("nitrate_dust", "NaNO\u2083"),
        Map.entry("nitrite_dust", "NaNO\u2082"),
        Map.entry("quicklime_dust", "CaO"),
        Map.entry("calcium_acetate", "Ca(CH\u2083COO)\u2082"),
        Map.entry("ammonium_chloride", "NH\u2084Cl"),
        Map.entry("ammonium_nitrite_dust", "NH\u2084NO\u2082"),

        // -------------------------------------------------------------------- зелья (Potion)
        Map.entry("carbon_monoxide_poison_item", "CO"),
        Map.entry("chlorine_gas_item", "Cl\u2082"),
        Map.entry("chlorine_cyanide_item", "ClCN"),
        Map.entry("hydrogen_cyanide_item", "HCN"),
        Map.entry("chloroform_item", "CHCl\u2083"),
        Map.entry("ammonium_acetate_item", "CH\u2083COONH\u2084"),
        Map.entry("oxygen_item", "O\u2082"),
        Map.entry("napalm_item", "C\u2085-C\u2081\u2080H\u2081\u2082"),
        Map.entry("ammonium_nitrate_fuel_item", "NH\u2084NO\u2083"),
        Map.entry("crystal_blue_item", "C\u2081\u2080H\u2081\u2085N"),
        Map.entry("addiction_item", "C\u2081\u2080H\u2081\u2085N"),
        Map.entry("mustard_gas_item", "C\u2084H\u2088Cl\u2082S"),
        Map.entry("sulfuric_acid_item", "H\u2082SO\u2084"),
        Map.entry("methane_item", "CH\u2084"),
        Map.entry("detergent_item", "RC\u2086H\u2084SO\u2083Na"),
        Map.entry("nitroglycerin_item", "C\u2083H\u2085N\u2083O\u2089"),
        Map.entry("phosgene_item", "COCl\u2082"),
        Map.entry("peracetic_acid_item", "CH\u2083CO\u2083H")
    );

    private CbcGcChemicalFormulas() {
    }

    /**
     * Возвращает формулу жидкости по пути её записи в реестре, или {@code null}, если вещество
     * в справочнике не значится.
     *
     * <p>Жидкость в справочнике значится под именем своего ведра ({@code ammonia_bucket}), а в
     * реестре она лежит без суффикса ({@code ammonia}), поэтому сначала пробуется прямое имя, а
     * потом — то же имя с суффиксом {@code _bucket}. Так обе формы одного вещества, ведро и сама
     * жидкость, показывают одну и ту же формулу, и в справочнике не появляется дубликатов.
     */
    @Nullable
    public static String resolveFluid(String fluidPath) {
        String direct = FORMULAS.get(fluidPath);
        if (direct != null) {
            return direct;
        }
        return FORMULAS.get(fluidPath + "_bucket");
    }

    /**
     * Возвращает формулу вещества, на которое указывает стак, или {@code null}, если вещество
     * в справочнике не значится.
     *
     * <p>Зелья мода не являются отдельными записями реестра: обычное, взрывное и оседающее зелья,
     * а также отравленные стрелы - это один и тот же ванильный предмет, различающийся компонентом
     * {@link DataComponents#POTION_CONTENTS}. Поэтому сначала проверяется имя предмета, а затем
     * содержимое зелья, и уже оно даёт запись реестра зелий.
     */
    @Nullable
    public static String resolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }

        String byItem = FORMULAS.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        if (byItem != null) {
            return byItem;
        }

        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return null;
        }

        return contents.potion()
            .flatMap(holder -> holder.unwrapKey())
            .map(key -> FORMULAS.get(key.location().getPath()))
            .orElse(null);
    }
}
