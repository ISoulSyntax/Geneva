package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;
import net.mcreator.cbcgc.fluid.CbcGcGasField;
import net.mcreator.cbcgc.fluid.CbcGcIgnitionReactions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/** Разбивание привязано к падению обычного ItemEntity, не к ItemTossEvent.
 * Поэтому одинаково работают Q, смерть, выброс диспенсером и разрушение сундука.
 * До приземления предмет можно перехватить; после — он расходуется ровно один раз.
 */
@EventBusSubscriber(modid = CbcGcMod.MODID)
public final class CbcGcTestTubeSpills {
    /** Мгновенное распыление при ударе, поверх штатного испарения лужицы. */
    private static final float GAS_BURST_PEAK = .65F;
    private static final int GAS_BURST_RADIUS = 2;
    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && item.level() instanceof ServerLevel level)
            shatterOnLanding(level,item);
    }

    public static boolean shatterOnLanding(ServerLevel level, ItemEntity item) {
        if (!item.isAlive() || !item.onGround() || !(item.getItem().getItem() instanceof CbcGcTestTubeItem)) return false;
        if(net.mcreator.cbcgc.bio.CbcGcTubePathogens.sample(item.getItem())) {
            var traces=net.mcreator.cbcgc.bio.CbcGcTubePathogens.contents(item.getItem());
            var bioPosition=net.mcreator.cbcgc.bio.CbcGcBioSpace.anchor(item,item.position().add(0,.2,0));
            item.discard();level.playSound(null,item.blockPosition(),SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.7F,1.3F);
            for(var trace:traces)net.mcreator.cbcgc.bio.CbcGcBioEnvironment.get(level).release(level,bioPosition,trace,System.currentTimeMillis());
            return true;
        }
        FluidStack fluid = CbcGcTestTubeItem.fluid(item.getItem());
        if (fluid.isEmpty()) return false;
        // Сначала помечаем сущность удалённой: повторное событие не разольёт её снова.
        item.discard();
        level.playSound(null,item.getX(),item.getY(),item.getZ(),SoundEvents.GLASS_BREAK,SoundSource.BLOCKS,.7F,1.3F);
        level.sendParticles(ParticleTypes.CRIT,item.getX(),item.getY()+.08,item.getZ(),6,.12,.06,.12,.04);
        String key = ownAgentKey(fluid);
        if (explodesOnLanding(fluid)) {
            // Радиус взрыва масштабируется кубическим корнем объёма: четверть
            // ведра не должна взрываться как целая лужа. Базовая мощность — из
            // существующего конфига, а не второй независимой таблицы.
            float power = CbcGcIgnitionReactions.puddlePower(key) * (float)Math.cbrt(volumeFraction(fluid));
            if (power > 0) level.explode(null,item.getX(),item.getY(),item.getZ(),power,
                    net.minecraft.world.level.Level.ExplosionInteraction.BLOCK);
            // Взрывчатая пробирка не оставляет лужу и не выдаёт газ.
            return true;
        }
        placeFlowing(level,item.blockPosition(),fluid);
        var agent = key == null ? null : CbcGcCwaFluids.agent(key);
        if (agent != null && agent.vapor() != null) {
            float portion = Math.min(CbcGcTestTubeItem.CAPACITY,fluid.getAmount()) / (float)CbcGcTestTubeItem.CAPACITY;
            CbcGcGasField.emitCloud(level,item.blockPosition().above(),key,GAS_BURST_PEAK*portion,
                    Math.max(1,(int)Math.ceil(GAS_BURST_RADIUS*Math.cbrt(portion))));
        }
        return true;
    }

    /** Совпадение имени чужой жидкости не должно включать нашу взрывчатку/эффекты. */
    private static String ownAgentKey(FluidStack fluid) {
        return BuiltInRegistries.FLUID.getKey(fluid.getFluid()).getNamespace().equals(CbcGcMod.MODID)
                ? CbcGcCwaFluids.agentKeyOf(fluid.getFluid()) : null;
    }

    public static boolean explodesOnLanding(FluidStack fluid) {
        if (fluid.isEmpty()) return false;
        String key = ownAgentKey(fluid);
        return "nitroglycerin".equals(key) || "acetone_peroxide".equals(key);
    }

    private static float volumeFraction(FluidStack fluid) {
        return Math.min(CbcGcTestTubeItem.CAPACITY,fluid.getAmount()) / 1000F;
    }

    /** Никогда не fallback-имся на source.defaultFluidState(): это создало бы ведро
     * из четверти ведра. Не размещаемые в мире жидкости (например, молоко ряда модов)
     * теряются со стеклом, а не превращаются в воду или произвольный блок.
     */
    public static boolean placeFlowing(ServerLevel level, BlockPos impact, FluidStack contents) {
        if (contents.isEmpty() || !(contents.getFluid() instanceof FlowingFluid fluid)) return false;
        BlockPos pos = impact;
        BlockState at = level.getBlockState(pos);
        if (!at.canBeReplaced() && at.getFluidState().isEmpty()) pos = pos.above();
        at = level.getBlockState(pos);
        // Не затираем чужие жидкости, содержимое хранилищ и waterlogged-блоки.
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos) || !at.canBeReplaced()
                || !at.getFluidState().isEmpty() || level.getBlockEntity(pos) != null) return false;
        int amount = Math.max(1,Math.min(7,(contents.getAmount()*8+999)/1000));
        FluidState flowing = fluid.getFlowing(amount,false);
        BlockState state = flowing.createLegacyBlock();
        if (flowing.isSource() || !(state.getBlock() instanceof LiquidBlock) || state.getFluidState().isSource()) return false;
        if (contents.getFluidType().isVaporizedOnPlacement(level,pos,contents)) {
            contents.getFluidType().onVaporize(null,level,pos,contents);
            return true;
        }
        // Низкий текущий уровень (250 мБ → 2/8), далее обычный тик жидкости:
        // без источника лужица сама исчезает, сохраняя штатные реакции веществ.
        return level.setBlock(pos,state,3);
    }

    private CbcGcTestTubeSpills() { }
}
