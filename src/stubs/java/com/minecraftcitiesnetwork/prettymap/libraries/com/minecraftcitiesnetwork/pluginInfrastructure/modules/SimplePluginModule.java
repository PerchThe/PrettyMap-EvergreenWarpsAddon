package com.minecraftcitiesnetwork.prettymap.libraries.com.minecraftcitiesnetwork.pluginInfrastructure.modules;

import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.nio.file.Path;

public abstract class SimplePluginModule<T extends Plugin> implements PluginModule<T> {
    protected T plugin() { return null; }
    @Override public void initialize(T plugin, Path dataFolder) {}
    @Override public void shutdown(T plugin) {}
    protected Path dataFolder() { return null; }
    protected void registerListener(Listener listener) {}
    protected void unregisterListeners(Listener listener) {}
    protected void unregisterListeners() {}
}
