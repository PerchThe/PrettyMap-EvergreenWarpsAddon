package ever.green.warps.prettymap;

import com.minecraftcitiesnetwork.prettymap.PrettyMapPlugin;
import com.minecraftcitiesnetwork.prettymap.api.Marker;
import com.minecraftcitiesnetwork.prettymap.api.MarkerLayer;
import com.minecraftcitiesnetwork.prettymap.api.PrettyMapApi;
import com.minecraftcitiesnetwork.prettymap.libraries.com.minecraftcitiesnetwork.pluginInfrastructure.modules.SimplePluginModule;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.scheduler.BukkitTask;

import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * Native PrettyMap module add-on for EvergreenWarps.
 * Drops directly into /plugins/PrettyMap/modules/ and renders all public EvergreenWarps
 * with Evergreen green & gold sponsored icons and rich Markdown popups.
 */
public final class EvergreenWarpsModule extends SimplePluginModule<PrettyMapPlugin> implements Listener {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.systemDefault());
    private static final Pattern HEX_AMP = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern HEX_BRACE = Pattern.compile("\\{#([0-9a-fA-F]{6})}");
    private static final Pattern LEGACY_COLOR = Pattern.compile("(?i)[&\u00A7][0-9a-fk-or]");

    private PrettyMapPlugin prettyMap;
    private PrettyMapApi api;
    private MarkerLayer layer;
    private EvergreenWarpsBridge bridge;
    private BukkitTask refreshTask;
    private Path settingsFile;
    private final AtomicBoolean refreshQueued = new AtomicBoolean(false);

    private String warpIconId;
    private String sponsoredIconId;

    // Settings
    private String layerName = "Warps";
    private boolean shownAtFirst = true;
    private int layerOrder = 10;
    private boolean showOwners = true;
    private boolean showRestricted = false;
    private double iconSize = 1.0;
    private double farthestBlocks = 10000.0;
    private long refreshSeconds = 30L;
    private Set<String> hiddenWorlds = Set.of();
    private Set<String> hiddenCategories = Set.of();
    private int defaultColor = 0x48AB76;
    private int sponsoredColor = 0xFEC300;
    private Map<String, Integer> categoryColors = Map.of();

    @Override
    public void initialize(PrettyMapPlugin plugin, Path dataFolder) {
        super.initialize(plugin, dataFolder);
        this.prettyMap = plugin;
        this.settingsFile = resolveSettingsFile(plugin, dataFolder);

        loadSettings();

        this.api = Bukkit.getServicesManager().load(PrettyMapApi.class);
        if (this.api == null) {
            plugin.getLogger().warning("[EvergreenWarpsAddon] PrettyMapApi service is not registered yet; markers disabled.");
            return;
        }

        registerIcons();
        this.layer = api.layer(plugin, "evergreenwarps", layerName);
        applyLayerProperties();

        this.bridge = new EvergreenWarpsBridge(plugin, plugin.getLogger());
        registerListener(this);

        if (bridge.resolveApi()) {
            bridge.registerWarpEvents(this::scheduleImmediateRefresh);
        }

        startRefreshTask();
        scheduleImmediateRefresh();
        plugin.getLogger().info("[EvergreenWarpsAddon] Enabled PrettyMap warps layer '" + layerName + "'.");
    }

    @Override
    public CompletableFuture<Void> reload(PrettyMapPlugin plugin) {
        loadSettings();
        registerIcons();
        applyLayerProperties();
        if (bridge != null && bridge.resolveApi()) {
            bridge.registerWarpEvents(this::scheduleImmediateRefresh);
        }
        startRefreshTask();
        refreshNow();
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void shutdown(PrettyMapPlugin plugin) {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        if (bridge != null) {
            bridge.unregisterWarpEvents();
        }
        unregisterListeners();
        if (layer != null) {
            try {
                layer.delete();
            } catch (Throwable ignored) {}
            layer = null;
        }
        super.shutdown(plugin);
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if (event.getPlugin().getName().equalsIgnoreCase("EvergreenWarps") && bridge != null) {
            bridge.invalidate();
            if (bridge.resolveApi()) {
                bridge.registerWarpEvents(this::scheduleImmediateRefresh);
                scheduleImmediateRefresh();
            }
        }
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        if (event.getPlugin().getName().equalsIgnoreCase("EvergreenWarps") && bridge != null) {
            bridge.invalidate();
            scheduleImmediateRefresh();
        }
    }

    private Path resolveSettingsFile(PrettyMapPlugin plugin, Path dataFolder) {
        // Match PrettyMap's standard /plugins/PrettyMap/settings/modules/evergreenwarps.yml location
        Path settingsModulesDir = plugin.getDataFolder().toPath().resolve("settings").resolve("modules");
        try {
            Files.createDirectories(settingsModulesDir);
            return settingsModulesDir.resolve("evergreenwarps.yml");
        } catch (IOException e) {
            return dataFolder.resolve("evergreenwarps.yml");
        }
    }

    private void loadSettings() {
        try {
            if (!Files.exists(settingsFile)) {
                Files.createDirectories(settingsFile.getParent());
                try (InputStream in = getClass().getClassLoader().getResourceAsStream("config.yml")) {
                    if (in != null) {
                        Files.copy(in, settingsFile);
                    }
                }
            }
        } catch (IOException e) {
            prettyMap.getLogger().warning("[EvergreenWarpsAddon] Could not write default config: " + e.getMessage());
        }

        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(settingsFile.toFile());
        this.layerName = cfg.getString("name", "Warps");
        this.shownAtFirst = cfg.getBoolean("shown-at-first", true);
        this.layerOrder = cfg.getInt("order", 10);
        this.showOwners = cfg.getBoolean("owners", true);
        this.showRestricted = cfg.getBoolean("restricted", false);
        this.iconSize = Math.max(0.5, Math.min(3.0, cfg.getDouble("size", 1.0)));
        this.farthestBlocks = Math.max(100.0, cfg.getDouble("farthest", 10000.0));
        this.refreshSeconds = Math.max(5L, cfg.getLong("read-again-after", 30L));

        Set<String> hw = new HashSet<>();
        for (String w : cfg.getStringList("hide-worlds")) {
            if (w != null && !w.isBlank()) hw.add(w.trim().toLowerCase(Locale.ROOT));
        }
        this.hiddenWorlds = hw;

        Set<String> hc = new HashSet<>();
        for (String c : cfg.getStringList("hide-categories")) {
            if (c != null && !c.isBlank()) hc.add(c.trim().toLowerCase(Locale.ROOT));
        }
        this.hiddenCategories = hc;

        this.defaultColor = parseHexColor(cfg.getString("colors.default", "#48ab76"), 0x48AB76);
        this.sponsoredColor = parseHexColor(cfg.getString("colors.sponsored", "#FEC300"), 0xFEC300);

        Map<String, Integer> catCols = new HashMap<>();
        ConfigurationSection catSec = cfg.getConfigurationSection("colors.categories");
        if (catSec != null) {
            for (String key : catSec.getKeys(false)) {
                catCols.put(key.toLowerCase(Locale.ROOT), parseHexColor(catSec.getString(key), defaultColor));
            }
        }
        this.categoryColors = catCols;
    }

    private void registerIcons() {
        try {
            byte[] greenPin = PinIconGenerator.createWarpPin(new Color(0x48, 0xAB, 0x76), new Color(0x2B, 0x6E, 0x4A), false);
            byte[] goldPin = PinIconGenerator.createWarpPin(new Color(0xFE, 0xC3, 0x00), new Color(0xB8, 0x86, 0x00), true);
            this.warpIconId = api.addIcon(prettyMap, "ew-warp-hd", greenPin);
            this.sponsoredIconId = api.addIcon(prettyMap, "ew-sponsored-warp-hd", goldPin);
        } catch (Throwable t) {
            prettyMap.getLogger().warning("[EvergreenWarpsAddon] Failed to register pin icons: " + t.getMessage());
        }
    }

    private void applyLayerProperties() {
        if (layer == null) return;
        layer.setName(layerName);
        layer.setShownAtFirst(shownAtFirst);
        layer.setOrder(layerOrder);
    }

    private void startRefreshTask() {
        if (refreshTask != null) {
            refreshTask.cancel();
            refreshTask = null;
        }
        long ticks = refreshSeconds * 20L;
        refreshTask = Bukkit.getScheduler().runTaskTimer(prettyMap, this::refreshNow, ticks, ticks);
    }

    private void scheduleImmediateRefresh() {
        if (prettyMap == null || !prettyMap.isEnabled()) return;
        if (!refreshQueued.compareAndSet(false, true)) return;
        Bukkit.getScheduler().runTask(prettyMap, () -> {
            refreshQueued.set(false);
            refreshNow();
        });
    }

    private void refreshNow() {
        if (layer == null || bridge == null) return;
        List<EvergreenWarpsBridge.WarpSnapshot> warps = bridge.readAllWarps();

        Map<String, Map<String, Marker>> byWorld = new HashMap<>();
        for (World world : Bukkit.getWorlds()) {
            byWorld.put(world.getName().toLowerCase(Locale.ROOT), new HashMap<>());
        }

        for (EvergreenWarpsBridge.WarpSnapshot w : warps) {
            if (w.locked() || w.hiddenOnMap()) continue;
            if (!showRestricted && (w.hasPassword() || w.whitelistEnabled())) continue;

            String worldKey = w.world().toLowerCase(Locale.ROOT);
            if (hiddenWorlds.contains(worldKey)) continue;
            if (hiddenCategories.contains(w.categoryId().toLowerCase(Locale.ROOT))) continue;

            Map<String, Marker> worldMarkers = byWorld.get(worldKey);
            if (worldMarkers == null) continue;

            Marker marker = buildMarker(w);
            worldMarkers.put("ew_" + w.id(), marker);
        }

        for (World world : Bukkit.getWorlds()) {
            Map<String, Marker> markers = byWorld.getOrDefault(world.getName().toLowerCase(Locale.ROOT), Map.of());
            try {
                layer.replaceAll(world, markers);
            } catch (Throwable ignored) {}
        }
    }

    private Marker buildMarker(EvergreenWarpsBridge.WarpSnapshot w) {
        int color = w.sponsorActive()
                ? sponsoredColor
                : categoryColors.getOrDefault(w.categoryId().toLowerCase(Locale.ROOT), defaultColor);

        String icon = w.sponsorActive()
                ? (sponsoredIconId != null ? sponsoredIconId : warpIconId)
                : warpIconId;

        List<String> lines = new ArrayList<>();
        if (w.description() != null && !w.description().isBlank()) {
            String cleanDesc = stripColors(w.description());
            if (!cleanDesc.isEmpty()) lines.add(cleanDesc);
        }
        if (showOwners && w.ownerName() != null && !w.ownerName().isBlank()) {
            lines.add("**Owner:** " + w.ownerName());
        }
        lines.add("**Category:** " + w.categoryDisplay());
        if (w.ratingCount() > 0) {
            int filled = Math.max(1, Math.min(5, (int) Math.round(w.avgRating())));
            String stars = "★".repeat(filled) + "☆".repeat(5 - filled);
            lines.add(String.format(Locale.US, "**Rating:** %.1f %s (%d)", w.avgRating(), stars, w.ratingCount()));
        }
        if (w.monthlyVisits() > 0) {
            lines.add("**Monthly Visits:** " + String.format(Locale.US, "%,d", w.monthlyVisits()));
        }
        lines.add("**Visits:** " + String.format(Locale.US, "%,d", w.visits()));
        if (w.favouriteCount() > 0) {
            lines.add("**Favourite of:** " + w.favouriteCount());
        }
        if (w.createdAt() > 0) {
            lines.add("**Created:** " + DATE_FMT.format(Instant.ofEpochMilli(w.createdAt())));
        }
        if (w.sponsorActive()) {
            String spText = "Slot #" + w.sponsorSlot();
            if (w.sponsorMessage() != null && !w.sponsorMessage().isBlank()) {
                spText += " — " + stripColors(w.sponsorMessage());
            }
            lines.add("**Sponsored:** " + spText);
        }
        if (w.hasPassword() || w.whitelistEnabled()) {
            List<String> needs = new ArrayList<>();
            if (w.hasPassword()) needs.add("Password");
            if (w.whitelistEnabled()) needs.add("Whitelist");
            lines.add("**Needs:** " + String.join(", ", needs));
        }
        lines.add("**Go there:** /w " + w.name());

        Marker.Builder builder = Marker.point(w.x(), w.y(), w.z())
                .label(w.sponsorActive() ? "★ " + w.name() : w.name())
                .detail(String.join("\n", lines))
                .colour(color)
                .size(iconSize)
                .importance(w.sponsorActive() ? 10 : 0)
                .distance(0.0, farthestBlocks);

        if (icon != null && !icon.isBlank()) {
            builder.icon(icon);
        }
        return builder.build();
    }

    private static String stripColors(String raw) {
        if (raw == null) return "";
        String s = HEX_BRACE.matcher(raw).replaceAll("");
        s = HEX_AMP.matcher(s).replaceAll("");
        s = LEGACY_COLOR.matcher(s).replaceAll("");
        return s.trim();
    }

    private static int parseHexColor(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        String clean = raw.trim();
        if (clean.startsWith("#")) clean = clean.substring(1);
        try {
            return Integer.parseInt(clean, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
