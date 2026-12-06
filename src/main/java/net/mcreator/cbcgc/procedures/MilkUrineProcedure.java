package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class MilkUrineProcedure {

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != event.getEntity().getUsedItemHand()) {
            return;
        }
        execute(
            event,
            event.getLevel(),
            event.getPos().getX(),
            event.getPos().getY(),
            event.getPos().getZ(),
            event.getEntity()
        );
    }

    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        execute(null, world, x, y, z, entity);
    }

    private static void execute(
        @Nullable Event event,
        LevelAccessor world,
        double x,
        double y,
        double z,
        Entity entity
    ) {
        if (entity == null)
            return;

        if (entity.isShiftKeyDown()) {
            ItemStack heldStack = (entity instanceof LivingEntity _livEnt) ? _livEnt.getMainHandItem() : ItemStack.EMPTY;
            if (heldStack.getItem() == Items.BUCKET) {
                if (entity instanceof Player _player) {
                    ItemStack _stktoremove = new ItemStack(Items.BUCKET);
                    _player.getInventory().clearOrCountMatchingItems(p -> _stktoremove.getItem() == p.getItem(), 1, _player.getInventory());
                }
                if (entity instanceof LivingEntity _entity) {
                    _entity.swing(InteractionHand.MAIN_HAND, true);
                }
                
                CbcGcMod.queueServerWork(5, () -> {
                    if (entity instanceof Player _player) {
                        ItemStack _setstack = new ItemStack(CbcGcModItems.URINE_BUCKET.get());
                        _setstack.setCount(1);
                        ItemHandlerHelper.giveItemToPlayer(_player, _setstack);
                    }
                    if (world instanceof Level _level) {
                        if (!_level.isClientSide()) {
                            _level.playSound(
                                null,
                                BlockPos.containing(x, y, z),
                                SoundEvents.COW_MILK,
                                SoundSource.NEUTRAL,
                                1.0F,
                                1.0F
                            );
                        } else {
                            _level.playLocalSound(
                                x, y, z,
                                SoundEvents.COW_MILK,
                                SoundSource.NEUTRAL,
                                1.0F,
                                1.0F,
                                false
                            );
                        }
                    }
                });
            }
        }
    }
}