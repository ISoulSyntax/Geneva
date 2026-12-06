package net.mcreator.cbcgc.compat;

import net.mcreator.cbcgc.block.CbcGcReactiveAgentBlock;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;
import net.mcreator.cbcgc.init.CbcGcModMobEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import top.ribs.scguns.entity.projectile.ProjectileEntity;
import top.ribs.scguns.event.GunFireEvent;
import top.ribs.scguns.event.GunProjectileHitEvent;

/**
 * Scorched Guns: выстрел как повод для подрыва нитроглицерина и ацетонпероксида.
 *
 * <p>Четыре правила и ни одного нового вещества:
 *
 * <ul>
 *   <li>попадание по облитому нитроглицерином — подрыв с шансом 50%;</li>
 *   <li>выстрел из оружия, если облит стрелявший, — те же 50%: пороховой толчок работает
 *       как удар, а удар нитроглицерин и берёт;</li>
 *   <li>попадание в лужу нитроглицерина или ацетонпероксида — подрыв всегда, 100%;</li>
 *   <li>попадание в бак Create или в нашу чашу с теми же веществами — 25%.</li>
 * </ul>
 *
 * <h2>Почему отдельный класс, а не {@code @EventBusSubscriber}</h2>
 * <p>{@code @EventBusSubscriber} находит класс при сканировании модов и подписывает его
 * всегда — в том числе когда Scorched Guns не установлен, и тогда ссылка на
 * {@link GunProjectileHitEvent} в сигнатуре метода роняет загрузку всего мода. Поэтому
 * подписка делается вручную, из {@code CbcGcMod.setupOptionalModCompat}, и только после
 * проверки {@code ModList.isLoaded}. Тот же приём, что и у
 * {@link net.mcreator.cbcgc.compat.CbcGcCbcFluidShells}.
 *
 * <h2>Почему лужа проверяется, хотя события по ней нет</h2>
 * <p>Scorched Guns traces блоки с {@code ClipContext.Fluid.NONE}, а наш блок-лужа
 * сделан через {@code noCollission()} — то есть у него пустая форма столкновения. Ни то,
 * ни другое не мешает пуле просто пролететь сквозь жидкость, не породив попадания-блока
 * вовсе. Единственный способ заметить лужу — пройтись по самому отрезку полёта, и
 * поэтому проверка идёт <b>до</b> отсева по MISS, а не после.
 *
 * <h2>Ограничение по веществам</h2>
 * <p>Реагируют только нитроглицерин и ацетонпероксид, потому что это единственные два
 * вещества, у которых вообще есть реакция на раздражитель — см.
 * {@code CbcGcIgnitionReactions.detonates}. Напалм в луже от пули не подрывается, он
 * загорается от искры, и это другая реакция.
 */
public final class CbcGcScorchedGuns {

    /** Mod id Scorched Guns. */
    public static final String SCGUNS_MODID = "scguns";

    /**
     * Шанс подрыва облитого нитроглицерином: и от попадания, и от собственного выстрела.
     *
     * <p>Половина — ровно столько, чтобы облитый ещё боялся стрелять и боялся быть
     * подстреленным, но при этом выстрел оставался решением, а не приговором. Один и тот же
     * шанс для обоих поводов не экономия: поводы разные, а химия одна.
     */
    private static final float SOAKED_HIT_CHANCE = 0.5F;

    /**
     * Шанс подрыва вещества в закрытом сосуде от попадания в него.
     *
     * <p>Четверть — потому что бак и чаша сделаны на прочность и в норме переживают
     * попадание, а срабатывает вещество не от пули как таковой, а от деформации стенки.
     * Отсюда же и разрыв с лужей: лежащее на земле ничем не защищено и рвётся всегда.
     */
    private static final float CONTAINER_CHANCE = 0.25F;

    /**
     * Шаг обхода траектории пули в блоках.
     *
     * <p>Мелче блока вчетверо: лужа занимает целый блок, и при таком шаге её пересекают
     * четыре отсчёта подряд, то есть пролететь мимо невозможно даже на самой быстрой пуле.
     */
    private static final double PATH_SAMPLE_STEP = 0.25D;

    /**
     * Потолок числа отсчётов на один тик.
     *
     * <p>Ограждение не от скорости пули, а от неправильного движения: если когда-нибудь
     * deltaMovement вдруг окажется не тем числом, которое ожидается, цикл должен кончиться,
     * а не крутиться по сотне блоков на каждом тике.
     */
    private static final int PATH_SAMPLE_LIMIT = 256;

    private CbcGcScorchedGuns() {
    }

    /**
     * Подписывает слушатели на игровую шину. Зовётся только когда Scorched Guns загружен.
     *
     * <p>Классу передаётся как объект-класс, а не экземпляр: шина в этом случае требует
     * статических методов {@code @SubscribeEvent}, что здесь и сделано. Обычный
     * {@code @EventBusSubscriber} не годится, см. javadoc класса.
     */
    public static void register() {
        NeoForge.EVENT_BUS.register(CbcGcScorchedGuns.class);
    }

