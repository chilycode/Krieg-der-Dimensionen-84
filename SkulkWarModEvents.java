package net.mcreator.kriegderdimensionen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(
    modid = SkulkWarLogic.MOD_ID,
    bus = EventBusSubscriber.Bus.MOD
)
public class SkulkWarModEvents {

    @SubscribeEvent
    public static void registerContent(RegisterEvent event) {

        event.register(Registries.BLOCK, helper -> {

            SkulkWarLogic.AI_GENERATED_BLOCKS.clear();

            for (int i = 1; i <= 4000; i++) {

                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    SkulkWarLogic.MOD_ID,
                    "ai_block_" + i
                );

                Block block = new SkulkWarLogic.AIDynamicBlock(
                    i,
                    BlockBehaviour.Properties.of().strength(2.0F)
                );

                helper.register(id, block);

                SkulkWarLogic.AI_GENERATED_BLOCKS.add(block);
            }

            SkulkWarLogic.PLANET_BLOCK_POOL.clear();

            for (int i = 1; i <= 1000; i++) {

                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    SkulkWarLogic.MOD_ID,
                    "planet_block_" + i
                );

                Block block = new Block(
                    BlockBehaviour.Properties.of().strength(2.5F)
                );

                helper.register(id, block);

                SkulkWarLogic.PLANET_BLOCK_POOL.add(block);
            }
        });

        event.register(Registries.ITEM, helper -> {

            SkulkWarLogic.SKULL_CARD = registerItem(
                helper,
                "skull_card"
            );

            SkulkWarLogic.SPACESHIP_CORE = registerItem(
                helper,
                "spaceship_core_item"
            );

            SkulkWarLogic.ROYAL_NECTAR_FLOWER = registerItem(
                helper,
                "royal_nectar_flower"
            );

            SkulkWarLogic.ROYAL_SUPER_STEW = registerItem(
                helper,
                "royal_super_stew"
            );

            for (
                int i = 0;
                i < SkulkWarLogic.AI_GENERATED_BLOCKS.size();
                i++
            ) {

                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    SkulkWarLogic.MOD_ID,
                    "ai_block_" + (i + 1)
                );

                helper.register(
                    id,
                    new BlockItem(
                        SkulkWarLogic.AI_GENERATED_BLOCKS.get(i),
                        new Item.Properties()
                    )
                );
            }

            for (
                int i = 0;
                i < SkulkWarLogic.PLANET_BLOCK_POOL.size();
                i++
            ) {

                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
                    SkulkWarLogic.MOD_ID,
                    "planet_block_" + (i + 1)
                );

                helper.register(
                    id,
                    new BlockItem(
                        SkulkWarLogic.PLANET_BLOCK_POOL.get(i),
                        new Item.Properties()
                    )
                );
            }

            SkulkWarLogic.PLANET_ITEM_POOL.clear();

            for (int i = 1; i <= 100; i++) {

                SkulkWarLogic.PLANET_ITEM_POOL.add(
                    registerItem(helper, "planet_item_" + i)
                );
            }
        });
    }

    private static Item registerItem(
        RegisterEvent.RegisterHelper<Item> helper,
        String name
    ) {

        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(
            SkulkWarLogic.MOD_ID,
            name
        );

        Item item = new Item(new Item.Properties());

        helper.register(id, item);

        return item;
    }

    @SubscribeEvent
    public static void init(FMLCommonSetupEvent event) {

        SkulkWarLogic.addAINote(
            "Krieg der Dimensionen gestartet. Hintergrund-KI bereit."
        );
    }
}
