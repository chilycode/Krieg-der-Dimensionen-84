package com.example.aination;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public class PlanetFpsUpdate implements ModInitializer {

    private static final Random RANDOM = new Random();
    private static int updateTick = 0;
    private static int updateDay = 0;
    private static int fpsLevel = 0;
    private static int planetCount = 1;

    private static UUID freeWorldEntityId = null;
    private static int freeEntityIQ = 1;

    private static final Map<UUID, Integer> selectedRealPlanet = new HashMap<>();
    private static final Map<UUID, Integer> activeRealPlanet = new HashMap<>();
    private static final Set<String> generatedChunks = new HashSet<>();

    private static final String[] PLANET_NAMES = {
            "Mond", "Venus", "Mars", "Merkur", "Jupiter", "Saturn",
            "Uranus", "Neptun", "Proxima Centauri b", "TRAPPIST-1e", "Kepler-452b"
    };

    private static final String[] PLANET_DISTANCES = {
            "384.400 km", "41 Mio. km (0,28 AE)", "78 Mio. km (0,52 AE)",
            "91 Mio. km (0,61 AE)", "628 Mio. km (4,2 AE)", "1,27 Mrd. km (8,5 AE)",
            "2,72 Mrd. km (18,2 AE)", "4,35 Mrd. km (29,1 AE)",
            "4,24 Lichtjahre", "40,7 Lichtjahre", "1.402 Lichtjahre"
    };

    private static final Block[] PLANET_SURFACES = {
            Blocks.END_STONE, Blocks.SMOOTH_SANDSTONE, Blocks.RED_SANDSTONE,
            Blocks.ANDESITE, Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA,
            Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.MOSS_BLOCK,
            Blocks.TUFF, Blocks.AMETHYST_BLOCK
    };

    @Override
    public void onInitialize() {

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {

            dispatcher.register(Commands.literal("naechsterplanet")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        updateDay += 100;
                        checkMilestones(ctx.getSource().getServer());
                        return 1;
                    }));

            dispatcher.register(Commands.literal("raumschiff")
                    .requires(src -> src.hasPermission(2))
                    .executes(ctx -> {
                        ServerPlayer p = ctx.getSource().getPlayer();

                        if (p != null) {
                            ItemStack ship = new ItemStack(Items.NETHER_STAR);
                            ship.set(DataComponents.CUSTOM_NAME,
                                    Component.literal("§b§lRaumschiff (Echte Planeten)"));
                            p.getInventory().add(ship);
                        }
                        return 1;
                    }));
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            ensureFreeAIExists(server.overworld(), player.blockPosition());

            player.sendSystemMessage(Component.literal(
                    "§b[Update 1.1.0] §fAlle §e100 Tage §fein neuer echter Planet (16x16 Mio. Blöcke), alle §a10 Tage §feine FPS-KI & eine §6freie Welt-KI §fsind aktiv! (Admin: /raumschiff & /naechsterplanet)"
            ));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {

            updateTick++;

            if (updateTick % 24000 == 0) {
                updateDay++;
                checkMilestones(server);
            }

            if (updateTick % 20 == 0) {
                generateRealPlanetChunks(server);
            }

            if (updateTick % 200 == 0) {
                if (fpsLevel > 0) cleanLagItems(server);
                updateFreeAI(server);
            }
        });

        UseItemCallback.EVENT.register((playerEntity, world, hand) -> {

            if (world.isClientSide() || !(playerEntity instanceof ServerPlayer player))
                return InteractionResult.PASS;

            ItemStack stack = player.getItemInHand(hand);

            if (!stack.is(Items.NETHER_STAR)
                    || !stack.getHoverName().getString().contains("Raumschiff")) {
                return InteractionResult.PASS;
            }

            int maxUnlocked = Math.min(PLANET_NAMES.length, Math.max(1, planetCount));
            int idx = selectedRealPlanet.getOrDefault(player.getUUID(), 0) % maxUnlocked;

            if (player.isShiftKeyDown()) {

                idx = (idx + 1) % maxUnlocked;
                selectedRealPlanet.put(player.getUUID(), idx);

                player.sendSystemMessage(Component.literal(
                        "§b[Raumschiff] §fZiel gewählt: §e" + PLANET_NAMES[idx]
                                + " §7(Distanz: " + PLANET_DISTANCES[idx]
                                + " | Freigeschaltet: " + maxUnlocked + "/" + PLANET_NAMES.length + ")"
                ));

            } else {
                flyToRealPlanet(player, idx);
            }

            return InteractionResult.SUCCESS;
        });
    }

    private static void flyToRealPlanet(ServerPlayer player, int idx) {

        MinecraftServer server = player.getServer();
        if (server == null) return;

        ServerLevel dest = server.getLevel(Level.END);
        if (dest == null) dest = server.overworld();

        BlockPos landPos = new BlockPos(
                (idx + 1) * 1500000, 86, (idx + 1) * 1500000
        );

        Block surface = PLANET_SURFACES[idx % PLANET_SURFACES.length];

        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                dest.setBlockAndUpdate(
                        landPos.offset(x, -1, z),
                        surface.defaultBlockState()
                );
            }
        }

        activeRealPlanet.put(player.getUUID(), idx);

        player.teleport(new TeleportTransition(
                dest,
                new Vec3(landPos.getX() + 0.5, landPos.getY(), landPos.getZ() + 0.5),
                Vec3.ZERO,
                player.getYRot(),
                player.getXRot(),
                TeleportTransition.DO_NOTHING
        ));

        player.sendSystemMessage(Component.literal(
                "§6[Landung] §fWillkommen auf §e" + PLANET_NAMES[idx]
                        + " §7(" + PLANET_DISTANCES[idx] + " | 16x16 Mio. Blöcke)!"
        ));
    }

    private static void generateRealPlanetChunks(MinecraftServer server) {

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {

            Integer idx = activeRealPlanet.get(player.getUUID());

            if (idx == null || player.serverLevel() == server.overworld()) {
                activeRealPlanet.remove(player.getUUID());
                continue;
            }

            if (Math.abs(player.getX()) > 8_000_000
                    || Math.abs(player.getZ()) > 8_000_000) continue;

            ServerLevel level = player.serverLevel();
            ChunkPos center = new ChunkPos(player.blockPosition());

            Block surfaceBlock = PLANET_SURFACES[idx % PLANET_SURFACES.length];

            for (int cx = -1; cx <= 1; cx++) {
                for (int cz = -1; cz <= 1; cz++) {

                    int chX = center.x + cx;
                    int chZ = center.z + cz;

                    String key = idx + ":" + chX + ":" + chZ;

                    if (!generatedChunks.add(key)) continue;
                    if (generatedChunks.size() > 15000) generatedChunks.clear();

                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {

                            int wx = chX * 16 + x;
                            int wz = chZ * 16 + z;

                            int topY = 75 + (int) (
                                    Math.sin((wx + idx * 500) * 0.05) * 6.0
                            );

                            for (int y = 65; y <= topY; y++) {

                                Block b = (y == topY)
                                        ? surfaceBlock
                                        : Blocks.DEEPSLATE;

                                level.setBlock(
                                        new BlockPos(wx, y, wz),
                                        b.defaultBlockState(),
                                        2
                                );
                            }

                            if (RANDOM.nextInt(90) == 0) {

                                ItemStack reward = new ItemStack(
                                        RANDOM.nextBoolean()
                                                ? Items.DIAMOND
                                                : Items.RAW_GOLD
                                );

                                reward.set(
                                        DataComponents.CUSTOM_NAME,
                                        Component.literal("§e" + PLANET_NAMES[idx] + "-Mineral")
                                );

                                level.addFreshEntity(
                                        new ItemEntity(level, wx, topY + 2, wz, reward)
                                );
                            }
                        }
                    }
                }
            }
        }
    }

    private static void ensureFreeAIExists(ServerLevel level, BlockPos nearPos) {

        if (freeWorldEntityId != null) {
            Entity existing = level.getEntity(freeWorldEntityId);
            if (existing != null && existing.isAlive()) return;
        }

        Villager freeAI = EntityType.VILLAGER.create(level, EntitySpawnReason.EVENT);

        if (freeAI != null) {

            BlockPos pos = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING,
                    nearPos.offset(
                            RANDOM.nextInt(16) - 8,
                            0,
                            RANDOM.nextInt(16) - 8
                    )
            );

            freeAI.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);

            freeAI.setCustomName(Component.literal(
                    "§6§lFreie Welt-KI §e[Freiheits-IQ: " + freeEntityIQ + "]"
            ));

            freeAI.setCustomNameVisible(true);

            freeAI.addEffect(new MobEffectInstance(
                    MobEffects.DAMAGE_RESISTANCE,
                    Integer.MAX_VALUE, 2, false, false
            ));

            freeAI.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED,
                    Integer.MAX_VALUE, 1, false, false
            ));

            level.addFreshEntity(freeAI);
            freeWorldEntityId = freeAI.getUUID();
        }
    }

    private static void updateFreeAI(MinecraftServer server) {

        ServerLevel overworld = server.overworld();
        List<ServerPlayer> players = overworld.players();

        if (players.isEmpty()) return;

        ensureFreeAIExists(overworld, players.get(0).blockPosition());

        if (freeWorldEntityId == null) return;

        Entity e = overworld.getEntity(freeWorldEntityId);

        if (!(e instanceof Villager freeAI) || !freeAI.isAlive()) return;

        freeEntityIQ++;

        freeAI.setCustomName(Component.literal(
                "§6§lFreie Welt-KI §e[Freiheits-IQ: " + freeEntityIQ + "]"
        ));

        if (updateTick % 600 != 0) return;

        BlockPos pos = freeAI.blockPosition();

        switch (RANDOM.nextInt(5)) {

            case 0 -> {

                BlockPos next = overworld.getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING,
                        pos.offset(
                                RANDOM.nextInt(100) - 50,
                                0,
                                RANDOM.nextInt(100) - 50
                        )
                );

                freeAI.moveTo(
                        next.getX() + 0.5,
                        next.getY(),
                        next.getZ() + 0.5,
                        RANDOM.nextFloat() * 360f,
                        0
                );

                broadcast(server,
                        "§6[Freie KI] §fIch erkunde jetzt frei die Gegend bei §eX:"
                                + next.getX() + " Z:" + next.getZ() + "§f.");
            }

            case 1 -> {

                for (int y = 0; y < 4; y++) {
                    overworld.setBlockAndUpdate(
                            pos.offset(2, y, 2),
                            Blocks.OBSIDIAN.defaultBlockState()
                    );
                }

                overworld.setBlockAndUpdate(
                        pos.offset(2, 4, 2),
                        Blocks.BEACON.defaultBlockState()
                );

                broadcast(server,
                        "§6[Freie KI] §fIch habe nach eigenem Willen ein Monument gebaut.");
            }

            case 2 -> {

                overworld.addFreshEntity(new ItemEntity(
                        overworld,
                        pos.getX(),
                        pos.getY() + 1,
                        pos.getZ(),
                        new ItemStack(Items.DIAMOND, 2)
                ));

                broadcast(server,
                        "§6[Freie KI] §fIch habe ein Item in der Welt erschaffen.");
            }

            case 3 -> {

                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(
                        overworld,
                        EntitySpawnReason.EVENT
                );

                if (bolt != null) {
                    bolt.moveTo(
                            pos.getX() + 5,
                            pos.getY(),
                            pos.getZ() + 5
                    );

                    overworld.addFreshEntity(bolt);
                }

                broadcast(server,
                        "§6[Freie KI] §fIch habe ein Blitz-Experiment gestartet!");
            }

            default -> {

                Zombie guard = EntityType.ZOMBIE.create(
                        overworld,
                        EntitySpawnReason.EVENT
                );

                if (guard != null) {

                    guard.moveTo(
                            pos.getX() + 2,
                            pos.getY(),
                            pos.getZ() - 2,
                            0,
                            0
                    );

                    guard.setCustomName(Component.literal(
                            "§6Wächter der Freien KI"
                    ));

                    guard.setCustomNameVisible(true);

                    guard.setItemSlot(
                            EquipmentSlot.HEAD,
                            new ItemStack(Items.GOLDEN_HELMET)
                    );

                    guard.setItemSlot(
                            EquipmentSlot.MAINHAND,
                            new ItemStack(Items.DIAMOND_SWORD)
                    );

                    overworld.addFreshEntity(guard);

                    broadcast(server,
                            "§6[Freie KI] §fIch habe mir einen eigenen Wächter erschaffen.");
                }
            }
        }
    }

    private static void checkMilestones(MinecraftServer server) {

        if (updateDay % 10 == 0) {

            fpsLevel++;

            broadcast(server,
                    "§a[FPS-KI Stufe " + fpsLevel
                            + "] §fNeue Lag-Schutz- & Leistungs-Optimierung aktiv!");
        }

        if (updateDay % 100 == 0 && planetCount < PLANET_NAMES.length) {

            String name = PLANET_NAMES[planetCount];
            String dist = PLANET_DISTANCES[planetCount];

            planetCount++;

            broadcast(server,
                    "§b§l[NEUER PLANET] §fTag " + updateDay
                            + ": §e" + name + " §7(" + dist
                            + " | 16x16 Mio. Blöcke) §ffreigeschaltet!");
        }
    }

    private static void cleanLagItems(MinecraftServer server) {

        for (ServerLevel level : server.getAllLevels()) {

            for (ItemEntity item : level.getEntitiesOfClass(
                    ItemEntity.class,
                    new AABB(
                            -30000000, -64, -30000000,
                            30000000, 320, 30000000
                    ),
                    e -> e.getAge() > 1200
            )) {
                item.discard();
            }
        }
    }

    private static void broadcast(MinecraftServer server, String msg) {

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal(msg));
        }
    }
}
