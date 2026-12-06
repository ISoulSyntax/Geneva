package net.mcreator.cbcgc.block;

import net.minecraft.world.level.material.FlowingFluid;

import java.util.function.Supplier;

/**
 * Блок жидкости псевдоэфедрина.
 *
 * <p>Ничем не отличается от {@link CbcGcAgentBlock} по защите: разлитое вещество нельзя
 * выкопать, заложить блоком или снести поршнем, его только сливают ведром. Отличается
 * только тем, что псевдоэфедрин не боевое вещество, поэтому эффектов не наносит.
 *
 * <p>Раньше это был обычный {@code LiquidBlock} с твёрдостью 100 — формально он считался
 * «очень прочным», но незеритовой киркой с эффективностью V выкапывался примерно за восемь
 * секунд. Само по себе это ничего не давало: лутовой таблицы у блока нет, то есть добыть
 * было нечего, но лужу можно было просто снести. Теперь нельзя.
 */
public class PseudoephedrineBlock
extends CbcGcAgentBlock {

    /**
     * Ключ вещества, которому не соответствует ни один эффект в {@code CbcGcCwaFluids}:
     * он нужен только потому, что родительский блок требует его при создании. Случайный
     * тик с такой строкой отработает вхолостую — ровно так же, как и до появления этого класса.
     */
    private static final String NOT_AN_AGENT = "pseudoephedrine";

    public PseudoephedrineBlock(Supplier<? extends FlowingFluid> fluidSupplier) {
        super(fluidSupplier, NOT_AN_AGENT);
    }
}
