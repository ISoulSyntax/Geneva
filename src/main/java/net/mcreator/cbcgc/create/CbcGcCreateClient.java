package net.mcreator.cbcgc.create;

import dev.engine_room.flywheel.api.visualization.VisualizerRegistry;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchRenderer;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Клиентская регистрация рендера.
 *
 * <p>Ни один рендерер Create переиспользовать нельзя: и венчик с шестерёнкой, и жидкость в чаше
 * у Create завязаны на его собственные модели и двухсегментные танки.
 *
 * <ul>
 *   <li>{@code AluminumBasinRenderer} - чаша. Жидкость не переопределяется: уровень, анимацию
 *       и разбивку на сектора {@code BasinRenderer} уже считает правильно, свой код там был
 *       лишним и ломал вид (см. javadoc самого класса).</li>
 *   <li>{@code AluminumMixerVisual} - Flywheel-визуал миксера: своя шестерёнка и свой венчик с
 *       двумя крупными сплошными лопастями вместо четырёх плоских quad-ов у Create.</li>
 *   <li>{@code AluminumMixerRenderer} - тот же миксер без Flywheel, с теми же моделями. Предикат
 *       {@code be -> false} в визуализаторе означает «не отключать ванильный рендер» и в точности
 *       повторяет то, что Create делает для своего миксера: {@code visual(MixerVisual::new)}
 *       разворачивается в {@code renderNormally = t -> true}, а затем в
 *       {@code skipVanillaRender = t -> !renderNormally.test(t)}.</li>
 * </ul>
 *
 * <p>Подписка ставится вручную из конструктора {@code CbcGcMod} под
 * {@code FMLEnvironment.dist == Dist.CLIENT}: класс тянет за собой клиентские рендереры, и на
 * выделенном сервере его грузить нельзя.
 */
public final class CbcGcCreateClient {

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CbcGcBlockEntities.FILTER_BASIN.get(),CbcGcFilterBasinRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.PHARMA.get(),CbcGcPharmaRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.BLOOD_ANALYZER.get(),CbcGcLabRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.MEDICAL_ANALYZER.get(),CbcGcLabRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.MOLECULAR_ANALYZER.get(),CbcGcLabRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.REFERENCE_STATION.get(),CbcGcLabRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.IMMUNE_STATION.get(),CbcGcLabRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.FLAME_STAND.get(),net.mcreator.cbcgc.client.CbcGcFlameStandRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.ALUMINUM_BASIN.get(), AluminumBasinRenderer::new);
        event.registerBlockEntityRenderer(CbcGcBlockEntities.ALUMINUM_MIXER.get(), AluminumMixerRenderer::new);
        // Баллон S.E.V.A.: Flywheel-визуал не нужен — у Create и баллон рисуется
        // обычным BlockEntityRenderer-ом, этот делает то же самое на наших типах.
        event.registerBlockEntityRenderer(CbcGcBlockEntities.SEVA_TANK.get(), CbcGcSevaTankRenderer::new);
        // Био-верстак: тело рисует block-модель, руки и манипулятор — BER.
        event.registerBlockEntityRenderer(CbcGcBlockEntities.BIO_WORKBENCH.get(),
                CbcGcBioWorkbenchRenderer::new);

        VisualizerRegistry.setVisualizer(CbcGcBlockEntities.ALUMINUM_MIXER.get(),
                new SimpleBlockEntityVisualizer<>(AluminumMixerVisual::new, be -> false));
    }

    /**
     * Баллон S.E.V.A. на спине и стекло визора: слои вешаются на уже созданные
     * рендереры игроков и монстров, поэтому {@code AddLayers}, а не
     * {@code RegisterRenderers}. Тот же приём, каким Create вешает свой
     * {@code BacktankArmorLayer}.
     */
    public static void registerSevaTankLayer(EntityRenderersEvent.AddLayers event) {
        net.mcreator.cbcgc.client.CbcGcSevaTankLayer.registerOnAll(
                Minecraft.getInstance().getEntityRenderDispatcher());
        net.mcreator.cbcgc.client.CbcGcSevaVisorLayer.registerOnAll(
                Minecraft.getInstance().getEntityRenderDispatcher());
    }

    private CbcGcCreateClient() {
    }
}