    /**
     * Попадание пули во что-то — единственный момент, когда Scorched Guns говорит о ударе.
     *
     * <p>Событие вешается первым словом в {@code ProjectileEntity.onHit}, то есть приходит
     * до урона и до удаления пули, и приходит <b>только на сервере</b> — там же и
     * обрабатывается. Промахи отсекаются сразу: событие шлётся и на них.
     */
    @SubscribeEvent
    public static void onProjectileHit(GunProjectileHitEvent event) {
        ProjectileEntity projectile = event.getProjectile();
        Level level = projectile.level();
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        HitResult hit = event.getRayTrace();

        // Лужа проверяется в любом случае, включая промах: пуля сквозь жидкость летит
        // незамеченной, и откладывать проверку до «настоящего» попадания значило бы не
        // проверять её почти никогда.
        BlockPos puddle = findChargePuddle(serverLevel, projectile, hit);
        if (puddle != null) {
            CbcGcIgnitionReactions.detonateFromProjectile(serverLevel, puddle);
        }

        if (hit.getType() == HitResult.Type.MISS) {
            return;
        }

        if (hit instanceof EntityHitResult entityHit) {
            hitSoakedEntity(serverLevel, entityHit.getEntity());
        } else if (hit instanceof BlockHitResult blockHit) {
            hitContainer(serverLevel, blockHit.getBlockPos());
        }
    }

    /**
     * Выстрел, если облит стреляющий.
     *
     * <p>Повод тут не попадание, а сам факт выстрела: заряжание и пороховой толчок — это
     * удар, а удар нитроглицерин берёт ровно так же, как пуля в спину. Шанс и правило те
     * же, что и для цели, потому что и там и здесь срабатывает одна и та же химия.
     *
     * <p>{@code isClient()} проверяется первым, потому что событие шлётся с обеих
     * сторон, и на клиенте оно бессмысленно: там нет ни мира, ни урона.
     */
    @SubscribeEvent
    public static void onGunFire(GunFireEvent.Post event) {
        if (event.isClient()) {
            return;
        }
        LivingEntity shooter = event.getShooter();
        if (shooter == null || !(shooter.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!shooter.hasEffect(CbcGcModMobEffects.NITROGLYCERIN)) {
            return;
        }
        if (serverLevel.random.nextFloat() >= SOAKED_HIT_CHANCE) {
            return;
        }
        CbcGcCwaFluids.detonateSoakedNitroglycerin(serverLevel, shooter);
    }

    /**
     * Облитый нитроглицерином, в которого попали.
     *
     * <p>Ацетонпероксид здесь намеренно не упоминается: он и так подрывается от любого
     * входящего урона, см. {@code CbcGcAcetonePeroxideEvents}, и выстрела ждать не должен.
     * Нитроглицерин же от удара сам по себе не реагирует — он реагирует на огонь, — и
     * попадание добавляет ему третий, свой повод.
     */
    private static void hitSoakedEntity(ServerLevel level, Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        if (!living.hasEffect(CbcGcModMobEffects.NITROGLYCERIN)) {
            return;
        }
        if (level.random.nextFloat() >= SOAKED_HIT_CHANCE) {
            return;
        }
        CbcGcCwaFluids.detonateSoakedNitroglycerin(level, living);
    }

    /**
     * Попадание в сосуд: бак Create либо открытая чаша или миксер.
     *
     * <p>Шанс откатывается <b>после</b> того, как стало ясно, что внутри что-то лопающееся.
     * Иначе пустой бак съедал бы попытки, а после заполнения пришлось бы стрелять заново
     * ради той же вероятности.
     */
    private static void hitContainer(ServerLevel level, BlockPos pos) {
        String agentKey = CbcGcCwaFluids.agentKeyInShootableContainer(level, pos);
        if (agentKey == null) {
            return;
        }
        if (level.random.nextFloat() >= CONTAINER_CHANCE) {
            return;
        }
        CbcGcIgnitionReactions.detonateCharge(level, pos, agentKey);
    }

    /**
     * Лужа вещества на отрезке полёта пули, если она там есть.
     *
     * <p>Отрезок строится от предыдущего положения до текущего: текущее берётся либо у
     * места попадания, либо у самой пули, если промах, а предыдущее — вычитанием
     * {@code deltaMovement}, которое в этот момент ещё равно пройденному за тик пути.
     *
     * <p>Ищется только лопающееся вещество, и напалм отсекается здесь же: он в реакции
     * {@code BURN} и от пули не подрывается.
     */
    private static BlockPos findChargePuddle(Level level, ProjectileEntity projectile, HitResult hit) {
        Vec3 to = hit.getType() == HitResult.Type.MISS ? projectile.position() : hit.getLocation();
        Vec3 from = to.subtract(projectile.getDeltaMovement());

        double distance = from.distanceTo(to);
        int steps = (int) Math.ceil(distance / PATH_SAMPLE_STEP);
        if (steps < 1) {
            steps = 1;
        } else if (steps > PATH_SAMPLE_LIMIT) {
            steps = PATH_SAMPLE_LIMIT;
        }

        for (int i = 0; i <= steps; i++) {
            double progress = (double) i / steps;
            Vec3 point = new Vec3(
                from.x + (to.x - from.x) * progress,
                from.y + (to.y - from.y) * progress,
                from.z + (to.z - from.z) * progress);
            BlockState state = level.getBlockState(BlockPos.containing(point));
            if (!(state.getBlock() instanceof CbcGcReactiveAgentBlock block)) {
                continue;
            }
            if (CbcGcIgnitionReactions.detonates(block.agentKey())) {
                return BlockPos.containing(point);
            }
        }
        return null;
    }
}
