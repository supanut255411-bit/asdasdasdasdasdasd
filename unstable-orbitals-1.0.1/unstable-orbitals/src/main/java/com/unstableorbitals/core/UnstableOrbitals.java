package com.unstableorbitals.core;

import com.unstableorbitals.command.OscCommand;
import com.unstableorbitals.config.OrbitalConfig;
import com.unstableorbitals.rod.BobberTracker;
import com.unstableorbitals.rod.RodUseHandler;
import com.unstableorbitals.scheduler.Scheduler;
import com.unstableorbitals.strike.ChunkLoader;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Unstable Orbitals: server-side orbital strike cannons (special fishing rods) for vanilla clients. */
public class UnstableOrbitals implements ModInitializer {
    private static final int BOBBER_SWEEP_INTERVAL = 200;

    @Override
    public void onInitialize() {
        for (String line : OrbitalConfig.reload()) {
            Log.info("[config] {}", line);
        }

        Scheduler.init();
        RodUseHandler.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> OscCommand.register(dispatcher));

        ServerLifecycleEvents.SERVER_STARTED.register(ChunkLoader::recover);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            ChunkLoader.releaseAll(server);
            BobberTracker.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % BOBBER_SWEEP_INTERVAL == 0) {
                BobberTracker.sweep(server);
            }
        });
        // Jobs that need their owner online (wolves, wither cannon, thorns...) stop when the owner leaves.
        // Bobbers are deliberately NOT removed: they belong to the rod, not to the player.
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                Scheduler.cancelOwnedBy(handler.getPlayer().getUUID()));

        Log.info("Unstable Orbitals {} loaded: use /osc (needs permission level {})",
                FabricLoader.getInstance().getModContainer(Log.MOD_ID).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?"),
                OrbitalConfig.get().commandPermissionLevel);
    }
}
