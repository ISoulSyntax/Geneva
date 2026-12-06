package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcItemContamination {
    public static final TagKey<Item> ALLOWED=tag("contaminable_items"),EXCLUDED=tag("non_contaminable_items"),FOOD=tag("contaminable_food"),EQUIPMENT=tag("contaminable_equipment");
    private static TagKey<Item> tag(String id){return TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath(CbcGcMod.MODID,id));}
    public static boolean eligible(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(EXCLUDED) && !stack.is(FOOD)
                && !stack.has(net.minecraft.core.component.DataComponents.FOOD)
                && !(stack.getItem() instanceof BucketItem) && !(stack.getItem() instanceof net.mcreator.cbcgc.item.CbcGcTestTubeItem)
                && !(stack.getItem() instanceof net.mcreator.cbcgc.item.CbcGcSyringeItem)
                && stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM)==null
                && (stack.is(ALLOWED) || stack.is(EQUIPMENT) || stack.getItem() instanceof ArmorItem);
    }
    public static long lifetime(CbcGcPathogenBlueprint blueprint) {
        String[] parts=blueprint.config().substring(8).split(";modules=",-1)[0].split(",");
        java.util.Map<String,Double> factors=java.util.Map.ofEntries(
                java.util.Map.entry("genome:dsdna",1.5),java.util.Map.entry("genome:ssdna",.75),java.util.Map.entry("genome:dsrna",1.25),
                java.util.Map.entry("genome:ssrna_plus",.75),java.util.Map.entry("genome:ssrna_minus",1.1),java.util.Map.entry("genome:ssrna_rt",.7),
                java.util.Map.entry("capsid:icosahedral",1.35),java.util.Map.entry("capsid:helical",.85),java.util.Map.entry("capsid:bullet",.6),
                java.util.Map.entry("capsid:brick",1.25),java.util.Map.entry("capsid:conical",1.1),java.util.Map.entry("capsid:pleomorphic",.8),
                java.util.Map.entry("envelope:naked",1.5),java.util.Map.entry("envelope:lipid",.4),java.util.Map.entry("envelope:double_layer",1.75),java.util.Map.entry("envelope:pseudo",1.5),
                java.util.Map.entry("surface:classic",1.0),java.util.Map.entry("surface:enzymatic",.9),java.util.Map.entry("surface:double_lock",.95),java.util.Map.entry("surface:glycan",1.1));
        double hours=4;for(String part:parts)hours*=factors.getOrDefault(part,1.0);
        hours=Math.max(.25,Math.min(24,hours));int drying=blueprint.level("drying_resistance");
        if(drying>0)hours*=8.2*drying;
        return Math.round(Math.min(168,hours)*3_600_000);
    }
    public static java.util.List<CbcGcBioTrace> traces(ItemStack stack,long now) {
        java.util.List<CbcGcBioTrace> old=stack.getOrDefault(CbcGcModDataComponents.BIO_TRACES,java.util.List.of());
        var live=old.stream().filter(t->t.alive(now)).toList();
        if(!live.equals(old)){if(live.isEmpty())stack.remove(CbcGcModDataComponents.BIO_TRACES);else stack.set(CbcGcModDataComponents.BIO_TRACES,live);}
        return live;
    }
    public static void contaminate(LivingEntity source,ItemStack stack,long now) {
        if(!eligible(stack))return;
        var added=new java.util.ArrayList<CbcGcBioTrace>();
        for(var infection:CbcGcInfections.list(source,now)) if(CbcGcTransmission.contagious(infection,now) && infection.blueprint().level("object_transmission")>0)
            added.add(CbcGcBioTrace.from(infection,now+lifetime(infection.blueprint())));
        if(!added.isEmpty())stack.set(CbcGcModDataComponents.BIO_TRACES,CbcGcBioTrace.merge(traces(stack,now),added,now));
    }
    public static void expose(LivingEntity target,ItemStack stack,boolean canRoll,long tick,long now) {
        for(var trace:traces(stack,now)) CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.OBJECT,1,canRoll,tick,now,target.getRandom().nextDouble());
    }
    public static void exposeArmor(LivingEntity target,ItemStack stack,long tick,long now) {
        var attempts=target.getPersistentData().getCompound("cbc_gc_bio_armor_attempts");
        for(String key:attempts.getAllKeys().toArray(String[]::new))
            if(tick-attempts.getLong(key)>=1200)attempts.remove(key);
        for(var trace:traces(stack,now)) {
            String key=trace.strain().toString();
            boolean ready=!attempts.contains(key);
            var result=CbcGcTransmission.dose(target,trace,CbcGcTransmission.Route.OBJECT,1,ready,tick,now,target.getRandom().nextDouble());
            if(ready && (result==CbcGcTransmission.Result.FAILED_CHANCE || result==CbcGcTransmission.Result.ADDED || result==CbcGcTransmission.Result.FULL)
                    && attempts.size()<8)attempts.putLong(key,tick);
        }
        target.getPersistentData().put("cbc_gc_bio_armor_attempts",attempts);
    }
    /** Explicit inventory-click merge: unlike a comparator, it may safely update expiration and transfer actual counts. */
    public static boolean mergeStacks(ItemStack destination,ItemStack source,int limit,long now) {
        if(destination.isEmpty() || source.isEmpty() || destination==source)return false;
        var a=traces(destination,now);var b=traces(source,now);if(a.isEmpty() || b.isEmpty())return false;
        var left=new java.util.HashMap<java.util.UUID,String>();var right=new java.util.HashMap<java.util.UUID,String>();
        for(var trace:a)left.put(trace.strain(),trace.config());for(var trace:b)right.put(trace.strain(),trace.config());
        if(!left.equals(right))return false;
        var plainA=destination.copy();var plainB=source.copy();plainA.remove(CbcGcModDataComponents.BIO_TRACES);plainB.remove(CbcGcModDataComponents.BIO_TRACES);
        if(!ItemStack.isSameItemSameComponents(plainA,plainB))return false;
        int moved=Math.min(source.getCount(),Math.min(limit,destination.getMaxStackSize())-destination.getCount());if(moved<=0)return false;
        destination.set(CbcGcModDataComponents.BIO_TRACES,CbcGcBioTrace.merge(a,b,now));destination.grow(moved);source.shrink(moved);return true;
    }
    @SubscribeEvent public static void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent e) {
        if(!e.getPlayer().level().isClientSide)contaminate(e.getPlayer(),e.getEntity().getItem(),System.currentTimeMillis());
    }
    @SubscribeEvent public static void pickup(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Post e) {
        if(!e.getPlayer().level().isClientSide)expose(e.getPlayer(),e.getOriginalStack(),true,CbcGcTransmission.clock(e.getPlayer()),System.currentTimeMillis());
    }
    @SubscribeEvent public static void use(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem e) {
        if(!e.getEntity().level().isClientSide) {long now=System.currentTimeMillis();contaminate(e.getEntity(),e.getItemStack(),now);expose(e.getEntity(),e.getItemStack(),true,CbcGcTransmission.clock(e.getEntity()),now);}
    }
    @SubscribeEvent public static void equip(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent e) {
        if(e.getEntity().level() instanceof net.minecraft.server.level.ServerLevel) {
            long now=System.currentTimeMillis();contaminate(e.getEntity(),e.getTo(),now);
            if(e.getSlot().getType()==net.minecraft.world.entity.EquipmentSlot.Type.HUMANOID_ARMOR)
                exposeArmor(e.getEntity(),e.getTo(),CbcGcTransmission.clock(e.getEntity()),now);
            else expose(e.getEntity(),e.getTo(),true,CbcGcTransmission.clock(e.getEntity()),now);
        }
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void block(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if(!e.getEntity().level().isClientSide){long now=System.currentTimeMillis();contaminate(e.getEntity(),e.getItemStack(),now);expose(e.getEntity(),e.getItemStack(),true,CbcGcTransmission.clock(e.getEntity()),now);}
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void attack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if(!e.getEntity().level().isClientSide){long now=System.currentTimeMillis();var held=e.getEntity().getMainHandItem();contaminate(e.getEntity(),held,now);expose(e.getEntity(),held,true,CbcGcTransmission.clock(e.getEntity()),now);}
    }
    private CbcGcItemContamination() { }
}
