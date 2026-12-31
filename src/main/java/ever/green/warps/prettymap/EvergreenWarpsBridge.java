package ever.green.warps.prettymap;

import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;

/**
 * Cross-classloader bridge to EvergreenWarps so this PrettyMap module works
 * directly inside /plugins/PrettyMap/modules/ without modifying PrettyMap's paper-plugin.yml.
 */
final class EvergreenWarpsBridge {

    record WarpSnapshot(
            int id,
            String name,
            String ownerName,
            String world,
            double x,
            double y,
            double z,
            String description,
            String categoryId,
            String categoryDisplay,
            int visits,
            int monthlyVisits,
            double avgRating,
            int ratingCount,
            int favouriteCount,
            long createdAt,
            boolean locked,
            boolean whitelistEnabled,
            boolean hiddenOnMap,
            boolean hasPassword,
            boolean sponsorActive,
            int sponsorSlot,
            String sponsorMessage
    ) {}

    private final Plugin hostPlugin;
    private final Logger logger;

    private Object apiObject;
    private Method getAllWarpsMethod;

    // Cached PlayerWarp getters
    private Class<?> warpClass;
    private Method mId, mName, mOwnerName, mWorld, mX, mY, mZ, mDesc, mCategory;
    private Method mVisits, mMonthlyVisits, mAvgRating, mRatingCount, mFavCount, mCreatedAt;
    private Method mLocked, mWhitelist, mHiddenOnMap, mHasPassword, mSponsorActive, mSponsorSlot, mSponsorMsg;
    private Method mCatId, mCatDisplay;

    private Listener dynamicEventListener;

    EvergreenWarpsBridge(Plugin hostPlugin, Logger logger) {
        this.hostPlugin = hostPlugin;
        this.logger = logger;
    }

    void invalidate() {
        apiObject = null;
        getAllWarpsMethod = null;
        warpClass = null;
        unregisterWarpEvents();
    }

