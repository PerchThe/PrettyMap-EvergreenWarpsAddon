package com.minecraftcitiesnetwork.prettymap.libraries.com.minecraftcitiesnetwork.pluginInfrastructure.modules;

import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public interface PluginModule<T extends Plugin> {
    void initialize(T plugin, Path dataFolder);
    void shutdown(T plugin);
    default CompletableFuture<Void> reload(T plugin) {
        return CompletableFuture.completedFuture(null);
    }
}
