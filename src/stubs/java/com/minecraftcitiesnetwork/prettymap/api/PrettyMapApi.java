package com.minecraftcitiesnetwork.prettymap.api;

import net.kyori.adventure.key.Keyed;
import org.bukkit.plugin.Plugin;

import java.util.Optional;

public interface PrettyMapApi {
    MarkerLayer layer(Plugin plugin, String id, String name);
    String addIcon(Plugin plugin, String name, byte[] pngBytes);
    Optional<Heights> heights(Keyed world, int x, int z);
}
