package net.undeadriders;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.undeadriders.config.UndeadRidersConfig;
import net.undeadriders.command.PopulationCommands;
import net.undeadriders.spawn.UndeadHorsemanSpawner;
import net.undeadriders.util.ModrinthUpdateChecker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.Commands.hasPermission;

/**
 * Undead Riders — Fabric Mod
 *
 * Adds naturally spawning undead horsemen to the overworld surface.
 *
 * <ul>
 *   <li>Zombie Horseman  — ZombieHorse + Zombie. All biomes except Desert.</li>
 *   <li>Husk Horseman    — ZombieHorse + Husk.   Desert only.</li>
 *   <li>Frostbite Horseman - ZombieHorse + Frostbite. Cold land biomes only.</li>
 *   <li>Skeleton Horseman— SkeletonHorse + Skeleton. All biomes except Desert/Swamp/Frozen.</li>
 *   <li>Parched Horseman — SkeletonHorse + Parched. Desert only.</li>
 *   <li>Bogged Horseman  — SkeletonHorse + Bogged.  Swamp biomes only.</li>
 *   <li>Stray Horseman   — SkeletonHorse + Stray.   Frozen biomes only.</li>
 * </ul>
 *
 * Config: config/undeadriders.json
 * Commands: /undeadriders reload | info  (requires gamemaster permission)
 */
public class UndeadRiders implements ModInitializer {

    public static final String MOD_ID = "undeadriders";
    public static final String OPEN_PARTIES_AND_CLAIMS_MOD_ID = "openpartiesandclaims";
    public static final String ZOGLIN_RIDER_TAG = MOD_ID + ".zoglin_rider";
    public static final String TRAP_HORSE_TAG = MOD_ID + ".vanilla_trap_horse";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    /** Globally accessible config instance. Reloaded via /undeadriders reload. */
    public static volatile UndeadRidersConfig CONFIG;

    public static UndeadRidersConfig loadConfigForEditing() {
        return UndeadRidersConfig.load();
    }

    public static void applyEditedConfig(UndeadRidersConfig config) {
        config.validateForEditing();
        config.save();
        CONFIG = config;
    }

    public static String getCurrentVersion() {
        return FabricLoader.getInstance()
            .getModContainer(MOD_ID)
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    }

    @Override
    public void onInitialize() {
        CONFIG = UndeadRidersConfig.load();

        // Spawn logic
        ServerTickEvents.END_LEVEL_TICK.register(UndeadHorsemanSpawner::onWorldTick);
        ServerLifecycleEvents.SERVER_STARTED.register(server -> ModrinthUpdateChecker.checkOnceAsync());

        // Commands
        PopulationCommands.registerLifecycle();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            dispatcher.register(
                literal("undeadriders")
                    .requires(hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
                    .then(PopulationCommands.countCommand())
                    .then(PopulationCommands.highlightCommand())
                    .then(literal("reload")
                        .executes(ctx -> {
                            CONFIG = UndeadRidersConfig.load();
                            ctx.getSource().sendSuccess(
                                () -> Component.literal("[UndeadRiders] Config reloaded."),
                                true
                            );
                            LOGGER.info("[UndeadRiders] Config reloaded via command.");
                            return 1;
                        })
                    )
                    .then(literal("info")
                        .executes(ctx -> {
                            var src = ctx.getSource();
                            var cfg = CONFIG;
                            var level = src.getLevel();
                            long players = level.getPlayers(player -> !player.isSpectator() && player.isAlive()).size();
                            long cap = players * cfg.maxHorsemenPerPlayer;

                            src.sendSuccess(() -> Component.literal(
                                "§6=== Undead Riders Info ===\n" +
                                "§eZombie Horseman  §r" + status(cfg.zombieHorsemanEnabled)   + " §7rate=" + cfg.zombieHorsemanSpawnRate   + "\n" +
                                "§eHusk Horseman    §r" + status(cfg.huskHorsemanEnabled)     + " §7rate=" + cfg.huskHorsemanSpawnRate     + "\n" +
                                "§eFrostbite Horseman§r" + status(cfg.frostbiteHorsemanEnabled) + " §7rate=" + cfg.frostbiteHorsemanSpawnRate + "\n" +
                                "§eSkeleton Horseman§r" + status(cfg.skeletonHorsemanEnabled) + " §7rate=" + cfg.skeletonHorsemanSpawnRate + "\n" +
                                "§eParched Horseman §r" + status(cfg.parchedHorsemanEnabled)  + " §7rate=" + cfg.parchedHorsemanSpawnRate  + "\n" +
                                "§eBogged Horseman  §r" + status(cfg.boggedHorsemanEnabled)   + " §7rate=" + cfg.boggedHorsemanSpawnRate   + "\n" +
                                "§eStray Horseman   §r" + status(cfg.strayHorsemanEnabled)    + " §7rate=" + cfg.strayHorsemanSpawnRate    + "\n" +
                                "§eZombified Piglin Rider §r" + status(cfg.zombifiedPiglinRiderEnabled) + " §7rate=" + cfg.zombifiedPiglinRiderSpawnRate + "\n" +
                                "§eNether Skeleton Horseman§r" + status(cfg.netherSkeletonHorsemanEnabled) + " §7rate=" + cfg.netherSkeletonHorsemanSpawnRate + "\n" +
                                "§7Attempts/player: §f" + cfg.spawnAttemptsPerPlayer +
                                " §7| Interval: §f" + cfg.spawnCheckIntervalTicks + " ticks\n" +
                                "§7Cap: §f" + cap + " §7per type (" + players + " player(s) × " + cfg.maxHorsemenPerPlayer + ")"
                            ), false);
                            return 1;
                        })
                    )
            )
        );

        LOGGER.info("[UndeadRiders] Mod initialized. Version: {}", getCurrentVersion());
    }

    private static String status(boolean enabled) {
        return enabled ? "§a[ON] " : "§c[OFF]";
    }
}
