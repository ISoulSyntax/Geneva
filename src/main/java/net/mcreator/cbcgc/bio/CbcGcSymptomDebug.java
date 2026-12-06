package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.network.CbcGcSymptomDebugPayload;
import net.mcreator.cbcgc.network.CbcGcSymptomDebugOpenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Guarded server endpoint for the symptom-debug item. */
public final class CbcGcSymptomDebug {
    public enum Support { FULL, PENDING }

    public static Support status(String id,int level) {
        if(level<1 || level>5) return Support.PENDING;
        return switch(id) {
            case "nausea","appetite_loss","blindness","fever","cough","fatigue","headache","dizziness","chills",
                    "tinnitus","coordination_loss","photophobia","confusion","bleeding","paralysis",
                     "muscle_weakness","critical_exhaustion","neurological_syndrome","respiratory_distress","organ_failure",
                     "vomiting","convulsions","unconsciousness" -> Support.FULL;
            default -> Support.PENDING;
        };
    }

    public static boolean supports(String id,int level) {
        return status(id,level)!=Support.PENDING;
    }

    public static boolean apply(LivingEntity entity,String id,int level) {
        if(!supports(id,level) || !entity.isAlive() || entity.level().isClientSide) return false;
        return CbcGcSimpleSymptoms.debugApply(entity,id,level);
    }

    public static void handle(net.minecraft.world.entity.player.Player sender,CbcGcSymptomDebugPayload payload) {
        if(!(sender instanceof ServerPlayer player) || player.isSpectator() || !holdsTool(player)) return;
        if(payload.open()) {
            PacketDistributor.sendToPlayer(player,new CbcGcSymptomDebugOpenPayload());
            return;
        }
        if(payload.symptom().length()>64 || CbcGcSymptomModules.find(payload.symptom())==null
                || payload.level()<1 || payload.level()>5) return;
        boolean applied=apply(player,payload.symptom(),payload.level());
        if(!applied && payload.symptom().equals("bleeding") && supports("bleeding",payload.level())) {
            long ticks=Math.max(0,player.getPersistentData().getLong(CbcGcThinSkin.COOLDOWN)-player.level().getGameTime());
            player.displayClientMessage(Component.translatable("message.cbc_gc.symptom_debug.cooldown",(ticks+19)/20)
                    .withStyle(ChatFormatting.YELLOW),true);
            return;
        }
        var module=findModule(payload.symptom());
        Component name=module==null?Component.literal(payload.symptom()):Component.translatable(module.translationKey());
        String key=applied?"message.cbc_gc.symptom_debug.applied":supports(payload.symptom(),payload.level())
                ?"message.cbc_gc.symptom_debug.busy":"message.cbc_gc.symptom_debug.pending";
        player.displayClientMessage(Component.translatable(key,name,payload.level())
                .withStyle(applied?ChatFormatting.GREEN:ChatFormatting.YELLOW),true);
    }

    private static net.mcreator.cbcgc.bio.CbcGcPathogenModules.Module findModule(String id) {
        return CbcGcPathogenModules.MVP.stream().filter(module->module.id().equals(id)).findFirst().orElse(null);
    }
    private static boolean holdsTool(ServerPlayer player) {
        return player.getMainHandItem().is(CbcGcModItems.SYMPTOM_DEBUG.get())
                || player.getOffhandItem().is(CbcGcModItems.SYMPTOM_DEBUG.get());
    }
    private CbcGcSymptomDebug() { }
}
