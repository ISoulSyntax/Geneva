package net.mcreator.cbcgc.gametest;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcSyringeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder(CbcGcMod.MODID)
@PrefixGameTestTemplate(false)
public final class CbcGcSyringeGameTests {
    private static CbcGcSyringeItem syringe() { return (CbcGcSyringeItem)CbcGcModItems.SYRINGE.get(); }
    private static Player user(GameTestHelper helper,int count) {
        var user=helper.makeMockPlayer(GameType.SURVIVAL);
        var pos=helper.absolutePos(new BlockPos(4,1,2)); user.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        user.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get(),count));
        return user;
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeSamplesPassiveHostileAndUnusualMobsWithSafeDamage(GameTestHelper helper) {
        for(var type:java.util.List.of(EntityType.COW,EntityType.CREEPER,EntityType.ENDERMAN,EntityType.ZOMBIE,EntityType.IRON_GOLEM,EntityType.SNOW_GOLEM)) {
            var donor=(Mob)helper.spawn(type,new BlockPos(4,1,4)); donor.setNoAi(true);
            var user=user(helper,1); float health=donor.getHealth();
            helper.assertTrue(syringe().draw(user,donor,InteractionHand.MAIN_HAND).consumesAction(),"draw succeeds for "+type);
            var full=user.getMainHandItem(); var sample=CbcGcSyringeItem.sample(full);
            helper.assertTrue(sample!=null && sample.donorType().equals(BuiltInRegistries.ENTITY_TYPE.getKey(type)),"exact species saved");
            helper.assertTrue(sample.donor().equals(donor.getUUID()),"individual donor saved");
            helper.assertValueEqual(sample.rgb(),CbcGcBloodColors.color(sample.donorType().toString()),"species colour saved");
            helper.assertValueEqual(full.getMaxStackSize(),1,"filled syringe is not stackable");
            helper.assertTrue(Math.abs(donor.getHealth()-Math.max(1,health-3))<.001F,"sampling deals three HP without killing");
            donor.discard();
        }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeCanSampleSelfAndAnotherPlayer(GameTestHelper helper) {
        var self=user(helper,1); self.setShiftKeyDown(true);
        helper.assertTrue(syringe().use(helper.getLevel(),self,InteractionHand.MAIN_HAND).getResult().consumesAction(),"sneak use samples own blood");
        var own=CbcGcSyringeItem.sample(self.getMainHandItem());
        helper.assertTrue(own!=null && own.donor().equals(self.getUUID()) && own.donorType().getPath().equals("player"),"self identity preserved");
        var donor=user(helper,1); var pos=helper.absolutePos(new BlockPos(4,1,4)); donor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var source=user(helper,1); boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(true);
            helper.assertTrue(syringe().draw(source,donor,InteractionHand.MAIN_HAND).consumesAction(),"another player can be sampled when PvP allows it");
            var sample=CbcGcSyringeItem.sample(source.getMainHandItem());
            helper.assertTrue(sample!=null && sample.donor().equals(donor.getUUID()),"player donor is not confused with collector");
            helper.assertValueEqual(sample.rgb(),CbcGcBloodColors.color("minecraft:player"),"player blood is red");
        } finally { helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeRespectsPlayerPvpAndAllowsSelfWithPvpOff(GameTestHelper helper) {
        var source=user(helper,1); var donor=user(helper,1);
        var pos=helper.absolutePos(new BlockPos(4,1,4)); donor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(false);
            helper.assertTrue(syringe().draw(source,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"PvP disabled protects another player's blood");
            helper.assertTrue(CbcGcSyringeItem.sample(source.getMainHandItem())==null,"rejected sample does not fill syringe");
            helper.assertTrue(syringe().draw(source,source,InteractionHand.MAIN_HAND).consumesAction(),"PvP disabled does not prevent self-sampling");
        } finally { helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeSplitsEmptyStackAndCannotOverwriteOrSpamDonor(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.CREEPER,new BlockPos(4,1,4)); donor.setNoAi(true);
        var user=user(helper,16);
        helper.assertValueEqual(user.getMainHandItem().getMaxStackSize(),1,"all empty syringes stay single");
        syringe().draw(user,donor,InteractionHand.MAIN_HAND);
        helper.assertValueEqual(user.getMainHandItem().getCount(),15,"one empty syringe consumed");
        ItemStack filled=ItemStack.EMPTY;
        for(int i=0;i<user.getInventory().getContainerSize();i++) {
            var stack=user.getInventory().getItem(i);
            if(CbcGcSyringeItem.sample(stack)!=null) { helper.assertTrue(filled.isEmpty(),"only one sample is produced"); filled=stack; }
        }
        helper.assertFalse(filled.isEmpty(),"filled sample delivered to inventory");
        var sample=CbcGcSyringeItem.sample(filled); var snapshot=filled.copy();
        var other=user(helper,1);
        helper.assertTrue(syringe().draw(other,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"one sample per mob applies to different collectors too");
        user.setItemInHand(InteractionHand.OFF_HAND,filled);
        helper.assertTrue(syringe().draw(user,donor,InteractionHand.OFF_HAND)==InteractionResult.FAIL,"filled syringe cannot overwrite sample");
        helper.assertTrue(sample.equals(CbcGcSyringeItem.sample(user.getOffhandItem())) && sample.equals(CbcGcSyringeItem.sample(snapshot)),"sample and slot snapshots remain unchanged");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeBloodSurvivesSaveAndNetworkRoundTrip(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.ENDERMAN,new BlockPos(4,1,4)); donor.setNoAi(true);
        var user=user(helper,1); syringe().draw(user,donor,InteractionHand.MAIN_HAND);
        var full=user.getMainHandItem(); var sample=CbcGcSyringeItem.sample(full);
        var restored=ItemStack.parse(helper.getLevel().registryAccess(),full.save(helper.getLevel().registryAccess())).orElseThrow();
        helper.assertTrue(sample.equals(CbcGcSyringeItem.sample(restored)),"all provenance fields survive item serialization");
        helper.assertValueEqual(restored.getMaxStackSize(),1,"single-sample limit persists");
        var buffer=io.netty.buffer.Unpooled.buffer();
        try {
            CbcGcBloodSample.STREAM_CODEC.encode(buffer,sample);
            helper.assertTrue(sample.equals(CbcGcBloodSample.STREAM_CODEC.decode(buffer)),"network colour and donor metadata survive round trip");
        } finally { buffer.release(); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeRejectsDeadDecorativeAndDistantTargets(GameTestHelper helper) {
        var user=user(helper,1);
        var armor=helper.spawn(EntityType.ARMOR_STAND,new BlockPos(4,1,4));
        helper.assertTrue(syringe().draw(user,armor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"armor stand is not a living donor species");
        var cow=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); cow.setNoAi(true); cow.setHealth(0);
        helper.assertTrue(syringe().draw(user,cow,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"dead targets rejected");
        var distant=helper.spawn(EntityType.ZOMBIE,new BlockPos(4,1,7)); distant.setNoAi(true);
        helper.assertTrue(syringe().draw(user,distant,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"cannot draw remotely");
        helper.assertValueEqual(user.getMainHandItem().getCount(),1,"failed draws leave syringe untouched");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeFullInventoryDropsOneSampleWithoutLosingEmptyStack(GameTestHelper helper) {
        var user=user(helper,16);
        for(int i=0;i<user.getInventory().getContainerSize();i++) if(i!=user.getInventory().selected)
            user.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true);
        syringe().draw(user,donor,InteractionHand.MAIN_HAND);
        var drops=helper.getLevel().getEntitiesOfClass(ItemEntity.class,user.getBoundingBox().inflate(3),item->CbcGcSyringeItem.sample(item.getItem())!=null);
        helper.assertValueEqual(drops.size(),1,"full inventory drops exactly one sample");
        helper.assertValueEqual(user.getMainHandItem().getCount(),15,"unfilled syringes remain in hand");
        helper.assertValueEqual(drops.getFirst().getItem().getCount(),1,"drop contains one full syringe");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeInterceptsVillagerBeforeTrading(GameTestHelper helper) {
        var user=user(helper,1); var donor=helper.spawn(EntityType.VILLAGER,new BlockPos(4,1,4)); donor.setNoAi(true);
        var event=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(user,InteractionHand.MAIN_HAND,donor);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(event.isCanceled() && event.getCancellationResult().consumesAction(),"sample handles entity interaction before vanilla trade UI");
        helper.assertTrue(CbcGcSyringeItem.sample(user.getMainHandItem())!=null,"event actually produced a sample");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeHonorsPreviouslyCancelledInteraction(GameTestHelper helper) {
        var user=user(helper,1); var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract> deny=event->{
            if(event.getEntity()==user) { event.setCanceled(true); event.setCancellationResult(InteractionResult.FAIL); }
        };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS; bus.addListener(deny);
        try {
            bus.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(user,InteractionHand.MAIN_HAND,donor));
            helper.assertTrue(CbcGcSyringeItem.sample(user.getMainHandItem())==null,"cancelled protection event must not produce blood");
        } finally { bus.unregister(deny); }
        var specific=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific(user,InteractionHand.MAIN_HAND,donor,net.minecraft.world.phys.Vec3.ZERO);
        bus.post(specific);
        helper.assertTrue(specific.isCanceled() && CbcGcSyringeItem.sample(user.getMainHandItem())!=null,"precise-hit interaction also supports sampling");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDragonPartStoresParentIdentity(GameTestHelper helper) {
        var dragon=EntityType.ENDER_DRAGON.create(helper.getLevel());
        var pos=helper.absolutePos(new BlockPos(4,1,4));
        dragon.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        dragon.head.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var user=user(helper,1);
        helper.assertTrue(syringe().draw(user,dragon.head,InteractionHand.MAIN_HAND).consumesAction(),"multipart mob can be sampled by touching its part");
        var sample=CbcGcSyringeItem.sample(user.getMainHandItem());
        helper.assertTrue(sample!=null && sample.donor().equals(dragon.getUUID()) && sample.donorType().getPath().equals("ender_dragon"),"sample belongs to whole dragon, not its head entity");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeCreativeCollectionStillTransfersOneItem(GameTestHelper helper) {
        var user=helper.makeMockPlayer(GameType.CREATIVE);
        var pos=helper.absolutePos(new BlockPos(4,1,2)); user.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        user.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        var donor=helper.spawn(EntityType.CREEPER,new BlockPos(4,1,4)); donor.setNoAi(true);
        syringe().draw(user,donor,InteractionHand.MAIN_HAND);
        helper.assertTrue(CbcGcSyringeItem.sample(user.getMainHandItem())!=null && user.getMainHandItem().getCount()==1,"creative also turns one real syringe into one sample");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void creativePlayerCanDonateBloodWithoutDamage(GameTestHelper helper) {
        var donor=helper.makeMockPlayer(GameType.CREATIVE);
        var pos=helper.absolutePos(new BlockPos(4,1,2)); donor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        float health=donor.getHealth();
        donor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(CbcGcModItems.SYRINGE.get()));
        var result=syringe().draw(donor,donor,InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction() && CbcGcSyringeItem.sample(donor.getMainHandItem())!=null,
                "creative player is a valid blood donor");
        helper.assertValueEqual(donor.getHealth(),health,"creative donation does not attempt damage");
        helper.assertTrue(CbcGcBloodSampling.nextPlayerDraw(donor)>donor.level().getGameTime(),
                "creative donor still receives normal five-minute cooldown");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void bloodPaletteCoversEveryVanillaMob(GameTestHelper helper) {
        int checked=0;
        for(var type:BuiltInRegistries.ENTITY_TYPE) {
            var id=BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if(!id.getNamespace().equals("minecraft")) continue;
            var entity=type.create(helper.getLevel());
            if(entity instanceof Mob) {
                checked++;
                helper.assertTrue(CbcGcBloodColors.hasExplicit(id.toString()),"missing blood colour for "+id);
            }
        }
        helper.assertTrue(checked>70,"coverage includes hostile, passive and unusual vanilla mobs");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeStoresActualDyedColourWithoutLaterChangingSample(GameTestHelper helper) {
        var sheep=helper.spawn(EntityType.SHEEP,new BlockPos(4,1,4)); sheep.setNoAi(true); sheep.setColor(DyeColor.BLUE);
        var user=user(helper,1); syringe().draw(user,sheep,InteractionHand.MAIN_HAND);
        var sample=CbcGcSyringeItem.sample(user.getMainHandItem());
        helper.assertTrue(sample!=null && sample.rgb()==(DyeColor.BLUE.getTextureDiffuseColor() & 0xFFFFFF),"dyed sheep's real colour is used");
        sheep.setColor(DyeColor.RED);
        helper.assertValueEqual(CbcGcSyringeItem.sample(user.getMainHandItem()).rgb(),DyeColor.BLUE.getTextureDiffuseColor() & 0xFFFFFF,"stored blood colour does not mutate when donor changes");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDamageIsNonlethalAndDoesNotKnockBack(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true); donor.setHealth(2);
        var velocity=new net.minecraft.world.phys.Vec3(.12,.01,-.2); donor.setDeltaMovement(velocity);
        var user=user(helper,1);
        helper.assertTrue(syringe().draw(user,donor,InteractionHand.MAIN_HAND).consumesAction(),"low health draw still succeeds safely");
        helper.assertTrue(donor.isAlive() && donor.getHealth()==1F,"blood draw leaves at least half a heart");
        helper.assertTrue(donor.getDeltaMovement().equals(velocity),"blood draw cannot alter velocity with knockback");
        var weak=helper.spawn(EntityType.PIG,new BlockPos(4,1,4)); weak.setNoAi(true); weak.setHealth(1);
        var second=user(helper,1);
        helper.assertTrue(syringe().draw(second,weak,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"one-HP donor is not put at risk");
        helper.assertTrue(CbcGcSyringeItem.sample(second.getMainHandItem())==null && !CbcGcBloodSampling.mobSampled(weak),"failed low-health draw consumes neither syringe nor mob's sample");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeMobLimitPersistsAfterHealingSaveAndLegacyMigration(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true);
        syringe().draw(user(helper,1),donor,InteractionHand.MAIN_HAND); donor.setHealth(donor.getMaxHealth());
        var saved=donor.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        var restored=EntityType.COW.create(helper.getLevel()); restored.load(saved);
        var second=user(helper,1);
        helper.assertTrue(CbcGcBloodSampling.mobSampled(restored),"once-per-mob flag survives saving and healing");
        helper.assertTrue(syringe().draw(second,restored,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"another collector cannot take a second sample after reload");
        var legacy=helper.spawn(EntityType.PIG,new BlockPos(4,1,4)); legacy.setNoAi(true);
        legacy.getPersistentData().putLong(CbcGcBloodSampling.LEGACY_NEXT_DRAW,-100);
        helper.assertTrue(syringe().draw(second,legacy,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"even expired old-version mob samples count as already taken");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringePlayerCooldownIsFiveMinutesAndSharedAcrossCollectors(GameTestHelper helper) {
        var donor=user(helper,1); var pos=helper.absolutePos(new BlockPos(4,1,4)); donor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        var first=user(helper,1); var second=user(helper,1);
        boolean pvp=helper.getLevel().getServer().isPvpAllowed();
        try {
            helper.getLevel().getServer().setPvpAllowed(true);
            helper.assertTrue(syringe().draw(first,donor,InteractionHand.MAIN_HAND).consumesAction(),"first player sample succeeds");
            helper.assertTrue(CbcGcBloodSampling.nextPlayerDraw(donor)-helper.getLevel().getGameTime()==6000,"donor deadline is exactly five minutes / six thousand server ticks");
            helper.assertTrue(syringe().draw(second,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"different collector cannot bypass player cooldown");
            helper.assertTrue(CbcGcSyringeItem.sample(second.getMainHandItem())==null,"cooldown rejection leaves syringe empty");
            // Shorten only this test fixture's timestamp; the production duration above is asserted as 6000.
            donor.getPersistentData().putLong(CbcGcBloodSampling.PLAYER_NEXT_DRAW,helper.getLevel().getGameTime()+3);
        } finally { helper.getLevel().getServer().setPvpAllowed(pvp); }
        helper.runAtTickTime(10,()-> {
            boolean previous=helper.getLevel().getServer().isPvpAllowed();
            try {
                helper.getLevel().getServer().setPvpAllowed(true);
                donor.invulnerableTime=0; // Mock players are not ticked by the world.
                helper.assertTrue(syringe().draw(second,donor,InteractionHand.MAIN_HAND).consumesAction(),"player can donate again once deadline passes");
                helper.succeed();
            } finally { helper.getLevel().getServer().setPvpAllowed(previous); }
        });
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringePlayerCooldownSurvivesDeathCloneAndMigratesLegacyData(GameTestHelper helper) {
        var original=user(helper,1);
        helper.assertTrue(syringe().draw(original,original,InteractionHand.MAIN_HAND).consumesAction(),"self donation succeeds");
        var clone=user(helper,1); clone.setUUID(original.getUUID());
        CbcGcBloodSampling.clone(new net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone(clone,original,true));
        helper.assertTrue(CbcGcBloodSampling.nextPlayerDraw(clone)==CbcGcBloodSampling.nextPlayerDraw(original),"respawn keeps donor cooldown");
        helper.assertTrue(syringe().draw(clone,clone,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"death cannot reset five-minute limit");
        var legacy=user(helper,1); long now=helper.getLevel().getGameTime();
        legacy.getPersistentData().putLong(CbcGcBloodSampling.LEGACY_NEXT_DRAW,now+60);
        helper.assertTrue(CbcGcBloodSampling.nextPlayerDraw(legacy)==now+6000,"old player sample timestamp upgrades from three seconds to five minutes");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDeniedDamageDoesNotConsumeSampleOrSyringe(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true); donor.setInvulnerable(true);
        var user=user(helper,1);
        helper.assertTrue(syringe().draw(user,donor,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"damage immunity rejects collection");
        helper.assertTrue(CbcGcSyringeItem.sample(user.getMainHandItem())==null && user.getMainHandItem().getCount()==1,"empty syringe retained");
        helper.assertFalse(CbcGcBloodSampling.mobSampled(donor),"failed damage does not spend donor's only sample");
        donor.setInvulnerable(false);
        helper.assertTrue(syringe().draw(user,donor,InteractionHand.MAIN_HAND).consumesAction(),"donor can still be sampled after protection is removed");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeNonlethalGuardClampsAmplifiedDamage(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true); donor.setHealth(2);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre> amplify=event->{
            if(event.getEntity()==donor) event.setNewDamage(1000);
        };
        var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS; bus.addListener(amplify);
        try {
            helper.assertTrue(syringe().draw(user(helper,1),donor,InteractionHand.MAIN_HAND).consumesAction(),"amplified hit is still a valid safe draw");
            helper.assertTrue(donor.isAlive() && donor.getHealth()==1F,"late damage clamp prevents lethal amplification");
        } finally { bus.unregister(amplify); }
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDrawDoesNotDamageArmor(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.ZOMBIE,new BlockPos(4,1,4)); donor.setNoAi(true);
        donor.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
        float health=donor.getHealth();
        helper.assertTrue(syringe().draw(user(helper,1),donor,InteractionHand.MAIN_HAND).consumesAction(),"armored mob can be sampled");
        helper.assertTrue(Math.abs(health-donor.getHealth()-3)<.001F,"blood damage is not reduced by armor points");
        helper.assertValueEqual(donor.getItemBySlot(EquipmentSlot.CHEST).getDamageValue(),0,"needle must not wear out armor");
        helper.assertTrue(donor.getLastDamageSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD),"needle must not be usable to grind shield durability on failed draws");
        helper.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void syringeDeathSafeguardDoesNotProtectOtherDamageTypes(GameTestHelper helper) {
        var donor=helper.spawn(EntityType.COW,new BlockPos(4,1,4)); donor.setNoAi(true); donor.setHealth(0);
        var type=helper.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(net.mcreator.cbcgc.damage.CbcGcDamageTypes.BLOOD_DRAW);
        var event=new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(donor,new net.minecraft.world.damagesource.DamageSource(type));
        CbcGcBloodDrawDamage.preventDeath(event);
        helper.assertTrue(event.isCanceled() && donor.getHealth()==1,"final blood-only safeguard vetoes lethal draw");
        donor.setHealth(0);
        var ordinary=new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(donor,helper.getLevel().damageSources().generic());
        CbcGcBloodDrawDamage.preventDeath(ordinary);
        helper.assertTrue(!ordinary.isCanceled() && donor.getHealth()==0,"ordinary combat/death must remain unaffected");
        helper.succeed();
    }
}
