package net.mcreator.kriegderdimensionen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(
        modid = IndustrialAgeExpansion.MOD_ID,
        bus = EventBusSubscriber.Bus.MOD
)
public class IndustrialAgeExpansion {

    public static final String MOD_ID = "kriegderdimensionen";

    private static final Random RANDOM = new Random();

    private static int tickCounter = 0;
    private static int industrialWorldDay = 0;
    private static boolean industrialAgeCutscenePlayed = false;

    private static final int[] GENERATOR_RECIPE_SLOTS = new int[4];

    private static final Set<String> ACTIVE_GENERATORS = new HashSet<>();
    private static final List<String> SPACE_FACTORIES = new ArrayList<>();
    private static final List<BlockPos> RADIOACTIVE_CENTERS = new ArrayList<>();
    private static final List<String> UNLOCKED_INVENTIONS = new ArrayList<>();

    private static long researchPoints = 0;
    private static long researchGoal = 100;
    private static int researchBarsFilled = 0;

    private static final ServerBossEvent RESEARCH_BAR =
            new ServerBossEvent(
                    Component.literal("§6Industrielle Forschung: 0 / 100 (Stufe 0)"),
                    BossEvent.BossBarColor.YELLOW,
                    BossEvent.BossBarOverlay.PROGRESS
            );

    public static Block INDUSTRIAL_GENERATOR_BLOCK;
    public static Block ATOMIC_BOMB_BLOCK;
    public static Block SPACE_FACTORY_BLOCK;

    public static Item REAL_WORLD_INVENTION_ITEM;
    public static Item ZOMBIE_MUTATION_DROP;
    public static Item RANDOM_SPACE_ITEM;

    public static RecipeSerializer<UniversalCraftingRecipe> UNIVERSAL_CRAFTING_SERIALIZER;

    public IndustrialAgeExpansion() {
    }

    @SubscribeEvent
    public static void registerContent(RegisterEvent event) {

        if (event.getRegistryKey().equals(Registries.BLOCK)) {
            event.register(Registries.BLOCK, helper -> {
                INDUSTRIAL_GENERATOR_BLOCK =
                        registerBlock(helper, "industrial_generator", 4.0F);

                ATOMIC_BOMB_BLOCK =
                        registerBlock(helper, "atomic_bomb", 3.0F);

                SPACE_FACTORY_BLOCK =
                        registerBlock(helper, "space_factory", 5.0F);
            });
        }

        if (event.getRegistryKey().equals(Registries.ITEM)) {
            event.register(Registries.ITEM, helper -> {
                registerBlockItem(
                        helper,
                        "industrial_generator",
                        INDUSTRIAL_GENERATOR_BLOCK
                );

                registerBlockItem(
                        helper,
                        "atomic_bomb",
                        ATOMIC_BOMB_BLOCK
                );

                registerBlockItem(
                        helper,
                        "space_factory",
                        SPACE_FACTORY_BLOCK
                );

                REAL_WORLD_INVENTION_ITEM =
                        registerItem(helper, "real_world_invention");

                ZOMBIE_MUTATION_DROP =
                        registerItem(helper, "zombie_mutation_drop");

                RANDOM_SPACE_ITEM =
                        registerItem(helper, "random_space_item");
            });
        }

        if (event.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
            event.register(Registries.RECIPE_SERIALIZER, helper -> {
                ResourceLocation id =
                        ResourceLocation.fromNamespaceAndPath(
                                MOD_ID,
                                "universal_crafting"
                        );

                UNIVERSAL_CRAFTING_SERIALIZER =
                        new SimpleCraftingRecipeSerializer<>(
                                UniversalCraftingRecipe::new
                        );

                helper.register(
                        ResourceKey.create(Registries.RECIPE_SERIALIZER, id),
                        UNIVERSAL_CRAFTING_SERIALIZER
                );
            });
        }

        initializeGeneratorRecipeSlots();
    }

    private static void initializeGeneratorRecipeSlots() {
        Random fixedSeed = new Random(5000999L);

        List<Integer> slots = new ArrayList<>(
                Arrays.asList(0, 1, 2, 3, 4, 5, 6, 7, 8)
        );

        Collections.shuffle(slots, fixedSeed);

        for (int i = 0; i < 4; i++) {
            GENERATOR_RECIPE_SLOTS[i] = slots.get(i);
        }
    }

