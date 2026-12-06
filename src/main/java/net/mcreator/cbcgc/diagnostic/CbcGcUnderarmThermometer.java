package net.mcreator.cbcgc.diagnostic;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.item.CbcGcDiagnosticItem;
import net.mcreator.cbcgc.network.CbcGcThermometerWearPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A physical item outside the inventory while worn. Persists on the patient, with no offline progress. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcUnderarmThermometer {
    public static final String KEY="cbc_gc_underarm_thermometer";
    public static boolean wearing(ServerPlayer p){return p.getPersistentData().contains(KEY);}
    public static boolean place(ServerPlayer examiner,ServerPlayer patient,InteractionHand hand) {
        if(!examiner.server.isSameThread() || wearing(patient))return false;
        var source=examiner.getItemInHand(hand);
        if(!source.is(CbcGcModItems.THERMOMETER))return false;
        var tool=source.copyWithCount(1);var reading=CbcGcDiagnosticItem.data(tool);
        reading.remove("Result");reading.remove("Reading");reading.remove("Preliminary");
        reading.remove("Measuring");reading.remove("Session");reading.remove("Elapsed");reading.remove("Current");
        CbcGcDiagnosticItem.write(tool,reading);
        var state=new CompoundTag();state.put("Tool",tool.save(patient.registryAccess()));
        state.putUUID("Examiner",examiner.getUUID());state.putString("ExaminerName",examiner.getGameProfile().getName());
        state.putInt("Elapsed",0);state.putInt("Current",366);
        state.putLong("MeasuredAt",patient.server.overworld().getDayTime());
        source.shrink(1);patient.getPersistentData().put(KEY,state);
        examiner.getInventory().setChanged();sync(patient);return true;
    }
    /** Clear ownership before handing the item back: repeated packets cannot duplicate it. */
    public static boolean retrieve(ServerPlayer patient) {
        var tool=take(patient);
        if(tool.isEmpty())return false;
        if(patient.getMainHandItem().isEmpty())patient.setItemInHand(InteractionHand.MAIN_HAND,tool);
        else if(patient.getOffhandItem().isEmpty())patient.setItemInHand(InteractionHand.OFF_HAND,tool);
        else if(!patient.getInventory().add(tool))patient.drop(tool,false);
        patient.getInventory().setChanged();return true;
    }
    /** Detaches an intact instrument. Breaking belongs to ItemEntity landing, not to the player's motion. */
    public static net.minecraft.world.entity.item.ItemEntity drop(ServerPlayer patient) {
        var tool=take(patient);
        return tool.isEmpty()?null:patient.drop(tool,false);
    }
    private static ItemStack take(ServerPlayer patient) {
        if(!wearing(patient) || !patient.server.isSameThread())return ItemStack.EMPTY;
        var state=patient.getPersistentData().getCompound(KEY).copy();
        patient.getPersistentData().remove(KEY);sync(patient);
        var tool=ItemStack.parseOptional(patient.registryAccess(),state.getCompound("Tool"));
        if(!tool.is(CbcGcModItems.THERMOMETER))return ItemStack.EMPTY;
        var reading=CbcGcDiagnosticItem.data(tool);
        int temperature=Math.max(320,Math.min(450,state.getInt("Current")));
        reading.putInt("Reading",temperature);
        boolean finished=state.getInt("Elapsed")>=DiagnosticRules.MEASURE_TICKS;
        reading.putBoolean("Preliminary",!finished);
        if(finished && state.hasUUID("Examiner")) {
            reading.put("Result",CbcGcDiagnosticReports.get(patient.serverLevel()).issue(
                    patient.getUUID(),patient.getGameProfile().getName(),state.getUUID("Examiner"),state.getString("ExaminerName"),
                    0,temperature,state.getLong("MeasuredAt")));
        }
        CbcGcDiagnosticItem.write(tool,reading);
        return tool;
    }
    public static void tickPlayer(ServerPlayer p) {
        if(!wearing(p))return;
        if(!p.isAlive()){retrieve(p);return;}
        var persistent=p.getPersistentData();
        boolean jumping=persistent.contains("cbc_gc_diagnostic_jump")
                && p.tickCount-persistent.getInt("cbc_gc_diagnostic_jump")>=0
                && p.tickCount-persistent.getInt("cbc_gc_diagnostic_jump")<=1;
        if(DiagnosticRules.dislodgesThermometer(p.isPassenger(),p.isSprinting(),jumping,p.onClimbable() && Math.abs(p.getDeltaMovement().y)>.005)) {
            drop(p);
            return;
        }
        var state=persistent.getCompound(KEY);
        int elapsed=state.getInt("Elapsed");
        // Continue wearing after two minutes: there is no auto-extraction or completion notification.
        state.putInt("Elapsed",Math.min(DiagnosticRules.MEASURE_TICKS,elapsed+1));
        if(p.tickCount%20==0) {
            state.putInt("Current",CbcGcExaminations.temperatureReading(p));
            state.putLong("MeasuredAt",p.server.overworld().getDayTime());
        }
    }
    private static CbcGcThermometerWearPayload state(ServerPlayer p) {
        return new CbcGcThermometerWearPayload(p.getId(),p.getUUID(),wearing(p));
    }
    private static void sync(ServerPlayer p){PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,state(p));}
    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if(event.getEntity() instanceof ServerPlayer p)tickPlayer(p);
    }
    @SubscribeEvent public static void tracking(PlayerEvent.StartTracking event) {
        if(event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer p)
            PacketDistributor.sendToPlayer(viewer,state(p));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)sync(p);
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer p)sync(p);
    }
    @SubscribeEvent public static void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        // Put it back before vanilla applies keepInventory / death drops.
        if(!event.isCanceled() && event.getEntity() instanceof ServerPlayer p)retrieve(p);
    }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        if(event.getEntity() instanceof ServerPlayer next && event.getOriginal() instanceof ServerPlayer old
                && wearing(old) && !wearing(next)) {
            next.getPersistentData().put(KEY,old.getPersistentData().getCompound(KEY).copy());
            old.getPersistentData().remove(KEY);
        }
    }
    private CbcGcUnderarmThermometer(){}
}
