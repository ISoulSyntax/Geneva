package net.mcreator.cbcgc.init;

import java.util.*;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.block.CbcGcMaterialCropBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

/** Harmless mineral/agricultural supply chains. No medicines or active chemical agents. */
public final class CbcGcFoundationMaterials {
    public static final List<String> MINERALS=List.of("kaolin","gypsum","diatomite");
    public static final List<String> CROPS=List.of("flax","chamomile","aloe");
    public static final List<String> MATERIALS=List.of(
            "raw_kaolin","raw_gypsum","raw_diatomite","kaolin_powder","gypsum_powder","diatomite_powder",
            "ceramic_paste","unfired_lab_vessel","ceramic_lab_vessel","porous_ceramic_insert",
            "filter_medium","flax_stalk","chamomile_flowers","aloe_leaf","flax_fiber","linen_fabric",
            "filter_cloth","dried_chamomile","botanical_concentrate","gel_base",
            "filter_paper","gypsum_mold","laboratory_filter","dressing_blank","packaged_botanical_base");
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,CbcGcMod.MODID);
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(CbcGcMod.MODID);
    public static final Map<String,DeferredHolder<Block,? extends Block>> BLOCK_ENTRIES=new LinkedHashMap<>();
    public static final Map<String,DeferredItem<Item>> ITEM_ENTRIES=new LinkedHashMap<>();

    static {
        for(String mineral:MINERALS) {
            for(boolean deep:new boolean[]{false,true}) {
                String name=(deep?"deepslate_":"")+mineral+"_ore";
                var block=BLOCKS.register(name,()->new Block(BlockBehaviour.Properties.of()
                        .mapColor(deep?MapColor.DEEPSLATE:MapColor.STONE)
                        .sound(deep?SoundType.DEEPSLATE:SoundType.STONE)
                        .strength(deep?4.5F:3F,3F).requiresCorrectToolForDrops()));
                BLOCK_ENTRIES.put(name,block);
                ITEM_ENTRIES.put(name,ITEMS.register(name,()->new BlockItem(block.get(),new Item.Properties())));
            }
        }
        for(String crop:CROPS) {
            var block=BLOCKS.register(crop,()->new CbcGcMaterialCropBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT),
                    ()->item(crop+"_seeds"),crop.equals("aloe")));
            BLOCK_ENTRIES.put(crop,block);
            ITEM_ENTRIES.put(crop+"_seeds",ITEMS.register(crop+"_seeds",
                    ()->new ItemNameBlockItem(block.get(),new Item.Properties())));
        }
        for(String material:MATERIALS)
            ITEM_ENTRIES.put(material,ITEMS.register(material,()->material.equals("laboratory_filter")
                    ?new net.mcreator.cbcgc.item.CbcGcLaboratoryFilterItem():new Item(new Item.Properties())));
    }

    public static Item item(String name) { return ITEM_ENTRIES.get(name).get(); }
    public static Block block(String name) { return BLOCK_ENTRIES.get(name).get(); }
    public static void register(IEventBus bus) { BLOCKS.register(bus);ITEMS.register(bus); }
    private CbcGcFoundationMaterials() {}
}