    private static Block registerBlock(
            RegisterEvent.RegisterHelper<Block> helper,
            String name,
            float strength
    ) {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(MOD_ID, name);

        ResourceKey<Block> key =
                ResourceKey.create(Registries.BLOCK, id);

        Block block = new Block(
                BlockBehaviour.Properties.of()
                        .setId(key)
                        .strength(strength)
        );

        helper.register(key, block);
        return block;
    }

    private static void registerBlockItem(
            RegisterEvent.RegisterHelper<Item> helper,
            String name,
            Block block
    ) {
        if (block == null) {
            return;
        }

        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(MOD_ID, name);

        ResourceKey<Item> key =
                ResourceKey.create(Registries.ITEM, id);

        helper.register(
                key,
                new BlockItem(
                        block,
                        new Item.Properties().setId(key)
                )
        );
    }

    private static Item registerItem(
            RegisterEvent.RegisterHelper<Item> helper,
            String name
    ) {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(MOD_ID, name);

        ResourceKey<Item> key =
                ResourceKey.create(Registries.ITEM, id);

        Item item = new Item(
                new Item.Properties().setId(key)
        );

        helper.register(key, item);
        return item;
    }

    public static class UniversalCraftingRecipe extends CustomRecipe {

        public UniversalCraftingRecipe(CraftingBookCategory category) {
            super(category);
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            return !assemble(input, level.registryAccess()).isEmpty();
        }

