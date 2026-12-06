package net.mcreator.cbcgc.create;

import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModBlocks;
import net.mcreator.cbcgc.init.CbcGcModFluidTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

/**
 * Обдув хлором: закалка бронепластины в потоке вентилятора сквозь блок хлора.
 *
 * <p>Create не патчится: у него есть публичный реестр типов обдува
 * {@code CreateBuiltInRegistries.FAN_PROCESSING_TYPE}, куда мод и регистрирует свой тип.
 * Блок хлора — жидкость, поэтому воздушный поток проходит сквозь него без
 * дополнительных тегов, а {@link #isValidAt} видит хлор по типу жидкости.
 *
 * <p>Тип проверяет рецепты {@link CbcGcRecipeTypes#CHLORINE_QUENCHING}: предмет,
 * прошедший сквозь поток, заменяется результатом рецепта. Расход хлора не
 * предусмотрен — как и вода у Create, блок хлора служит переиспользуемой ванной.
 */
public class CbcGcChlorineQuenchingFanType implements FanProcessingType {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID, "chlorine_quenching");

    /** Ключ публичного реестра типов обдува Create. */
    public static final ResourceKey<Registry<FanProcessingType>> REGISTRY_KEY =
            ResourceKey.createRegistryKey(
                    ResourceLocation.fromNamespaceAndPath("create", "fan_processing_type"));

    public static final CbcGcChlorineQuenchingFanType INSTANCE = new CbcGcChlorineQuenchingFanType();

    /**
     * Регистрация идёт через {@link RegisterEvent}: реестр Create замораживается до
     * конструктора мода, поэтому {@code Registry.register} там уже не сработает.
     */
    public static void onRegister(RegisterEvent event) {
        if (!event.getRegistryKey().equals(REGISTRY_KEY)) {
            return;
        }
        event.register(REGISTRY_KEY, ID, () -> INSTANCE);
    }

    @Override
    public boolean isValidAt(Level level, BlockPos pos) {
        // Проверяем сам блок: у лужи мода это надёжнее, чем разбирать состояние жидкости.
        if (level.getBlockState(pos).is(CbcGcModBlocks.CHLORINE.get())) {
            return true;
        }
        FluidState fluid = level.getFluidState(pos);
        return fluid.getFluidType() == CbcGcModFluidTypes.CHLORINE_TYPE.get();
    }

    @Override
    public int getPriority() {
        // Выше Create-овского splashing (400): на одной позиции хлор и вода не стоят,
        // но приоритет делает выбор однозначным, если когда-нибудь пересекутся.
        return 500;
    }

    @Override
    public boolean canProcess(ItemStack stack, Level level) {
        return findRecipe(level, stack) != null;
    }

    @Override
    public List<ItemStack> process(ItemStack stack, Level level) {
        CbcGcChlorineQuenchingRecipe recipe = findRecipe(level, stack);
        if (recipe == null) {
            return null;
        }
        // Тот же помощник, что у Create: корректно обрабатывает стак целиком.
        return RecipeApplier.applyRecipeOn(level, stack, recipe, true);
    }

    private static CbcGcChlorineQuenchingRecipe findRecipe(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return level.getRecipeManager()
                .getRecipeFor(CbcGcRecipeTypes.CHLORINE_QUENCHING, new SingleRecipeInput(stack), level)
                .map(holder -> holder.value())
                .orElse(null);
    }

    @Override
    public void spawnProcessingParticles(Level level, Vec3 pos) {
        if (level.random.nextInt(4) != 0) {
            return;
        }
        RandomSource random = level.random;
        level.addParticle(ParticleTypes.CLOUD,
                pos.x + random.nextGaussian() * 0.15,
                pos.y + random.nextGaussian() * 0.15,
                pos.z + random.nextGaussian() * 0.15,
                0.0, 0.02, 0.0);
    }

    @Override
    public void morphAirFlow(AirFlowParticleAccess access, RandomSource random) {
        // Свой вид потока не нужен: хлор виден по блоку и частицам.
    }

    @Override
    public void affectEntity(Entity entity, Level level) {
        // Вентилятор не травит: газовое поле и так делает это само.
    }
}
