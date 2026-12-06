package net.mcreator.cbcgc.damage;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.mcreator.cbcgc.CbcGcMod;

/**
 * Собственный тип урона мода — {@code cbc_gc:chemical}, то есть урон от боевых отравляющих
 * веществ. Раньше эти процедуры били через {@code DamageSources#generic()}, и это работало
 * случайно: {@code minecraft:generic} входит в тег {@code minecraft:bypasses_armor}, поэтому
 * броня его и не режет. Но {@code generic} — это «просто урон», за ним не стоит никакого
 * смысла: он не принадлежит ни одному веществу мода и его нельзя переопределить под конкретный.
 *
 * <h2>Зачем отдельный тип</h2>
 * <p>Свой тип урона даёт одну точку, где решается, режет ли броня урон вещества. Пока тип один
 * и лежит в {@code minecraft:bypasses_armor}, поведение прежнее: броня не помогает, урон
 * проходит полный. Это осознанно — вещество приносит с собой облако, в которое игрок
 * <em>входит</em> и которое тем же ходом дышит, так что обычная броня не должна его спасать.
 *
 * <h2>Почему тип в minecraft:no_knockback</h2>
 * <p>Отдачу удара в 1.21.1 даёт не тип урона, а сам {@code LivingEntity#hurt}: если источник
 * не лежит в {@code minecraft:no_knockback}, он читает {@code DamageSource#getSourcePosition},
 * смотрит вектор от него к сущности и зовёт {@code knockback(0.4, …)} безусловно. Поля
 * {@code knockback} у {@code DamageType} не существует вовсе — в рекорде только {@code msgId},
 * {@code scaling}, {@code exhaustion}, {@code effects} и {@code deathMessageType}.
 *
 * <p>Из-за этого каждое вещество, бьющее через {@link #chemical}, откидывало игрока на 0.4:
 * источник уронов веществ не имеет позиции, вектор вырождается в нулевой, и толчок получался
 * без направления — но сила и импульс от этого не исчезали. У напалма сверху накладывался ещё
 * и собственный {@code shove}, так что там выходило 0.4 плюс 0.22. Единственное честное место,
 * где это решается, — тег, поэтому {@code cbc_gc:chemical} добавлен в
 * {@code data/minecraft/tags/damage_type/no_knockback.json} рядом с {@code bypasses_armor}.
 *
 * <h2>Куда раскладывать при появлении противогаза и ОЗК</h2>
 * <p>Правило, которое задумано: броня режет урон веществ, которые попадают на снаружи и с
 * кожи, — кислоты и напалма, — но не урон веществ, которые действуют через дыхание, — удушающих
 * и отравляющих. Для этого достаточно завести рядом второй тип, например
 * {@code cbc_gc:corrosive}, и убрать его из {@code minecraft:bypasses_armor}; первым делом
 * его начнут наносить {@link net.mcreator.cbcgc.fluid.CbcGcCwaFluids} для кислот и напалма.
 * Логику «снимает ли броня урон» нигде хардкодить не нужно — она целиком в теге.
 */
public final class CbcGcDamageTypes {

    /** Ключ типа урона; сам тип описан в {@code data/cbc_gc/damage_type/chemical.json}. */
    public static final ResourceKey<DamageType> CHEMICAL =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "chemical"));

    /**
     * Едкий урон: кислота и напалм на коже.
     *
     * <p>В отличие от {@link #CHEMICAL}, этот тип <b>не</b> входит в
     * {@code minecraft:bypasses_armor}, поэтому броня его режет. Это и есть вариант B:
     * дыхание закрывает противогаз, кожу — костюм и броня.
     */
    public static final ResourceKey<DamageType> CORROSIVE =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "corrosive"));
    public static final ResourceKey<DamageType> FLAME_JET =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "flame_jet"));
    public static final ResourceKey<DamageType> BLOOD_DRAW =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "blood_draw"));
    public static final ResourceKey<DamageType> BLEEDING =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "bleeding"));
    public static final ResourceKey<DamageType> CRITICAL_EXHAUSTION =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "critical_exhaustion"));
    public static final ResourceKey<DamageType> RESPIRATORY_DISTRESS =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "respiratory_distress"));
    public static final ResourceKey<DamageType> ORGAN_CRISIS =
        ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "organ_crisis"));
    public static DamageSource symptom(Level level,ResourceKey<DamageType> type) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type));
    }

    /**
     * Источник урона от вещества для указанного уровня.
     *
     * <p>Экземпляр {@link DamageType} живёт в реестре уровня, а не в статическом поле, поэтому
     * источник приходится собирать на месте, из уже загруженного реестра. Вызывать только на
     * сервере: на клиенте реестр уровня не заполнен.
     */
    public static DamageSource chemical(Level level) {
        return new DamageSource(
            level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CHEMICAL));
    }

    /** @see #CORROSIVE */
    public static DamageSource corrosive(Level level) {
        return new DamageSource(
            level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(CORROSIVE));
    }

    public static DamageSource bleeding(Level level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BLEEDING));
    }

    private CbcGcDamageTypes() {
    }
}