        @Override
        public ItemStack assemble(
                CraftingInput input,
                HolderLookup.Provider registries
        ) {
            int nonEmpty = 0;

            int ironBlocks = 0;
            int goldBlocks = 0;
            int diamondBlocks = 0;
            int netheriteBlocks = 0;

            int copper = 0;
            int iron = 0;
            int redstone = 0;
            int glass = 0;
            int lapis = 0;
            int coal = 0;

            int tnt = 0;
            int netherStar = 0;
            int copperBlock = 0;
            int redstoneBlock = 0;

            int zombieDrops = 0;
            int spaceItems = 0;

            ItemStack lastSpecial = ItemStack.EMPTY;

            for (int i = 0; i < input.size(); i++) {
                ItemStack stack = input.getItem(i);

                if (stack.isEmpty()) {
                    continue;
                }

                nonEmpty++;

                if (stack.is(Items.IRON_BLOCK)) {
                    ironBlocks++;
                } else if (stack.is(Items.GOLD_BLOCK)) {
                    goldBlocks++;
                } else if (stack.is(Items.DIAMOND_BLOCK)) {
                    diamondBlocks++;
                } else if (stack.is(Items.NETHERITE_BLOCK)) {
                    netheriteBlocks++;
                } else if (stack.is(Items.COPPER_INGOT)) {
                    copper++;
                } else if (stack.is(Items.IRON_INGOT)) {
                    iron++;
                } else if (stack.is(Items.REDSTONE)) {
                    redstone++;
                } else if (stack.is(Items.GLASS)) {
                    glass++;
                } else if (stack.is(Items.LAPIS_LAZULI)) {
                    lapis++;
                } else if (stack.is(Items.COAL)) {
                    coal++;
                } else if (stack.is(Items.TNT)) {
                    tnt++;
                } else if (stack.is(Items.NETHER_STAR)) {
                    netherStar++;
                } else if (stack.is(Items.COPPER_BLOCK)) {
                    copperBlock++;
                } else if (stack.is(Items.REDSTONE_BLOCK)) {
                    redstoneBlock++;
                } else if (
                        ZOMBIE_MUTATION_DROP != null
                                && stack.is(ZOMBIE_MUTATION_DROP)
                ) {
                    zombieDrops++;
                    lastSpecial = stack;
                } else if (
                        RANDOM_SPACE_ITEM != null
                                && stack.is(RANDOM_SPACE_ITEM)
                ) {
                    spaceItems++;
                    lastSpecial = stack;
                }
            }

            if (
                    nonEmpty == 4
                            && ironBlocks == 1
                            && goldBlocks == 1
                            && diamondBlocks == 1
                            && netheriteBlocks == 1
                            && input.width() == 3
                            && input.height() == 3
            ) {
                if (
                        input.getItem(GENERATOR_RECIPE_SLOTS[0])
                                .is(Items.IRON_BLOCK)
                                && input.getItem(GENERATOR_RECIPE_SLOTS[1])
                                .is(Items.GOLD_BLOCK)
                                && input.getItem(GENERATOR_RECIPE_SLOTS[2])
                                .is(Items.DIAMOND_BLOCK)
                                && input.getItem(GENERATOR_RECIPE_SLOTS[3])
                                .is(Items.NETHERITE_BLOCK)
                ) {
                    return namedStack(
                            INDUSTRIAL_GENERATOR_BLOCK.asItem(),
                            "§6Industrie-Generator"
                    );
                }
            }

            if (
                    nonEmpty == 4
                            && iron == 2
                            && copper == 1
                            && coal == 1
            ) {
                return namedStack(
                        REAL_WORLD_INVENTION_ITEM,
                        "§eDampfmaschine"
                );
            }

            if (
                    nonEmpty == 4
                            && copper == 2
                            && iron == 1
                            && redstone == 1
            ) {
                return namedStack(
                        REAL_WORLD_INVENTION_ITEM,
                        "§bElektromotor"
                );
            }

            if (
                    nonEmpty == 4
                            && glass == 2
                            && lapis == 1
                            && redstone == 1
            ) {
                return namedStack(
                        REAL_WORLD_INVENTION_ITEM,
                        "§9Solarzelle"
                );
            }

            if (
                    researchBarsFilled >= 500
                            && nonEmpty == 9
                            && tnt == 4
                            && netherStar == 1
                            && copperBlock == 2
                            && redstoneBlock == 2
            ) {
                return namedStack(
                        ATOMIC_BOMB_BLOCK.asItem(),
                        "§4§lAtombombe"
                );
            }

            if (
                    researchBarsFilled >= 1000
                            && nonEmpty == 9
                            && ironBlocks == 4
                            && diamondBlocks == 4
                            && netherStar == 1
            ) {
                return namedStack(
                        SPACE_FACTORY_BLOCK.asItem(),
                        "§d§lWeltraum-Fabrik"
                );
            }

            if (
                    zombieDrops > 0
                            && zombieDrops == nonEmpty
            ) {
                String origin =
                        lastSpecial.getHoverName().getString();

                Item gear = switch (zombieDrops) {
                    case 2 -> Items.NETHERITE_SWORD;
                    case 4 -> Items.NETHERITE_BOOTS;
                    case 5 -> Items.NETHERITE_HELMET;
                    case 7 -> Items.NETHERITE_LEGGINGS;
                    case 8 -> Items.NETHERITE_CHESTPLATE;
                    default -> null;
                };

                if (gear != null) {
                    return namedStack(
                            gear,
                            "§4Mutierte Ausrüstung (" + origin + ")"
                    );
                }
            }

            if (
                    spaceItems > 0
                            && spaceItems == nonEmpty
            ) {
                String origin =
                        lastSpecial.getHoverName().getString();

                Item gear = switch (spaceItems) {
                    case 2 -> Items.DIAMOND_SWORD;
                    case 4 -> Items.DIAMOND_BOOTS;
                    case 5 -> Items.DIAMOND_HELMET;
                    case 7 -> Items.DIAMOND_LEGGINGS;
                    case 8 -> Items.DIAMOND_CHESTPLATE;
                    default -> null;
                };

                if (gear != null) {
                    return namedStack(
                            gear,
                            "§bWeltraum-Ausrüstung (" + origin + ")"
                    );
                }
            }

            return ItemStack.EMPTY;
        }

        private static ItemStack namedStack(Item item, String name) {
            if (item == null) {
                return ItemStack.EMPTY;
            }

            ItemStack stack = new ItemStack(item);
            stack.set(
                    DataComponents.CUSTOM_NAME,
                    Component.literal(name)
            );

            return stack;
        }

        @Override
        public RecipeSerializer<? extends CustomRecipe> getSerializer() {
            return UNIVERSAL_CRAFTING_SERIALIZER;
        }
    }

    @EventBusSubscriber(
            modid = IndustrialAgeExpansion.MOD_ID,
            bus = EventBusSubscriber.Bus.GAME
    )
    public static class GameEvents {

        @SubscribeEvent
        public static void onPlayerJoin(
                PlayerEvent.PlayerLoggedInEvent event
        ) {
            if (
                    event.getEntity() instanceof ServerPlayer player
                            && industrialAgeCutscenePlayed
            ) {
                RESEARCH_BAR.addPlayer(player);
            }
        }

