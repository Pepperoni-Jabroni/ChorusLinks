package pepjebs.choruslinks;

import com.mojang.serialization.Codec;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.JanksonConfigSerializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.BinomialDistributionGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ints.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.UniformGenerator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistryV3;
import pepjebs.choruslinks.block.ChorusLinkBlock;
import pepjebs.choruslinks.block.ChorusLinkBlockEntity;
import pepjebs.choruslinks.block.ChorusLinkLocationsComponent;
import pepjebs.choruslinks.config.ChorusLinksConfig;
import pepjebs.choruslinks.item.GoldenChorusFruitItem;

public class ChorusLinksMod implements ModInitializer {

    public static final String MOD_ID = "chorus_links";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    public static ChorusLinksConfig CONFIG = null;

    public static BlockEntityType<ChorusLinkBlockEntity> CHORUS_LINK_ENTITY_TYPE;
    public static final ComponentKey<ChorusLinkLocationsComponent> LINK_LOCATIONS_KEY =
            ComponentRegistryV3.INSTANCE.getOrCreate(
                    id("link_locations"),
                    ChorusLinkLocationsComponent.class);

    public static final DataComponentType<String> GOLDEN_CHORUS_BIND_DIM_TAG = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            id(GoldenChorusFruitItem.GOLDEN_CHORUS_BIND_DIM_TAG),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );
    public static final DataComponentType<String> GOLDEN_CHORUS_BIND_POS_TAG = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            id(GoldenChorusFruitItem.GOLDEN_CHORUS_BIND_POS_TAG),
            DataComponentType.<String>builder().persistent(Codec.STRING).build()
    );

    // CreativeModeTabs keeps its keys private in 26.3
    private static final ResourceKey<CreativeModeTab> FOOD_AND_DRINKS_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("food_and_drinks"));
    private static final ResourceKey<CreativeModeTab> REDSTONE_TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("redstone_blocks"));

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        AutoConfig.register(ChorusLinksConfig.class, JanksonConfigSerializer::new);
        CONFIG = AutoConfig.getConfigHolder(ChorusLinksConfig.class).getConfig();

        ResourceKey<Item> gcfKey = ResourceKey.create(Registries.ITEM, id("golden_chorus_fruit"));
        Item gcf = Registry.register(
                BuiltInRegistries.ITEM,
                gcfKey,
                new GoldenChorusFruitItem(
                        new Item.Properties().setId(gcfKey).food(Foods.CHORUS_FRUIT).rarity(Rarity.RARE)));
        ResourceKey<Item> egcfKey = ResourceKey.create(Registries.ITEM, id("enchanted_golden_chorus_fruit"));
        Item egcf = Registry.register(
                BuiltInRegistries.ITEM,
                egcfKey,
                new GoldenChorusFruitItem(
                        new Item.Properties().setId(egcfKey).food(Foods.CHORUS_FRUIT).rarity(Rarity.EPIC).durability(9)));
        CreativeModeTabEvents.modifyOutputEvent(FOOD_AND_DRINKS_TAB).register(output -> {
            output.insertAfter(Items.CHORUS_FRUIT, gcf);
            output.insertAfter(gcf, egcf);
        });

        ResourceKey<Block> linkBlockKey = ResourceKey.create(Registries.BLOCK, id("chorus_link"));
        Block chorusLink = Registry.register(
                BuiltInRegistries.BLOCK,
                linkBlockKey,
                new ChorusLinkBlock(
                        BlockBehaviour.Properties.of()
                                .setId(linkBlockKey)
                                .destroyTime(3.5f)
                                .requiresCorrectToolForDrops()));
        CHORUS_LINK_ENTITY_TYPE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id("chorus_link_type"),
                FabricBlockEntityTypeBuilder.create(ChorusLinkBlockEntity::new, chorusLink).build());
        ResourceKey<Item> linkItemKey = ResourceKey.create(Registries.ITEM, id("chorus_link"));
        Item linkItem = Registry.register(
                BuiltInRegistries.ITEM,
                linkItemKey,
                new BlockItem(chorusLink, new Item.Properties().setId(linkItemKey)));
        CreativeModeTabEvents.modifyOutputEvent(REDSTONE_TAB).register(output -> output.accept(linkItem));

        if (CONFIG == null || CONFIG.enableEndCityGoldenChorusSpawn) {
            LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
                if (key.equals(BuiltInLootTables.END_CITY_TREASURE)) {
                    tableBuilder.withPool(
                            LootPool.lootPool()
                                    .add(LootItem.lootTableItem(gcf)
                                            .apply(SetItemCountFunction.setCount(uniform(1, 4))))
                                    .setRolls(binomial(3, .1f))
                    );
                    tableBuilder.withPool(
                            LootPool.lootPool()
                                    .add(LootItem.lootTableItem(egcf))
                                    .setRolls(binomial(3, .05f))
                    );
                }
            });
        }
    }

    // 26.3 number providers are split into int/float kinds and passed as Holders
    private static Holder<ContextIntProvider> uniform(int min, int max) {
        return Holder.direct(new UniformGenerator(Holder.direct(new ConstantValue(min)), Holder.direct(new ConstantValue(max))));
    }

    private static Holder<ContextIntProvider> binomial(int n, float p) {
        return Holder.direct(new BinomialDistributionGenerator(
                Holder.direct(new ConstantValue(n)),
                Holder.direct(new net.minecraft.world.level.storage.loot.providers.number.floats.ConstantValue(p))));
    }
}
