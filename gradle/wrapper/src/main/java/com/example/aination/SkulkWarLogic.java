package de.deinname.skulkwar;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SkulkWarMod implements ModInitializer {

    public static final String MOD_ID = "skulkwar";
    public static final Logger LOGGER =
            LoggerFactory.getLogger(MOD_ID);

    public static long worldTicks;
    public static long worldDays;

    @Override
    public void onInitialize() {
        LOGGER.info("Krieg der Dimensionen startet!");

        ModItems.register();
        ModBlocks.register();
        ModSystems.initialize();

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            worldTicks++;

            ModSystems.tick(server, worldTicks);

            if (worldTicks % 24000L == 0) {
                worldDays++;
                ModSystems.newDay(server, worldDays);
            }
        });

        ModCommands.register();
        LOGGER.info("Krieg der Dimensionen initialisiert.");
    }
}
package de.deinname.skulkwar;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {

    public static final Item SKULL_CARD = register("skull_card");
    public static final Item ROYAL_SUPER_STEW =
            register("royal_super_stew");
    public static final Item VENOM_MACHINE_GUN =
            register("venom_machine_gun");
    public static final Item SPACESHIP_CORE =
            register("spaceship_core");
    public static final Item ZOMBIE_MUTATION_DROP =
            register("zombie_mutation_drop");
    public static final Item REAL_WORLD_INVENTION =
            register("real_world_invention");
    public static final Item RANDOM_SPACE_ITEM =
            register("random_space_item");

    private static Item register(String name) {
        return Registry.register(
                Registries.ITEM,
                Identifier.of(SkulkWarMod.MOD_ID, name),
                new Item(new Item.Settings())
        );
    }

    public static void register() {
        SkulkWarMod.LOGGER.info("Items registriert.");
    }

    private ModItems() {}
}
package de.deinname.skulkwar;

import net.minecraft.block.Block;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModBlocks {

    public static final Block INDUSTRIAL_GENERATOR =
            register("industrial_generator");

    public static final Block ATOMIC_BOMB =
            register("atomic_bomb");

    public static final Block SPACE_FACTORY =
            register("space_factory");

    public static final Block AI_BLOCK =
            register("ai_block");

    public static final Block PLANET_BLOCK =
            register("planet_block");

    private static Block register(String name) {
        return Registry.register(
                Registries.BLOCK,
                Identifier.of(SkulkWarMod.MOD_ID, name),
                new Block(
                        AbstractBlock.Settings.create()
                                .mapColor(MapColor.STONE_GRAY)
                                .strength(3.0f)
                )
        );
    }

    public static void register() {
        SkulkWarMod.LOGGER.info("Blöcke registriert.");
    }

    private ModBlocks() {}
}
package de.deinname.skulkwar;

import java.util.concurrent.ThreadLocalRandom;

public final class SeasonSystem {

    public enum Season {
        SPRING, SUMMER, AUTUMN, WINTER
    }

    private static Season current = Season.SPRING;
    private static int daysRemaining = randomLength();

    private static int randomLength() {
        return ThreadLocalRandom.current().nextInt(20, 31);
    }

    public static void newDay() {
        daysRemaining--;

        if (daysRemaining <= 0) {
            current = Season.values()[
                    (current.ordinal() + 1) % Season.values().length
            ];
            daysRemaining = randomLength();
        }
    }

    public static Season currentSeason() {
        return current;
    }

    public static int temperatureCelsius() {
        return switch (current) {
            case SPRING -> 18;
            case SUMMER -> 34;
            case AUTUMN -> 10;
            case WINTER -> -10;
        };
    }