        @SubscribeEvent
        public static void onRegisterCommands(
                RegisterCommandsEvent event
        ) {
            event.getDispatcher().register(
                    Commands.literal("tag5000")
                            .requires(source -> source.hasPermission(2))
                            .executes(context -> {
                                industrialWorldDay = 5000;

                                triggerIndustrialAgeCutscene(
                                        context.getSource().getServer()
                                );

                                return 1;
                            })
            );
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            MinecraftServer server = event.getServer();

            tickCounter++;

            if (tickCounter % 24000 == 0) {
                industrialWorldDay++;

                if (
                        industrialWorldDay >= 5000
                                && !industrialAgeCutscenePlayed
                ) {
                    triggerIndustrialAgeCutscene(server);
                }
            }

            if (tickCounter % 20 == 0) {
                if (!ACTIVE_GENERATORS.isEmpty()) {
                    researchPoints += ACTIVE_GENERATORS.size();
                    updateResearchBossBar(server);
                }

                updateRadioactiveZones(server);
            }

            if (
                    tickCounter % 300 == 0
                            && researchBarsFilled >= 1000
            ) {
                generateRandomSpaceIndustryItem(server);
            }
        }

        @SubscribeEvent
        public static void onRightClickBlock(
                PlayerInteractEvent.RightClickBlock event
        ) {
            if (
                    event.getLevel().isClientSide()
                            || !(event.getEntity() instanceof ServerPlayer player)
            ) {
                return;
            }

            ServerLevel level = player.serverLevel();
            BlockPos pos = event.getPos();
            Block clickedBlock =
                    level.getBlockState(pos).getBlock();

            if (clickedBlock == INDUSTRIAL_GENERATOR_BLOCK) {
                String key =
                        level.dimension().location()
                                + ":" + pos.getX()
                                + ":" + pos.getY()
                                + ":" + pos.getZ();

                if (ACTIVE_GENERATORS.add(key)) {
                    RESEARCH_BAR.addPlayer(player);

                    player.sendSystemMessage(
                            Component.literal(
                                    "§a[Anlage aktiviert] §fAktive Generatoren: §e"
                                            + ACTIVE_GENERATORS.size()
                                            + " §7(+"
                                            + ACTIVE_GENERATORS.size()
                                            + " Punkte/Sekunde)"
                            )
                    );
                } else {
                    player.sendSystemMessage(
                            Component.literal(
                                    "§eDiese Anlage läuft bereits! Aktuell +"
                                            + ACTIVE_GENERATORS.size()
                                            + " Punkte/Sekunde."
                            )
                    );
                }

                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }

            if (clickedBlock == ATOMIC_BOMB_BLOCK) {
                level.removeBlock(pos, false);

                level.explode(
                        null,
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        18.0F,
                        Level.ExplosionInteraction.BLOCK
                );

                createRadioactiveBiome(level, pos);

                player.sendSystemMessage(
                        Component.literal(
                                "§4§l[ATOMSCHLAG] §cEin radioaktives Biom ist entstanden! "
                                        + "Mobs darin mutieren und werden extrem böse!"
                        )
                );

                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }

            if (clickedBlock == SPACE_FACTORY_BLOCK) {
                String factoryKey =
                        level.dimension().location()
                                + ":" + pos.toShortString();

                if (!SPACE_FACTORIES.contains(factoryKey)) {
                    SPACE_FACTORIES.add(factoryKey);

                    player.sendSystemMessage(
                            Component.literal(
                                    "§d[Weltraum-Fabrik] §fFabrik #"
                                            + SPACE_FACTORIES.size()
                                            + " produziert jetzt zufällige Weltraum-Items!"
                            )
                    );
                }

                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onBlockBreak(BlockEvent.BreakEvent event) {
            if (
                    event.getLevel() instanceof ServerLevel level
                            && event.getState().getBlock()
                            == INDUSTRIAL_GENERATOR_BLOCK
            ) {
                BlockPos pos = event.getPos();

                String key =
                        level.dimension().location()
                                + ":" + pos.getX()
                                + ":" + pos.getY()
                                + ":" + pos.getZ();

                ACTIVE_GENERATORS.remove(key);
            }
        }

        @SubscribeEvent
        public static void onZombieDeath(LivingDeathEvent event) {
            if (
                    event.getEntity() instanceof Zombie zombie
                            && zombie.level() instanceof ServerLevel level
                            && ZOMBIE_MUTATION_DROP != null
            ) {
                ItemStack drop =
                        new ItemStack(ZOMBIE_MUTATION_DROP);

                drop.set(
                        DataComponents.CUSTOM_NAME,
                        Component.literal(
                                "§4Zombie-Mutations-Panzerplatte"
                        )
                );

                level.addFreshEntity(
                        new ItemEntity(
                                level,
                                zombie.getX(),
                                zombie.getY(),
                                zombie.getZ(),
                                drop
                        )
                );
            }
        }
    }

    private static void triggerIndustrialAgeCutscene(
            MinecraftServer server
    ) {
        industrialAgeCutscenePlayed = true;

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            RESEARCH_BAR.addPlayer(player);

            player.connection.send(
                    new ClientboundSetTitlesAnimationPacket(
                            15,
                            100,
                            20
                    )
            );

            player.connection.send(
                    new ClientboundSetTitleTextPacket(
                            Component.literal("§6§lOH MEIN GOTT!")
                    )
            );

            player.connection.send(
                    new ClientboundSetSubtitleTextPacket(
                            Component.literal(
                                    "§e§lINDUSTRIELLES ZEITALTER"
                            )
                    )
            );

            ServerLevel level = player.serverLevel();

            BlockPos skyCenter =
                    player.blockPosition().offset(0, 42, 32);

            for (int x = -5; x <= 5; x++) {
                for (int y = -5; y <= 5; y++) {
                    for (int z = -5; z <= 5; z++) {

                        if (
                                Math.abs(x) == 5
                                        || Math.abs(y) == 5
                                        || Math.abs(z) == 5
                        ) {
                            Block block =
                                    (x + y + z) % 3 == 0
                                            ? Blocks.GRASS_BLOCK
                                            : Blocks.BLUE_CONCRETE;

                            level.setBlock(
                                    skyCenter.offset(x, y, z),
                                    block.defaultBlockState(),
                                    2
                            );
                        }
                    }
                }
            }

            player.sendSystemMessage(
                    Component.literal(
                            "§6[Industrielles Zeitalter] "
                                    + "§fRezept für den Industrie-Generator "
                                    + "(3x3 Werkbank-Plätze 1-9): "
                                    + "§fEisenblock=Platz "
                                    + (GENERATOR_RECIPE_SLOTS[0] + 1)
                                    + ", §eGoldblock=Platz "
                                    + (GENERATOR_RECIPE_SLOTS[1] + 1)
                                    + ", §bDiamantblock=Platz "
                                    + (GENERATOR_RECIPE_SLOTS[2] + 1)
                                    + ", §8Netheriteblock=Platz "
                                    + (GENERATOR_RECIPE_SLOTS[3] + 1)
                    )
            );
        }
    }

