package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcNeurologicalSymptoms {
    private static final class Attack { final int duration; int elapsed,swaps; Attack(int duration){this.duration=duration;} }
    private static final java.util.Map<ServerPlayer,Attack> ACTIVE=new java.util.WeakHashMap<>();
    public static int shakeTicks(int level){return 60+(level-1)*5;}
    public static boolean active(LivingEntity entity){return ACTIVE.containsKey(entity);}
    public static void resumeCritical(ServerPlayer player,int ticks) {
        var attack=new Attack(Math.max(1,Math.min(shakeTicks(5),ticks)));
        attack.swaps=20; // Do not replay inventory drops/swaps when loading a saved terminal attack.
        ACTIVE.put(player,attack);
        PacketDistributor.sendToPlayer(player,new CbcGcSymptomActivePayload("neurological_syndrome",5,attack.duration));
    }
    public static void stopCritical(ServerPlayer player) {
        if(ACTIVE.remove(player)!=null)PacketDistributor.sendToPlayer(player,new CbcGcSymptomActivePayload("neurological_syndrome",5,1));
    }
    public static boolean start(LivingEntity entity,int level) {
        if(!(entity instanceof ServerPlayer player) || !entity.isAlive() || level<1 || level>5 || active(entity)) return false;
        player.closeContainer(); // vanilla returns carried/crafting stacks safely before inventory mutation
        dropHotbar(player,level+1);
        ACTIVE.put(player,new Attack(shakeTicks(level)));
        CbcGcSimpleSymptoms.addEffect(player,MobEffects.MOVEMENT_SLOWDOWN,(5+5*level)*20,2);
        CbcGcSimpleSymptoms.addEffect(player,MobEffects.DIG_SLOWDOWN,(5+5*level)*20,1);
        PacketDistributor.sendToPlayer(player,new CbcGcSymptomActivePayload("neurological_syndrome",level,shakeTicks(level)));
        return true;
    }
    public static void dropHotbar(ServerPlayer player,int count) {
        var occupied=new java.util.ArrayList<Integer>();
        for(int slot=0;slot<9;slot++) if(!player.getInventory().getItem(slot).isEmpty()) occupied.add(slot);
        for(int n=0;n<count && !occupied.isEmpty();n++) {
            int slot=occupied.remove(player.getRandom().nextInt(occupied.size()));
            ItemStack stack=player.getInventory().getItem(slot);
            var dropped=new net.minecraft.world.entity.item.ItemEntity(player.level(),player.getX(),player.getEyeY()-.3,player.getZ(),stack.copy());
            dropped.setPickUpDelay(40); dropped.setThrower(player);
            double angle=player.getRandom().nextDouble()*Math.PI*2,speed=player.getRandom().nextDouble()*.5;
            dropped.setDeltaMovement(-Math.sin(angle)*speed,.2,Math.cos(angle)*speed);
            if(player.level().addFreshEntity(dropped)) player.getInventory().removeItemNoUpdate(slot);
        }
        player.getInventory().setChanged(); player.inventoryMenu.broadcastChanges();
    }
    public static boolean fits(ServerPlayer player,int index,ItemStack stack) {
        if(index<36 || index==40 || stack.isEmpty()) return true;
        return stack.getCount()==1 && player.getEquipmentSlotForItem(stack)==switch(index) {
            case 36 -> net.minecraft.world.entity.EquipmentSlot.FEET;
            case 37 -> net.minecraft.world.entity.EquipmentSlot.LEGS;
            case 38 -> net.minecraft.world.entity.EquipmentSlot.CHEST;
            default -> net.minecraft.world.entity.EquipmentSlot.HEAD;
        };
    }
    public static void swapOnce(ServerPlayer player) {
        var inventory=player.getInventory();
        var pairs=new java.util.ArrayList<int[]>();
        for(int a=0;a<inventory.getContainerSize();a++) for(int b=a+1;b<inventory.getContainerSize();b++)
            if(!(inventory.getItem(a).isEmpty() && inventory.getItem(b).isEmpty())
                    && fits(player,a,inventory.getItem(b)) && fits(player,b,inventory.getItem(a))) pairs.add(new int[]{a,b});
        if(pairs.isEmpty()) return;
        var pair=pairs.get(player.getRandom().nextInt(pairs.size()));
        ItemStack a=inventory.getItem(pair[0]),b=inventory.getItem(pair[1]);
        inventory.setItem(pair[0],b); inventory.setItem(pair[1],a);
        inventory.setChanged(); player.inventoryMenu.broadcastChanges();
    }
    public static void tick(ServerPlayer player) {
        var a=ACTIVE.get(player); if(a==null) return;
        if(!player.isAlive()) { ACTIVE.remove(player); return; }
        int due=Math.min(20,++a.elapsed*20/a.duration);
        while(a.swaps<due) { swapOnce(player); a.swaps++; }
        if(a.elapsed>=a.duration) ACTIVE.remove(player);
    }
    @SubscribeEvent public static void tickEvent(EntityTickEvent.Post e) {
        if(e.getEntity() instanceof ServerPlayer player) tick(player);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){ACTIVE.remove(e.getEntity());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){ACTIVE.remove(e.getEntity());}
    private CbcGcNeurologicalSymptoms() { }
}