    private SeasonSystem() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class CompanionAI {

    public record Memory(
            long day,
            String subject,
            String information
    ) {}

    private static final Map<UUID, Integer> IQ = new HashMap<>();

    private static final Map<UUID, Deque<Memory>> MEMORIES =
            new HashMap<>();

    private static final int MAX_MEMORIES = 200;

    public static void create(UUID player) {
        IQ.putIfAbsent(player, 100);
        MEMORIES.computeIfAbsent(
                player,
                ignored -> new ArrayDeque<>()
        );
    }

    public static void learn(
            UUID player,
            long day,
            String subject,
            String information
    ) {
        create(player);

        Deque<Memory> memories = MEMORIES.get(player);

        memories.addLast(
                new Memory(day, subject, information)
        );

        while (memories.size() > MAX_MEMORIES) {
            memories.removeFirst();
        }

        IQ.compute(
                player,
                (id, value) ->
                        Math.min(10000, value + 1)
        );
    }

    public static int iq(UUID player) {
        create(player);
        return IQ.get(player);
    }

    public static List<Memory> memories(UUID player) {
        create(player);
        return List.copyOf(MEMORIES.get(player));
    }

    public static void resetAll() {
        IQ.clear();
        MEMORIES.clear();
    }

    private CompanionAI() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class BeeColonyAI {

    public static final class Colony {

        private int wood;
        private int food;
        private int population;

        public Colony(int population) {
            this.population = Math.max(1, population);
        }

        public int wood() {
            return wood;
        }

        public int food() {
            return food;
        }

        public int population() {
            return population;
        }

        public void collectWood(int amount) {
            wood = Math.addExact(
                    wood,
                    Math.max(0, amount)
            );
        }

        public void collectFood(int amount) {
            food = Math.addExact(
                    food,
                    Math.max(0, amount)
            );
        }

        public void addBee() {
            population++;
        }
    }

    private static final Map<UUID, Colony> COLONIES =
            new HashMap<>();

    public static Colony create(UUID hive, int bees) {
        return COLONIES.computeIfAbsent(
                hive,
                ignored -> new Colony(bees)
        );
    }

    public static void collectWood(UUID hive, int amount) {
        create(hive, 1).collectWood(amount);
    }

    public static void collectFood(UUID hive, int amount) {
        create(hive, 1).collectFood(amount);
    }

    public static Colony get(UUID hive) {
        return COLONIES.get(hive);
    }

    private BeeColonyAI() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class ZombieMutationSystem {

    public enum Mutation {
        TOUGHNESS,
        SWIFTNESS,
        NIGHT_VISION,
        RESISTANCE,
        TRACKING
    }

    private static final Map<UUID, Set<Mutation>> MUTATIONS =
            new HashMap<>();

    public static Mutation addRandomMutation(
            UUID zombie,
            Random random
    ) {
        Set<Mutation> current =
                MUTATIONS.computeIfAbsent(
                        zombie,
                        ignored -> EnumSet.noneOf(Mutation.class)
                );

        List<Mutation> available =
                new ArrayList<>(EnumSet.allOf(Mutation.class));

        available.removeAll(current);

        if (available.isEmpty()) {
            return null;
        }

        Mutation selected =
                available.get(random.nextInt(available.size()));

        current.add(selected);
        return selected;
    }

    public static Set<Mutation> get(UUID zombie) {
        return Set.copyOf(
                MUTATIONS.getOrDefault(zombie, Set.of())
        );
    }

    private ZombieMutationSystem() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class NationSystem {

    public enum WorkerRole {
        MINER, LUMBERJACK, BUILDER, FARMER, GUARD
    }

    public static final class Nation {

        private final UUID id;
        private String name;
        private int population = 1;
        private int food = 10;
        private int resources = 10;

        private final Map<WorkerRole, Integer> workers =
                new EnumMap<>(WorkerRole.class);

        public Nation(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        public void rename(String name) {
            if (name != null && !name.isBlank()) {
                this.name = name.strip();
            }
        }

        public void addWorker(WorkerRole role) {
            workers.merge(role, 1, Integer::sum);
        }

        public void addFood(int amount) {
            food = Math.max(0, food + amount);
        }

        public void addResources(int amount) {
            resources = Math.max(0, resources + amount);
        }

        public UUID id() { return id; }
        public String name() { return name; }
        public int population() { return population; }
        public int food() { return food; }
        public int resources() { return resources; }
    }

    private static final Map<UUID, Nation> NATIONS =
            new HashMap<>();

    public static Nation create(UUID id, String name) {
        return NATIONS.computeIfAbsent(
                id,
                key -> new Nation(key, name)
        );
    }

    public static Nation get(UUID id) {
        return NATIONS.get(id);
    }

    public static Collection<Nation> all() {
        return List.copyOf(NATIONS.values());
    }

    private NationSystem() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class IndustrialAgeExpansion {

    public static final long INDUSTRIAL_AGE_DAY = 1000;
    public static final long RESEARCH_AGE_DAY = 1500;
    public static final long SPACE_AGE_DAY = 2000;

    private static boolean industrialAge;
    private static boolean researchStarted;
    private static boolean spaceAge;

    private static int generators;
    private static int radioactiveCenters;
    private static int spaceFactories;

    private static final Set<String> RESEARCH =
            new LinkedHashSet<>();

    public static void update(long day) {
        industrialAge |= day >= INDUSTRIAL_AGE_DAY;
        researchStarted |= day >= RESEARCH_AGE_DAY;
        spaceAge |= day >= SPACE_AGE_DAY;
    }

    public static void addGenerator() {
        generators++;
    }

    public static void addRadioactiveCenter() {
        radioactiveCenters++;
    }

    public static void addSpaceFactory() {
        spaceFactories++;
    }

    public static boolean research(String name) {
        if (!researchStarted || name == null || name.isBlank()) {
            return false;
        }

        return RESEARCH.add(name.strip());
    }

    public static boolean industrialAge() {
        return industrialAge;
    }

    public static boolean researchStarted() {
        return researchStarted;
    }

    public static boolean spaceAge() {
        return spaceAge;
    }

    private IndustrialAgeExpansion() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class SpaceSystem {

    public static final List<String> PLANETS = List.of(
            "Merkur", "Venus", "Mond", "Mars",
            "Jupiter", "Saturn", "Uranus", "Neptun",
            "Proxima b", "TRAPPIST-1e", "Kepler-452b"
    );

    public static final int HELPFUL_BLOCKS = 2000;
    public static final int HARMFUL_BLOCKS = 1000;
    public static final int ADDITIONAL_BLOCKS = 2000;
    public static final int VEHICLES = 2000;
    public static final int OTHER_ITEMS = 2000;

    public static final class Spaceship {

        private final UUID id;
        private final String name;

        private boolean cockpit;
        private boolean engine;
        private boolean core;

        public Spaceship(UUID id, String name) {
            this.id = id;
            this.name = name;
        }

        public void installCockpit() {
            cockpit = true;
        }

        public void installEngine() {
            engine = true;
        }

        public void installCore() {
            core = true;
        }

        public boolean readyToFly() {
            return cockpit && engine && core;
        }

        public UUID id() { return id; }
        public String name() { return name; }
    }

    private static final Map<UUID, Spaceship> SHIPS =
            new HashMap<>();

    public static Spaceship createShip(UUID id, String name) {
        return SHIPS.computeIfAbsent(
                id,
                key -> new Spaceship(key, name)
        );
    }

    public static Spaceship getShip(UUID id) {
        return SHIPS.get(id);
    }

    private SpaceSystem() {}
}
package de.deinname.skulkwar;

import java.util.*;

public final class UniverseSystem {

    public static final long FIRST_DAY = 1000;
    public static final long LAST_DAY = 5000;

    public record PlanetGeneration(
            String planet,
            long day,
            int helpfulBlocks,
            int harmfulBlocks,
            int additionalBlocks,
            int vehicles,
            int otherItems
    ) {}

    private static final Map<String, PlanetGeneration> GENERATED =
            new LinkedHashMap<>();

    public static void update(long day) {
        if (day < FIRST_DAY || day > LAST_DAY || day % 100 != 0) {
            return;
        }

        for (String planet : SpaceSystem.PLANETS) {
            GENERATED.putIfAbsent(
                    planet,
                    new PlanetGeneration(
                            planet,
                            day,
                            SpaceSystem.HELPFUL_BLOCKS,
                            SpaceSystem.HARMFUL_BLOCKS,
                            SpaceSystem.ADDITIONAL_BLOCKS,
                            SpaceSystem.VEHICLES,
                            SpaceSystem.OTHER_ITEMS
                    )
            );
        }
    }

    public static Collection<PlanetGeneration> all() {
        return List.copyOf(GENERATED.values());
    }

    private UniverseSystem() {}
}
package de.deinname.skulkwar;

import net.minecraft.server.MinecraftServer;

public final class ModSystems {

    private static boolean aiPaused;

    public static void initialize() {
        aiPaused = false;
    }

    public static void tick(
            MinecraftServer server,
            long ticks
    ) {
        if (aiPaused) {
            return;
        }

        if (ticks % 100 == 0) {
            // Regelmäßiger KI-Zyklus.
        }
    }

    public static void newDay(
            MinecraftServer server,
            long day
    ) {
        SeasonSystem.newDay();
        IndustrialAgeExpansion.update(day);
        UniverseSystem.update(day);
    }

    public static void pauseAI() {
        aiPaused = true;
    }

    public static void resumeAI() {
        aiPaused = false;
    }

    public static void resetAI() {
        CompanionAI.resetAll();
        aiPaused = false;
    }

    private ModSystems() {}
}