    private static void updateResearchBossBar(
            MinecraftServer server
    ) {
        String[] realInventions = {
                "Dampfmaschine (Rezept: 2 Eisen + 1 Kupfer + 1 Kohle)",
                "Elektromotor (Rezept: 2 Kupfer + 1 Eisen + 1 Redstone)",
                "Solarzelle (Rezept: 2 Glas + 1 Lapislazuli + 1 Redstone)",
                "Hochofen-Turbine",
                "Mikrochip",
                "Lithium-Batterie",
                "Teilchenbeschleuniger",
                "Fusionsreaktor",
                "Quantencomputer"
        };

        while (researchPoints >= researchGoal) {
            researchPoints -= researchGoal;
            researchBarsFilled++;

            if (researchGoal > Long.MAX_VALUE / 3) {
                researchGoal = Long.MAX_VALUE;
            } else {
                researchGoal *= 3;
            }

            String invention =
                    realInventions[
                            (researchBarsFilled - 1)
                                    % realInventions.length
                    ];

            UNLOCKED_INVENTIONS.add(invention);

            for (ServerPlayer player :
                    server.getPlayerList().getPlayers()) {

                player.sendSystemMessage(
                        Component.literal(
                                "§6[Forschung Stufe "
                                        + researchBarsFilled
                                        + "] §fNeue Erfindung freigeschaltet: §e"
                                        + invention
                        )
                );

                if (researchBarsFilled == 500) {
                    player.sendSystemMessage(
                            Component.literal(
                                    "§4§l[MEILENSTEIN 500] §cRezept für die ATOMBOMBE "
                                            + "freigeschaltet! "
                                            + "(4 TNT + 1 Netherstern + 2 Kupferblöcke "
                                            + "+ 2 Redstoneblöcke)"
                            )
                    );
                }

                if (researchBarsFilled == 1000) {
                    player.sendSystemMessage(
                            Component.literal(
                                    "§d§l[MEILENSTEIN 1000] §fWELTRAUM-FABRIKEN "
                                            + "& unendliche Zufalls-Item-KI aktiviert! "
                                            + "(4 Eisenblöcke + 4 Diamantblöcke "
                                            + "+ 1 Netherstern)"
                            )
                    );
                }
            }
        }

        float progress =
                Math.min(
                        1.0F,
                        (float) researchPoints
                                / (float) Math.max(1L, researchGoal)
                );

        RESEARCH_BAR.setProgress(progress);

        RESEARCH_BAR.setName(
                Component.literal(
                        "§6Forschung: "
                                + researchPoints
                                + " / "
                                + researchGoal
                                + " §7(Gefüllt: "
                                + researchBarsFilled
                                + "x | +"
                                + ACTIVE_GENERATORS.size()
                                + "/Sek.)"
                )
        );
    }

