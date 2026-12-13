package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.bio.CbcGcTreatment;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class CbcGcTreatmentItem extends Item {
    public static final int CAPACITY=8;
    private final CbcGcTreatment.Aid aid;
    private final boolean blister;
    public CbcGcTreatmentItem(CbcGcTreatment.Aid aid,boolean blister) {
        super(new Properties().stacksTo(1));
        this.aid=aid;
        this.blister=blister;
    }
    public boolean looseTablet() { return !blister && aid.tablet(); }
    public static int remaining(ItemStack stack) {
        if(stack.isEmpty() || !(stack.getItem() instanceof CbcGcTreatmentItem item))return 0;
        if(!item.blister)return 1;
        return stack.getOrDefault(CbcGcModDataComponents.TABLETS_LEFT.get(),CAPACITY);
    }
    private void consume(Player player,ItemStack stack) {
        if(!blister || remaining(stack)==1) {
            stack.shrink(1);
            return;
        }
        // Old saves allowed stacks of full packs. Open only one of them.
        var opened=stack.getCount()>1?stack.split(1):stack;
        int left=remaining(opened)-1;
        opened.set(CbcGcModDataComponents.TABLETS_LEFT.get(),left);
        if(opened!=stack && !player.getInventory().add(opened))player.drop(opened,false);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        if(player instanceof ServerPlayer server) {
            if(!CbcGcTreatment.use(server,aid))return InteractionResultHolder.fail(stack);
            if(!server.isCreative())consume(server,stack);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,TooltipContext context,java.util.List<Component> lines,TooltipFlag flags) {
        if(blister)lines.add(Component.translatable("treatment.cbc_gc.tablets",remaining(stack),CAPACITY));
        lines.add(Component.translatable("treatment.cbc_gc.hint."+aid.id));
    }
}
