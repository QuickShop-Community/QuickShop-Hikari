package com.ghostchu.quickshop.compatibility;

import com.ghostchu.quickshop.api.QuickShopAPI;
import com.ghostchu.quickshop.api.event.QSConfigurationReloadEvent;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.obj.QUserImpl;
import com.ghostchu.quickshop.util.logging.container.ShopRemoveLog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class CompatibilityModule extends JavaPlugin implements Listener {

  private QuickShopAPI api;

  public QuickShopAPI getApi() {

    return api;
  }

  public List<Shop> getShops(
      @NotNull final String worldName,
      final int minX,
      final int minZ,
      final int maxX,
      final int maxZ) {

    final List<Shop> shopsList = new ArrayList<>();
    for (int x = minX >> 4; x <= maxX >> 4; x++) {
      for (int z = minZ >> 4; z <= maxZ >> 4; z++) {
        final Map<Location, Shop> shops = this.api.getShopManager().getShops(worldName, x, z);
        if (shops != null) {
          shopsList.addAll(shops.values());
        }
      }
    }
    final BoundingBox boundingBox =
        new BoundingBox(minX, Integer.MIN_VALUE, minZ, maxX, Integer.MAX_VALUE, maxZ);
    return shopsList.stream()
        .filter(s -> boundingBox.contains(s.bukkitLocation().toVector()))
        .toList();
  }

  public List<Shop> getShops(@NotNull final String worldName, final int chunkX, final int chunkZ) {

    final List<Shop> shopsList = new ArrayList<>();
    for (int x = chunkX; x <= chunkX; x++) {
      for (int z = chunkZ; z <= chunkZ; z++) {
        final Map<Location, Shop> shops = this.api.getShopManager().getShops(worldName, x, z);
        if (shops != null) {
          shopsList.addAll(shops.values());
        }
      }
    }
    return shopsList;
  }

  @Override
  public void onLoad() {

    try {
      saveDefaultConfig();
    } catch (final IllegalArgumentException ignored) {
    }
    this.api = QuickShopAPI.getInstance();
    getLogger().info("Loading up...");
  }

  @Override
  public void onDisable() {
    // Plugin shutdown logic
    HandlerList.unregisterAll((Plugin) this);
    getLogger().info("Unloading...");
  }

  @Override
  public void onEnable() {
    // Plugin startup logic
    try {
      saveDefaultConfig();
    } catch (final IllegalArgumentException ignored) {
    }
    this.api = QuickShopAPI.getInstance();
    Bukkit.getPluginManager().registerEvents(this, this);
    init();
    getLogger().info("Enabling...");
  }

  public abstract void init();

  @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
  public void onQuickShopReload(final QSConfigurationReloadEvent event) {

    reloadConfig();
    init();
    getLogger().info("Reloading configuration...");
  }

  public void recordDeletion(
      @Nullable QUser qUser, @NotNull final Shop shop, @NotNull final String reason) {

    if (qUser == null) {
      qUser = QUserImpl.createFullFilled(CommonUtil.getNilUniqueId(), "UNKNOWN", false);
    }
    this.api.logEvent(new ShopRemoveLog(qUser, reason, shop.saveToInfoStorage()));
  }
}
