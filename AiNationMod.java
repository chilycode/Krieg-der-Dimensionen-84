package com.example.aination;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class AiNationMod implements ModInitializer {

    private static final List<String> AI_NOTES = new ArrayList<>();
    private static final Map<UUID, Integer> playerIQ = new HashMap<>();
    private static final Map<UUID, String> playerNations = new HashMap<>();
    private static int worldDay = 1;
    private static int tickCounter = 0;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;
            if (tickCounter >= 24000) {
                worldDay++;
                tickCounter = 0;
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {

            dispatcher.register(CommandManager.literal("nation")
                .then(CommandManager.argument("name", StringArgumentType.greedyString())
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayer();
                        if (player != null) {
                            String nationName = StringArgumentType.getString(context, "name");
                            setNation(player.getUuid(), nationName);
                            player.sendMessage(Text.literal("Deine Nation ist jetzt: " + nationName), false);
                        }
                        return 1;
                    })
                )
            );

            dispatcher.register(CommandManager.literal("ainote")
                .then(CommandManager.argument("note", StringArgumentType.greedyString())
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayer();
                        if (player != null) {
                            String note = StringArgumentType.getString(context, "note");
                            addAINote(note);
                            player.sendMessage(Text.literal("KI-Notiz gespeichert (" + AI_NOTES.size() + "/200)."), false);
                        }
                        return 1;
                    })
                )
            );

            dispatcher.register(CommandManager.literal("status")
                .executes(context -> {
                    ServerPlayerEntity player = context.getSource().getPlayer();
                    if (player != null) {
                        UUID uuid = player.getUuid();
                        String msg = String.format("Nation: %s | Minecraft-IQ: %d | Welttag: %d",
                                getNation(uuid), getMinecraftIQ(uuid), getWorldDay());
                        player.sendMessage(Text.literal(msg), false);
                    }
                    return 1;
                })
            );
        });
    }

    public static void addAINote(String note) {
        AI_NOTES.add(note);
        if (AI_NOTES.size() > 200) {
            AI_NOTES.remove(0);
        }
    }

    public static int getMinecraftIQ(UUID player) {
        return playerIQ.getOrDefault(player, 1);
    }

    public static void setNation(UUID player, String nation) {
        playerNations.put(player, nation);
    }

    public static String getNation(UUID player) {
        return playerNations.getOrDefault(player, "Keine Nation");
    }

    public static int getWorldDay() {
        return worldDay;
    }
}