    private static void createRadioactiveBiome(
            ServerLevel level,
            BlockPos center
    ) {
        RADIOACTIVE_CENTERS.add(center.immutable());

        for (int x = -16; x <= 16; x++) {
            for (int z = -16; z <= 16; z++) {

                if (x * x + z * z <= 256) {
                    BlockPos surface =
                            level.getHeightmapPos(
                                    Heightmap.Types.MOTION_BLOCKING,
                                    center.offset(x, 0, z)
                            ).below();

                    if (!level.getBlockState(surface).isAir()) {
                        level.setBlock(
                                surface,
                                Blocks.MYCELIUM.defaultBlockState(),
                                2
                        );
                    }
                }
            }
        }
    }

    private static void updateRadioactiveZones(
            MinecraftServer server
    ) {
        for (ServerLevel level : server.getAllLevels()) {
            for (BlockPos center : RADIOACTIVE_CENTERS) {

                level.sendParticles(
                        ParticleTypes.SPORE_BLOSSOM_AIR,
                        center.getX(),
                        center.getY() + 2,
                        center.getZ(),
                        25,
                        10.0,
                        3.0,
                        10.0,
                        0.02
                );

                AABB zone =
                        new AABB(center).inflate(20.0);

                for (Mob mob :
                        level.getEntitiesOfClass(
                                Mob.class,
                                zone,
                                entity -> true
                        )) {

                    mob.addEffect(
                            new MobEffectInstance(
                                    MobEffects.GLOWING,
                                    60,
                                    0,
                                    false,
                                    false
                            )
                    );

                    mob.addEffect(
                            new MobEffectInstance(
                                    MobEffects.DAMAGE_BOOST,
                                    60,
                                    3,
                                    false,
                                    false
                            )
                    );

                    mob.addEffect(
                            new MobEffectInstance(
                                    MobEffects.MOVEMENT_SPEED,
                                    60,
                                    2,
                                    false,
                                    false
                            )
                    );

                    if (
                            mob.getCustomName() == null
                                    || !mob.getCustomName()
                                    .getString()
                                    .contains("Radioaktiv")
                    ) {
                        mob.setCustomName(
                                Component.literal(
                                        "§2§lRadioaktive Bestie"
                                )
                        );

                        mob.setCustomNameVisible(true);
                    }
                }
            }
        }
    }

    private static void generateRandomSpaceIndustryItem(
            MinecraftServer server
    ) {
        if (RANDOM_SPACE_ITEM == null) {
            return;
        }

        boolean useful = RANDOM.nextBoolean();

        String itemName =
                useful
                        ? "§aNützlicher Quanten-Verstärker #"
                                + RANDOM.nextInt(999)
                        : "§cUnnützlicher Weltraum-Schrott #"
                                + RANDOM.nextInt(999);

        ItemStack stack =
                new ItemStack(RANDOM_SPACE_ITEM);

        stack.set(
                DataComponents.CUSTOM_NAME,
                Component.literal(itemName)
        );

        for (ServerPlayer player :
                server.getPlayerList().getPlayers()) {

            player.getInventory().add(stack.copy());

            player.sendSystemMessage(
                    Component.literal(
                            "§d[Zufalls-KI] §fNeues Item generiert: "
                                    + itemName
                                    + " §7(Craftbar zu Rüstung/Waffe!)"
                    )
            );
        }
    }
}
