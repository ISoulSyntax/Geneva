package net.mcreator.cbcgc;

import net.mcreator.cbcgc.client.CbcGcItemDecorators;
import net.mcreator.cbcgc.client.CbcGcGasAnalyzerClient;
import net.mcreator.cbcgc.compat.CbcGcCbcFluidShells;
import net.mcreator.cbcgc.compat.CbcGcScorchedGuns;
import net.mcreator.cbcgc.config.CbcGcConfig;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.create.CbcGcCreateClient;
import net.mcreator.cbcgc.create.CbcGcPartialModels;
import net.mcreator.cbcgc.create.CbcGcRecipeTypes;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.network.CbcGcNetwork;
import net.mcreator.cbcgc.particle.CbcGcParticleClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

@Mod(CbcGcMod.MODID)
public class CbcGcMod {

    public static final Logger LOGGER = LogManager.getLogger(CbcGcMod.class);
    public static final String MODID = "cbc_gc";

    private static final java.util.Map<net.minecraft.server.MinecraftServer,
            Collection<AbstractMap.SimpleEntry<Runnable,Integer>>> queues=new java.util.concurrent.ConcurrentHashMap<>();

    public CbcGcMod(IEventBus modEventBus, ModContainer modContainer) {
        NeoForge.EVENT_BUS.register(this);

        // Сила взрывов нитроглицерина и ацетонпероксида. Общий конфиг, а не серверный:
        // серверный живёт в world/serverconfig и перечитывается только вместе с миром,
        // а крутить мощность хочется один раз на установку.
        CbcGcConfig.register(modContainer);
        net.mcreator.cbcgc.config.CbcGcBioConfig.register(modContainer);
        net.mcreator.cbcgc.config.CbcGcFlameClientConfig.register(modContainer);
        net.mcreator.cbcgc.config.CbcGcFlamethrowerConfig.register(modContainer,modEventBus);
        // Сетевые пакеты отладки газа (регистрируются на обеих сторонах).
        CbcGcNetwork.register(modEventBus);

        // RegisterCapabilitiesEvent идёт по шине мода, а не по игровой.
        modEventBus.addListener(CbcGcBlockEntities::registerCapabilities);
        modEventBus.addListener(net.mcreator.cbcgc.item.CbcGcTestTubeItem::registerCapabilities);
        modEventBus.addListener(net.mcreator.cbcgc.item.CbcGcFilteredWaterBottleItem::registerCapabilities);
        modEventBus.addListener(net.mcreator.cbcgc.item.CbcGcFlamethrowerItem::registerCapabilities);

        // Жидкостные снаряды Create: Big Cannons. Именно common setup, а не конструктор мода:
        // интеграция ищет свои жидкости в реестре, а он наполняется позже конструктора.
        modEventBus.addListener(CbcGcMod::setupOptionalModCompat);

        // Регистрация подсистем мода через шину
        // Dependencies first: fluid types -> fluids -> liquid blocks -> bucket items.
        CbcGcModFluidTypes.REGISTRY.register(modEventBus);
        CbcGcModFluids.REGISTRY.register(modEventBus);
        CbcGcModBlocks.REGISTRY.register(modEventBus);
        CbcGcArmorMaterials.REGISTRY.register(modEventBus);
        CbcGcModItems.REGISTRY.register(modEventBus);
        net.mcreator.cbcgc.init.CbcGcFoundationMaterials.register(modEventBus);
        CbcGcModDataComponents.REGISTRY.register(modEventBus);
        CbcGcModMenus.REGISTRY.register(modEventBus);

        CbcGcBlockEntities.REGISTRY.register(modEventBus);
        CbcGcRecipeTypes.SERIALIZER_REGISTRY.register(modEventBus);
        CbcGcRecipeTypes.TYPE_REGISTRY.register(CbcGcRecipeTypes.ALUMINUM_MIXING_ID,
                () -> CbcGcRecipeTypes.ALUMINUM_MIXING);
        CbcGcRecipeTypes.TYPE_REGISTRY.register("filtering",()->CbcGcRecipeTypes.FILTERING);
        CbcGcRecipeTypes.TYPE_REGISTRY.register(CbcGcRecipeTypes.CHLORINE_QUENCHING_ID,
                () -> CbcGcRecipeTypes.CHLORINE_QUENCHING);
        CbcGcRecipeTypes.TYPE_REGISTRY.register(modEventBus);

        // Свой тип обдува в публичном реестре Create (сам Create не патчится).
        // Регистрация через RegisterEvent: реестр замораживается до конструктора мода.
        modEventBus.addListener(net.mcreator.cbcgc.create.CbcGcChlorineQuenchingFanType::onRegister);
        modEventBus.addListener(net.mcreator.cbcgc.create.CbcGcUvArmPointType::onRegister);

        CbcGcModTabs.REGISTRY.register(modEventBus);
        modEventBus.addListener(CbcGcModTabs::hideLegacyPotions);
        CbcGcModFeatures.REGISTRY.register(modEventBus);
        CbcGcModMobEffects.REGISTRY.register(modEventBus);
        CbcGcModPotions.REGISTRY.register(modEventBus);
        CbcGcModParticles.REGISTRY.register(modEventBus);
        CbcGcModSounds.REGISTRY.register(modEventBus);

        // EntityRenderersEvent.RegisterRenderers идёт по шине мода и существует только на
        // клиенте. Подписка регистрируется вручную, а не через @EventBusSubscriber(bus = MOD):
        // в этой версии NeoForge атрибут bus объявлен на удаление, а вручную ещё и позволяет
        // не грузить класс с клиентскими рендерерами на выделенном сервере.
        if (FMLEnvironment.dist == Dist.CLIENT) {
            net.mcreator.cbcgc.client.CbcGcCasingClient.register(modEventBus);
            net.mcreator.cbcgc.config.CbcGcUiClientConfig.register(modContainer);
            net.mcreator.cbcgc.config.CbcGcFogClientConfig.register(modContainer);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcGasDebugClient::registerKeys);
            modEventBus.addListener(net.mcreator.cbcgc.particle.fog.CbcGcFogRenderType::shaders);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcUvLampRenderer::register);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcUvLampRenderer::models);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcUvSurfaceRenderType::shaders);
            // PartialModel у Flywheel печатается только если создан до ModelEvent.RegisterAdditional.
            // Единственное место, которое читает CbcGcPartialModels, - конструктор визуала, а тот
            // работает уже после пекания; без этого прогрева венчик и шестерёнка рисуются в мире
            // чёрно-розовой шахматкой, хотя в инвентаре выглядят нормально.
            CbcGcPartialModels.warmUp();
            modEventBus.addListener(CbcGcCreateClient::registerRenderers);
            modEventBus.addListener(CbcGcCreateClient::registerSevaTankLayer);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcThermometerClient::layers);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcCouchBody::layers);
            modEventBus.addListener(CbcGcParticleClient::registerParticles);
            // Полоска ресурса фильтра поверх противогаза (RegisterItemDecorationsEvent).
            modEventBus.addListener(CbcGcItemDecorators::register);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcTestTubeClient::registerColors);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcSyringeClient::colors);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcSyringeClient::setup);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcBioItemClient::setup);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcTestTubeClient::setup);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcTestTubeClient::reload);
            modEventBus.addListener(net.mcreator.cbcgc.client.CbcGcFlameItemClient::register);
        }
    }

    /**
     * Подключение к необязательным модам, для которых есть код.
     *
     * <p>Таких модов сейчас два: Create: Big Cannons, см.
     * {@link net.mcreator.cbcgc.compat.CbcGcCbcFluidShells}, и Scorched Guns, см.
     * {@link net.mcreator.cbcgc.compat.CbcGcScorchedGuns}.
     *
     * <p>Класс совместимости лежит в отдельном файле и упоминается здесь по имени, а не
     * вызывается напрямую: пока мод не установлен, этот класс вообще не грузится, и игра
     * запускается нормально. Проверка {@code isLoaded} нужна именно поэтому — и именно поэтому
     * вызов обёрнут в try/catch: если установлен несовместимый мод, наш должен дочитать
     * загрузку остальных модов, а не упасть на экране.
     *
     * <p>У каждого мода свой блок, а не общий: ранний выход при отсутствии первого
     * выключал бы и второй.
     *
     * <p>Работа уходит в {@code enqueueWork}, потому что common setup раздаётся параллельно, а
     * трогать реестры из параллельного потока нельзя.
     */
    private static void setupOptionalModCompat(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded(CbcGcCbcFluidShells.CBC_MODID)) {
                try {
                    CbcGcCbcFluidShells.register();
                } catch (RuntimeException | LinkageError e) {
                    LOGGER.error("Create: Big Cannons загружен, но интеграция с жидкостными снарядами не удалась", e);
                }
            }

            if (ModList.get().isLoaded(CbcGcScorchedGuns.SCGUNS_MODID)) {
                try {
                    CbcGcScorchedGuns.register();
                } catch (RuntimeException | LinkageError e) {
                    LOGGER.error("Scorched Guns загружен, но интеграция с выстрелами не удалась", e);
                }
            }
        });
    }

    /**
     * Откладывает выполнение задачи на указанное количество тиков сервера.
     */
    public static void queueServerWork(int tick, Runnable action) {
        if (tick <= 0) {
            action.run();
        } else {
            var server=net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if(server!=null && !server.isStopped())
                queues.computeIfAbsent(server,s->new ConcurrentLinkedQueue<>()).add(new AbstractMap.SimpleEntry<>(action,tick));
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        var workQueue=queues.get(event.getServer());
        if(workQueue==null || workQueue.isEmpty())return;
        List<AbstractMap.SimpleEntry<Runnable, Integer>> actions = new ArrayList<>();
        workQueue.forEach(work -> {
            work.setValue(work.getValue() - 1);
            if (work.getValue() <= 0) {
                actions.add(work);
            }
        });

        workQueue.removeAll(actions);
        actions.forEach(e -> e.getKey().run());
    }

    @SubscribeEvent
    public void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        queues.remove(event.getServer());
    }
}