    boolean resolveApi() {
        if (apiObject != null && getAllWarpsMethod != null) return true;
        Plugin ew = Bukkit.getPluginManager().getPlugin("EvergreenWarps");
        if (ew == null || !ew.isEnabled()) return false;
        try {
            Method getManager = ew.getClass().getMethod("getWarpManager");
            Object mgr = getManager.invoke(ew);
            if (mgr == null) return false;
            Method getAll = mgr.getClass().getMethod("getAllWarps");
            this.apiObject = mgr;
            this.getAllWarpsMethod = getAll;
            return true;
        } catch (Throwable t) {
            logger.warning("[EvergreenWarpsAddon] Failed to bind EvergreenWarps API: " + t.getMessage());
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    void registerWarpEvents(Runnable onChange) {
        unregisterWarpEvents();
        Plugin ew = Bukkit.getPluginManager().getPlugin("EvergreenWarps");
        if (ew == null || !ew.isEnabled()) return;

        ClassLoader cl = ew.getClass().getClassLoader();
        Listener markerListener = new Listener() {};
        boolean registeredAny = false;

        for (String eventClassName : List.of(
                "ever.green.warps.api.events.EvergreenWarpCreateEvent",
                "ever.green.warps.api.events.EvergreenWarpRemoveEvent",
                "ever.green.warps.api.events.EvergreenWarpUpdateEvent")) {
            try {
                Class<?> raw = Class.forName(eventClassName, false, cl);
                if (Event.class.isAssignableFrom(raw)) {
                    Class<? extends Event> eventClass = (Class<? extends Event>) raw;
                    Bukkit.getPluginManager().registerEvent(
                            eventClass,
                            markerListener,
                            EventPriority.MONITOR,
                            (l, e) -> onChange.run(),
                            hostPlugin,
                            true
                    );
                    registeredAny = true;
                }
            } catch (Throwable ignored) {}
        }

        if (registeredAny) {
            dynamicEventListener = markerListener;
        }
    }

    void unregisterWarpEvents() {
        if (dynamicEventListener != null) {
            HandlerList.unregisterAll(dynamicEventListener);
            dynamicEventListener = null;
        }
    }

    List<WarpSnapshot> readAllWarps() {
        if (!resolveApi()) return List.of();
        try {
            Object res = getAllWarpsMethod.invoke(apiObject);
            if (!(res instanceof Collection<?> col)) return List.of();

            List<WarpSnapshot> out = new ArrayList<>(col.size());
            for (Object item : col) {
                if (item == null) continue;
                ensureWarpMethods(item.getClass());
                Object catObj = mCategory.invoke(item);
                String catId = catObj != null ? String.valueOf(mCatId.invoke(catObj)) : "others";
                String catDisplay = catObj != null ? String.valueOf(mCatDisplay.invoke(catObj)) : "Other Warps";

                out.add(new WarpSnapshot(
                        (int) mId.invoke(item),
                        (String) mName.invoke(item),
                        (String) mOwnerName.invoke(item),
                        (String) mWorld.invoke(item),
                        (double) mX.invoke(item),
                        (double) mY.invoke(item),
                        (double) mZ.invoke(item),
                        (String) mDesc.invoke(item),
                        catId,
                        catDisplay,
                        (int) mVisits.invoke(item),
                        mMonthlyVisits != null ? (int) mMonthlyVisits.invoke(item) : 0,
                        (double) mAvgRating.invoke(item),
                        (int) mRatingCount.invoke(item),
                        (int) mFavCount.invoke(item),
                        (long) mCreatedAt.invoke(item),
                        (boolean) mLocked.invoke(item),
                        (boolean) mWhitelist.invoke(item),
                        mHiddenOnMap != null && (boolean) mHiddenOnMap.invoke(item),
                        (boolean) mHasPassword.invoke(item),
                        (boolean) mSponsorActive.invoke(item),
                        (int) mSponsorSlot.invoke(item),
                        (String) mSponsorMsg.invoke(item)
                ));
            }
            return out;
        } catch (Throwable t) {
            // EvergreenWarps may have reloaded — drop cached handle and retry next tick
            apiObject = null;
            getAllWarpsMethod = null;
            warpClass = null;
            return List.of();
        }
    }

    private void ensureWarpMethods(Class<?> cls) throws NoSuchMethodException {
        if (warpClass == cls) return;
        warpClass = cls;
        mId = cls.getMethod("getId");
        mName = cls.getMethod("getName");
        mOwnerName = cls.getMethod("getOwnerName");
        mWorld = cls.getMethod("getWorld");
        mX = cls.getMethod("getX");
        mY = cls.getMethod("getY");
        mZ = cls.getMethod("getZ");
        mDesc = cls.getMethod("getDescription");
        mCategory = cls.getMethod("getCategory");
        mVisits = cls.getMethod("getVisits");
        try {
            mMonthlyVisits = cls.getMethod("getMonthlyVisits");
        } catch (NoSuchMethodException e) {
            mMonthlyVisits = null;
        }
        mAvgRating = cls.getMethod("getAverageRating");
        mRatingCount = cls.getMethod("getRatingCount");
        mFavCount = cls.getMethod("getFavouriteCount");
        mCreatedAt = cls.getMethod("getCreatedAt");
        mLocked = cls.getMethod("isLocked");
        mWhitelist = cls.getMethod("isWhitelistEnabled");
        try {
            mHiddenOnMap = cls.getMethod("isHiddenOnMap");
        } catch (NoSuchMethodException e) {
            mHiddenOnMap = null;
        }
        mHasPassword = cls.getMethod("hasPassword");
        mSponsorActive = cls.getMethod("isSponsorActive");
        mSponsorSlot = cls.getMethod("getSponsorSlot");
        mSponsorMsg = cls.getMethod("getSponsorMessage");

        Class<?> catCls = mCategory.getReturnType();
        mCatId = catCls.getMethod("getId");
        mCatDisplay = catCls.getMethod("getDisplayName");
    }
}
