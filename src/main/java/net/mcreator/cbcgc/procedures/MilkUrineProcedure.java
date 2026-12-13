package net.mcreator.cbcgc.procedures;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import javax.annotation.Nullable;

@net.neoforged.fml.common.EventBusSubscriber
public class MilkUrineProcedure {
    private static final java.util.Set<ServerPlayer> pending=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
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
        // RightClickItem fires on both logical sides. Never capture LocalPlayer
        // or ClientLevel in the global server queue (C2ME detects their random
        // being accessed from Server thread during giveItemToPlayer).
        if (!(world instanceof ServerLevel level)
                || !(entity instanceof ServerPlayer player)
                || player.serverLevel() != level
                || !level.getServer().isSameThread())
            return;

        if (player.isShiftKeyDown()) {
            ItemStack heldStack = player.getMainHandItem();
            if (heldStack.is(Items.BUCKET) && !player.isSpectator()) {
                if(event instanceof PlayerInteractEvent.RightClickItem click) {
                    click.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
                    click.setCanceled(true);
                }
                if(!pending.add(player))return;
                int slot=player.getInventory().selected;
                player.swing(InteractionHand.MAIN_HAND, true);

                CbcGcMod.queueServerWork(5, () -> {
                    pending.remove(player);
                    if (player.isRemoved() || !player.isAlive() || player.isSpectator() || player.serverLevel()!=level
                            || level.getServer().isStopped() || player.getInventory().selected!=slot
                            || player.getMainHandItem()!=heldStack || !heldStack.is(Items.BUCKET))return;
                    var filled=new ItemStack(CbcGcModItems.URINE_BUCKET.get());
                    heldStack.shrink(1);
                    if(heldStack.isEmpty())player.setItemInHand(InteractionHand.MAIN_HAND,filled);
                    else ItemHandlerHelper.giveItemToPlayer(player,filled);
                    player.getInventory().setChanged();
                    level.playSound(null, BlockPos.containing(x, y, z),
                            SoundEvents.COW_MILK, SoundSource.NEUTRAL, 1.0F, 1.0F);
                });
            }
        }
    }
}
