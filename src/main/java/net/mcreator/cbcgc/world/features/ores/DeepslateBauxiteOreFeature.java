package net.mcreator.cbcgc.world.features.ores;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

import java.util.Set;

public class DeepslateBauxiteOreFeature extends OreFeature {
    private final Set<ResourceKey<Level>> generateDimensions = Set.of(Level.OVERWORLD);

    public DeepslateBauxiteOreFeature() {
        super(OreConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<OreConfiguration> context) {
        WorldGenLevel world = context.level();
        if (!this.generateDimensions.contains(world.getLevel().dimension())) {
            return false;
        }
        return super.place(context);
    }
}