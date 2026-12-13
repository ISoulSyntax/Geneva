package net.mcreator.cbcgc.network;

import net.mcreator.cbcgc.client.CbcGcGasDebugClient;
import net.mcreator.cbcgc.client.CbcGcGasAnalyzerClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Сетевые пакеты газа, экипировки и огнемёта.
 *
 * <p>Пакеты регистрируются на обеих сторонах (сервер должен уметь закодировать
 * clientbound-пакет), а обработчики выполняются каждая на своей стороне. Клиентский
 * обработчик вызывается только при {@link Dist#CLIENT}, поэтому выделенный сервер не
 * загружает клиентские классы.
 */
public final class CbcGcNetwork {

    private CbcGcNetwork() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(CbcGcNetwork::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(CbcGcFormulaPayload.TYPE,CbcGcFormulaPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(context.player().containerMenu instanceof net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu menu)
                        menu.start(context.player(),payload);
                }));
        registrar.playToClient(CbcGcOrganStatePayload.TYPE,CbcGcOrganStatePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcOrganClient.accept(payload);
                }));
        registrar.playToServer(CbcGcOrganDebugAction.TYPE,CbcGcOrganDebugAction.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->net.mcreator.cbcgc.bio.CbcGcOrganDebug.handle(context.player(),payload)));
        registrar.playToServer(CbcGcThermometerRemovePayload.TYPE,CbcGcThermometerRemovePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player
                            && player.isAlive() && !player.isSpectator() && player.isShiftKeyDown())
                        net.mcreator.cbcgc.diagnostic.CbcGcUnderarmThermometer.retrieve(player);
                }));
        registrar.playToClient(CbcGcThermometerWearPayload.TYPE,CbcGcThermometerWearPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcThermometerClient.accept(payload);
                }));
        registrar.playToServer(CbcGcExaminationActionPayload.TYPE,CbcGcExaminationActionPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        net.mcreator.cbcgc.diagnostic.CbcGcExaminations.action(player,payload);
                }));
        registrar.playToClient(CbcGcMedicalCardPayload.TYPE,CbcGcMedicalCardPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcMedicalCardScreen.open(payload);
                }));
        registrar.playToClient(CbcGcExaminationStatePayload.TYPE,CbcGcExaminationStatePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcExaminationScreen.accept(payload);
                }));
        registrar.playToServer(CbcGcWorkspaceActionPayload.TYPE,CbcGcWorkspaceActionPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    var player=context.player();
                    if(player.containerMenu instanceof net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu menu
                            && menu.containerId==payload.containerId())menu.workspaceAction(player,payload);
                }));
        registrar.playToClient(CbcGcWorkspaceSnapshotPayload.TYPE,CbcGcWorkspaceSnapshotPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcBioWorkbenchScreen.acceptWorkspace(payload);
                }));
        registrar.playToServer(CbcGcWorkbenchCreatePayload.TYPE,CbcGcWorkbenchCreatePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    var player=context.player();
                    if(player.containerMenu instanceof net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu menu
                            && menu.containerId==payload.containerId())menu.createShared(player);
                }));
        registrar.playToServer(CbcGcJournalDrawPayload.TYPE,CbcGcJournalDrawPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    var player=context.player();
                    if(player.containerMenu instanceof net.mcreator.cbcgc.menu.CbcGcLabJournalMenu menu
                            && menu.containerId==payload.containerId())menu.draw(player,payload);
                }));
        registrar.playToClient(CbcGcJournalDrawingPayload.TYPE,CbcGcJournalDrawingPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(FMLEnvironment.dist==Dist.CLIENT)net.mcreator.cbcgc.client.CbcGcLabJournalScreen.acceptDrawing(payload);
                }));
        registrar.playToServer(CbcGcJournalSheetPayload.TYPE,CbcGcJournalSheetPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    var player=context.player();
                    if(player.containerMenu instanceof net.mcreator.cbcgc.menu.CbcGcLabJournalMenu menu
                            && menu.containerId==payload.containerId()) menu.sheetAction(player,payload);
                }));
        registrar.playToClient(CbcGcJournalOpenPayload.TYPE,CbcGcJournalOpenPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcLabJournalScreen.accept(payload);
                }));
        registrar.playToServer(CbcGcJournalEditPayload.TYPE,CbcGcJournalEditPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->net.mcreator.cbcgc.item.CbcGcLabJournalItem.rename(context.player(),
                        payload.offhand()?net.minecraft.world.InteractionHand.OFF_HAND:net.minecraft.world.InteractionHand.MAIN_HAND,
                        payload.journalId(),payload.genome(),payload.name())));
        registrar.playToClient(CbcGcAnimatedSymptomPayload.TYPE,CbcGcAnimatedSymptomPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcAnimatedSymptomClient.accept(payload);
                }));
        registrar.playToClient(CbcGcBreathingStatePayload.TYPE,CbcGcBreathingStatePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcBreathingClient.accept(payload);
                }));
        registrar.playToServer(CbcGcBreathingInputPayload.TYPE,CbcGcBreathingInputPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        net.mcreator.cbcgc.bio.CbcGcBreathing.input(player,payload);
                }));
        registrar.playToClient(CbcGcBloodMarkPayload.TYPE,CbcGcBloodMarkPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcBloodMarks.accept(payload);
                }));
        registrar.playToClient(CbcGcSymptomActivePayload.TYPE,CbcGcSymptomActivePayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcSymptomClient.accept(payload);
                }));
        registrar.playToServer(CbcGcSymptomDebugPayload.TYPE,CbcGcSymptomDebugPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->net.mcreator.cbcgc.bio.CbcGcSymptomDebug.handle(context.player(),payload)));
        registrar.playToServer(CbcGcProgressionDebugRequest.TYPE,CbcGcProgressionDebugRequest.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->net.mcreator.cbcgc.bio.CbcGcProgressionDebug.refresh(context.player(),payload)));
        registrar.playToClient(CbcGcProgressionDebugSnapshot.TYPE,CbcGcProgressionDebugSnapshot.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcProgressionDebugScreen.accept(payload);
                }));
        registrar.playToClient(CbcGcSymptomDebugOpenPayload.TYPE,CbcGcSymptomDebugOpenPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcSymptomDebugScreen.accept(payload);
                }));
        registrar.playToClient(CbcGcVomitingLockPayload.TYPE,CbcGcVomitingLockPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcVomitingClient.accept(payload);
                }));
        registrar.playToClient(CbcGcSyringeSkillPayload.TYPE,CbcGcSyringeSkillPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcSyringeClient.skill(payload);
                }));
        registrar.playToClient(CbcGcFlameStandPayload.TYPE,CbcGcFlameStandPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcFlameClient.acceptStand(payload);
                }));
        registrar.playToServer(CbcGcFlameAimPayload.TYPE,CbcGcFlameAimPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow.accept(player,payload);
                }));
        registrar.playToClient(CbcGcFlameSettingsPayload.TYPE,CbcGcFlameSettingsPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcFlameClient.settings(payload);
                }));
        registrar.playToClient(CbcGcFlamePathPayload.TYPE,CbcGcFlamePathPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcFlameClient.acceptPath(payload);
                }));
        registrar.playToClient(CbcGcFlameJetPayload.TYPE,CbcGcFlameJetPayload.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()-> {
                    if(FMLEnvironment.dist==Dist.CLIENT) net.mcreator.cbcgc.client.CbcGcFlameClient.accept(payload);
                }));

        var overlay=registrar.versioned("2");
        overlay.playToServer(CbcGcOverlaySubscription.TYPE,CbcGcOverlaySubscription.STREAM_CODEC,(payload,context)->
                context.enqueueWork(()->{
                    if(context.player() instanceof net.minecraft.server.level.ServerPlayer player)
                        CbcGcGasDebugServer.subscribe(player,payload.generation());
                }));
        overlay.playToClient(
                CbcGcGasDebugPayload.TYPE,
                CbcGcGasDebugPayload.STREAM_CODEC,
                CbcGcNetwork::handleGasDebug);

        registrar.playToClient(
                CbcGcGasAnalyzerPayload.TYPE,
                CbcGcGasAnalyzerPayload.STREAM_CODEC,
                CbcGcNetwork::handleGasAnalyzer);

        registrar.playToClient(
                CbcGcBacktankAirPayload.TYPE,
                CbcGcBacktankAirPayload.STREAM_CODEC,
                CbcGcNetwork::handleBacktankAir);
    }

    private static void handleGasDebug(CbcGcGasDebugPayload payload,
                                       IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CbcGcGasDebugClient.accept(payload);
            }
        });
    }

    private static void handleGasAnalyzer(CbcGcGasAnalyzerPayload payload,
                                          IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                CbcGcGasAnalyzerClient.accept(payload);
            }
        });
    }

    private static void handleBacktankAir(CbcGcBacktankAirPayload payload,
                                          IPayloadContext context) {
        context.enqueueWork(() -> {
            if (FMLEnvironment.dist == Dist.CLIENT) {
                net.mcreator.cbcgc.client.CbcGcBacktankAirClient.accept(payload);
            }
        });
    }
}
