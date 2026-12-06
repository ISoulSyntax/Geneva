package net.mcreator.cbcgc.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/**
 * Дымка пара вещества: мелкая, полупрозрачная и поднимается вверх.
 *
 * <h2>Почему своя частица, а не облако Create: Big Cannons</h2>
 * <p>Облако CBC для пара не годится по трём причинам, и все три видны в байт-коде:
 * <ul>
 *   <li>в {@code GasCloudEntity#getParticle()} масштаб частицы зашит константой {@code 2.0f}
 *       и от размера облака не зависит - любая дымка получается двухблочной;</li>
 *   <li>прозрачность задать нечем: ни альфы, ни множителя плотности нет ни у
 *       {@code SmokeEmitterEntity}, ни у {@code GasCloudEntity};</li>
 *   <li>количество частиц считается как {@code ceil(getMeanSize())} на облако в тик, то есть
 *       уменьшить облако в 10 раз можно, но нельзя сделать его прозрачным.</li>
 * </ul>
 *
 * <h2>Как выглядит</h2>
 * <p>Пар тонкий и бледный, поэтому: альфа стартует с {@link #START_ALPHA} и гаснет до нуля,
 * размер растёт на подъёме долей от своего начального, тяжести нет вовсе, а скорость вверх
 * задаётся заново каждый тик - иначе {@code Particle#tick} затушил бы её трением и дымка
 * просто зависла бы на месте.
 */
public class CbcGcVaporParticle extends TextureSheetParticle {

    /** Альфа в начале жизни. Полупрозрачная, иначе снова получится непроглядное пятно. */
    private static final float START_ALPHA = 0.28F;

    /**
     * Насколько за тик вырастает размер, отложенный от своего начального.
     *
     * <p>Доля, а не число блоков, и это единственная причина, по которой рост вообще
     * привязан к размеру. При фиксированных {@code 0.006} за жизнь дымка прибавляет
     * 0.24-0.48 блока, и у тонкой жидкости с {@code scale} 0.13 это больше, чем у
     * хлора с 0.28, - то есть к концу жизни все облака сходятся размером и разница
     * между веществами пропадает. Пропорциональный рост сохраняет характер пара
     * всё время, пока он жив.
     *
     * <p>Значение подобрано так, чтобы у хлора осталось ровно прежние
     * {@code 0.28 * 0.02143 = 0.006} за тик: 0.28 - это его собственная
     * {@code VaporShape.scale}, то есть точка отсчёта всех остальных веществ.
     */
    private static final float GROWTH_RATIO = 0.006F / 0.28F;

    /** Скорость подъёма в блоках за тик. */
    private static final double RISE_SPEED = 0.022D;

    /** Разброс в стороны: пар не стоит колом. */
    private static final double DRIFT = 0.006D;

    /** Размер, с которого частица стартовала, до разброса. По нему идёт рост. */
    private final float baseScale;

    public CbcGcVaporParticle(ClientLevel level, double x, double y, double z,
            CbcGcVaporParticleOptions options, SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);

        this.lifetime = 40 + level.random.nextInt(40);
        this.gravity = 0.0F;
        // трение убирает почти всё, но совсем без него дымка улетал бы слишком далеко
        this.friction = 0.94F;

        this.xd = (level.random.nextDouble() - 0.5D) * DRIFT;
        this.zd = (level.random.nextDouble() - 0.5D) * DRIFT;
        this.yd = RISE_SPEED;

        // разброс размера, чтобы соседние частицы не были одинаковыми
        this.baseScale = options.scale();
        this.quadSize = this.baseScale * (0.7F + level.random.nextFloat() * 0.6F);

        // Colour is baked into the sprite. A non-white vertex tint is interpreted
        // as emission by e.g. Complementary's GLOWING_COLORED_PARTICLES heuristic.
        setColor(1F,1F,1F);
        setAlpha(START_ALPHA);
        setSprite(sprites.get(CbcGcVaporPalette.nearest(options.rgb()),CbcGcVaporPalette.size()-1));
    }

    @Override
    public void tick() {
        super.tick();
        // Подъём задаётся заново: иначе трение из tick() съело бы скорость за пару тиков.
        this.yd = RISE_SPEED;
        this.quadSize += this.baseScale * GROWTH_RATIO;
        setAlpha(START_ALPHA * (1.0F - (float) this.age / (float) this.lifetime));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
