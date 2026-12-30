package com.minecraftcitiesnetwork.prettymap.api;

import net.kyori.adventure.key.Keyed;

import java.util.Map;

public interface MarkerLayer {
    void setName(String name);
    void setOrder(int order);
    void setShownAtFirst(boolean shown);
    void put(Keyed world, String id, Marker marker);
    void replaceAll(Keyed world, Map<String, Marker> markers);
    void remove(Keyed world, String id);
    void delete();
}
