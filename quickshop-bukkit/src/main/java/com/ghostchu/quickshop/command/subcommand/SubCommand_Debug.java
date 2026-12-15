package com.ghostchu.quickshop.command.subcommand;

import cc.carm.lib.easysql.EasySQL;
import cc.carm.lib.easysql.api.SQLQuery;
import cc.carm.lib.easysql.hikari.HikariDataSource;
import cc.carm.lib.easysql.hikari.pool.HikariPool;
import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.common.util.QuickExecutor;
import com.ghostchu.quickshop.shop.SimpleShopManager;
import com.ghostchu.quickshop.shop.cache.SimpleShopCache;
import com.ghostchu.quickshop.shop.display.AbstractDisplayItem;
import com.ghostchu.quickshop.util.MsgUtil;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.performance.BatchBukkitExecutor;
import com.google.common.cache.Cache;
import com.google.common.hash.Hashing;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.RegisteredListener;
import org.jetbrains.annotations.NotNull;

public class SubCommand_Debug implements CommandHandler<CommandSender> {

  private final QuickShop plugin;
  private final Map<String, BiConsumer<CommandSender, List<String>>> subParamMapping =
      new HashMap<>();

  public SubCommand_Debug(final QuickShop plugin) {

    this.plugin = plugin;
    subParamMapping.put("debug", (sender, subParams) -> switchDebug(sender));
    subParamMapping.put("dev", (sender, subParams) -> switchDebug(sender));
    subParamMapping.put("devmode", (sender, subParams) -> switchDebug(sender));
    subParamMapping.put("signs", (sender, subParams) -> handleSigns(sender));
    subParamMapping.put("database", this::handleDatabase);
    subParamMapping.put("updateplayersigns", this::handleSignsUpdate);
    subParamMapping.put("force-shops-reload", this::handleShopsReload);
    subParamMapping.put("force-shoploader-reload", this::handleShopsLoaderReload);
    subParamMapping.put("check-shop-status", this::handleShopDebug);
    subParamMapping.put("toggle-shop-load-status", this::handleShopLoading);
    subParamMapping.put("check-shop-debug", this::handleShopInfo);
    subParamMapping.put("set-property", this::handleProperty);
    subParamMapping.put("reset-shop-caches", this::handleShopCacheResetting);
    subParamMapping.put("reset-dbmanager", this::handleDbManagerReset);
    subParamMapping.put("dump-db-connections", this::handleDumpDbConnections);
    subParamMapping.put("stop-db-any-queries", this::handleStopDbQueries);
    subParamMapping.put("toggle-db-debugmode", this::handleToggleDbDebugMode);
    subParamMapping.put("dump-hikaricp-status", this::handleDumpHikariCPStatus);
    subParamMapping.put("set-hikaricp-capacity", this::handleSetHikariCPCapacity);
    subParamMapping.put("item-info", this::handleItemInfo);
    subParamMapping.put("mark-all-shops-dirty", this::handleShopsDirtyAndSave);
    subParamMapping.put("clean-display-entities", this::handleDisplayEntities);
  }

  private void handleDisplayEntities(final CommandSender sender, final List<String> strings) {

    final List<Entity> entities = new ArrayList<>();
    for (final World world : Bukkit.getWorlds()) {
      for (final Entity entity : world.getEntities()) {
        if (entity instanceof final Item itemEntity) {
          if (AbstractDisplayItem.checkIsGuardItemStack(itemEntity.getItemStack())) {
            entities.add(entity);
          }
        }
        if (entity instanceof final ItemDisplay itemDisplay) {
          if (AbstractDisplayItem.checkIsGuardItemStack(itemDisplay.getItemStack())) {
            entities.add(entity);
          }
        }
      }
    }
    entities.forEach(Entity::remove);
    plugin.text().of(sender, "debug.display-removed", entities.size()).send();
  }

  @Override
  public void onCommand(
      @NotNull final CommandSender sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().isEmpty()) {
      switchDebug(sender);
      return;
    }
    final List<String> subParams = new ArrayList<>(parser.getArgs());
    subParams.remove(0);
    final String arg = parser.getArgs().getFirst();

    final BiConsumer<CommandSender, List<String>> executor = subParamMapping.get(arg);
    if (executor == null) {
      plugin.text().of(sender, "debug.arguments-invalid", parser.getArgs().getFirst()).send();
      return;
    }

    executor.accept(sender, subParams);
  }

  private void handleShopsDirtyAndSave(final CommandSender sender, final List<String> subParams) {

    plugin.getShopManager().getAllShops().forEach(Shop::setDirty);
    plugin.text().of(sender, "debug.marked-as-dirty").send();
  }

  private void handleItemInfo(final CommandSender sender, final List<String> subParams) {

    if (!(sender instanceof final Player player)) {
      return;
    }
    if (player.getInventory().getItemInMainHand().getType().isAir()) {
      plugin.text().of(sender, "no-anythings-in-your-hand").send();
      return;
    }
    final String hand = player.getInventory().getItemInMainHand().getItemMeta().getAsString();
    plugin
        .text()
        .of(
            sender,
            "debug.item-info-hand-as-string",
            hand,
            Hashing.crc32().hashString(hand, StandardCharsets.UTF_8).toString())
        .send();
    final Shop shop = getLookingShop(sender);
    if (shop != null) {
      final String store = shop.getItem().getItemMeta().getAsString();
      plugin
          .text()
          .of(
              sender,
              "debug.item-info-store-as-string",
              store,
              Hashing.crc32().hashString(store, StandardCharsets.UTF_8).toString())
          .send();
      final boolean hand2Store =
          plugin
              .getItemMatcher()
              .matches(player.getInventory().getItemInMainHand(), shop.getItem());
      final boolean store2Hand =
          plugin
              .getItemMatcher()
              .matches(shop.getItem(), player.getInventory().getItemInMainHand());
      plugin.text().of(sender, "debug.item-matching-result", hand2Store, store2Hand).send();
    }
  }

  private void handleSetHikariCPCapacity(final CommandSender sender, final List<String> subParams) {

    final int size = Integer.parseInt(subParams.getFirst());
    final HikariDataSource hikariDataSource =
        (HikariDataSource) plugin.getSqlManager().getDataSource();
    hikariDataSource.setMaximumPoolSize(size);
    hikariDataSource.setMinimumIdle(size);
    plugin.text().of(sender, "debug.hikari-cp-size-tweak", size).send();
  }

  private void handleDbConnectionTest(final CommandSender sender, final List<String> subParams) {

    plugin.text().of(sender, "debug.hikari-cp-testing").send();
    try {
      CompletableFuture.supplyAsync(
              () -> {
                try (final Connection connection = plugin.getSqlManager().getConnection()) {
                  if (connection.isValid(1000)) {
                    plugin.text().of(sender, "debug.hikari-cp-working").send();
                  } else {
                    plugin.text().of(sender, "debug.hikari-cp-not-working");
                  }
                } catch (final SQLException e) {
                  plugin.text().of(sender, "internal-error").send();
                  e.printStackTrace();
                }
                return null;
              })
          .get(5, TimeUnit.SECONDS);
    } catch (final TimeoutException e) {
      plugin.text().of(sender, "debug.hikari-cp-timeout").send();
    } catch (final ExecutionException | InterruptedException e) {
      plugin.text().of(sender, "internal-error").send();
      e.printStackTrace();
    }
  }

  private void handleStopDbQueries(final CommandSender sender, final List<String> subParams) {

    final long stopped = plugin.getSqlManager().getActiveQuery().size();
    plugin.getSqlManager().getActiveQuery().values().forEach(SQLQuery::close);
    plugin.text().of(sender, "debug.queries-stopped", stopped).send();
  }

  private void handleDumpHikariCPStatus(final CommandSender sender, final List<String> subParams) {

    final HikariDataSource hikariDataSource =
        (HikariDataSource) plugin.getSqlManager().getDataSource();

    sender.sendMessage("Catalog: " + hikariDataSource.getCatalog());
    sender.sendMessage("PoolName: " + hikariDataSource.getPoolName());
    sender.sendMessage("Connection Timeout: " + hikariDataSource.getConnectionTimeout());
    sender.sendMessage("Idle Timeout: " + hikariDataSource.getIdleTimeout());
    sender.sendMessage("Leak Detection Threshold: " + hikariDataSource.getLeakDetectionThreshold());
    sender.sendMessage("MaximumPoolSize: " + hikariDataSource.getMaximumPoolSize());
    sender.sendMessage("MinimumIdle: " + hikariDataSource.getMinimumIdle());
    sender.sendMessage("MaxLifeTime: " + hikariDataSource.getMaxLifetime());
    sender.sendMessage("ValidationTimeout: " + hikariDataSource.getValidationTimeout());
    try {
      final Field poolField = hikariDataSource.getClass().getDeclaredField("pool");
      poolField.setAccessible(true);
      final HikariPool hikariPool = (HikariPool) poolField.get(hikariDataSource);
      sender.sendMessage("Active connections: " + hikariPool.getActiveConnections());
      sender.sendMessage("Idle connections: " + hikariPool.getIdleConnections());
      sender.sendMessage("Total connections: " + hikariPool.getTotalConnections());
      sender.sendMessage(
          "Threads Awaiting connections: " + hikariPool.getThreadsAwaitingConnection());
    } catch (final Exception e) {
      plugin.logger().warn("Failed retrieve HikariPool internal state.", e);
    }
  }

  private void handleToggleDbDebugMode(final CommandSender sender, final List<String> subParams) {

    plugin.getSqlManager().setDebugMode(!plugin.getSqlManager().isDebugMode());
    sender.sendMessage("Db Debug Mode: " + plugin.getSqlManager().isDebugMode());
  }

  private void handleDumpDbConnections(final CommandSender sender, final List<String> subParams) {

    plugin.text().of(sender, "debug.queries-dumping").send();
    for (final Map.Entry<UUID, SQLQuery> e : plugin.getSqlManager().getActiveQuery().entrySet()) {
      sender.sendMessage(e.getKey().toString() + ": " + e.getValue());
    }
  }

  private void handleDbManagerReset(final CommandSender sender, final List<String> subParams) {

    plugin.text().of(sender, "debug.restart-database-manager").send();
    EasySQL.shutdownManager(this.plugin.getSqlManager());
    plugin.text().of(sender, "debug.restart-database-manager-clear-executors").send();
    QuickExecutor.getHikaricpExecutor()
        .shutdownNow()
        .forEach(
            r ->
                plugin
                    .text()
                    .of(sender, "debug.restart-database-manager-unfinished-task", r)
                    .send());
    QuickExecutor.setHikaricpExecutor(QuickExecutor.provideHikariCPExecutor());
    QuickExecutor.getShopHistoryQueryExecutor()
        .shutdownNow()
        .forEach(
            r ->
                plugin
                    .text()
                    .of(sender, "debug.restart-database-manager-unfinished-task-history-query", r)
                    .send());
    QuickExecutor.setShopHistoryQueryExecutor(QuickExecutor.provideShopHistoryQueryExecutor());
    plugin.text().of(sender, "debug.restart-database-manager-reconnect").send();
    Util.asyncThreadRun(plugin::setupDatabase);
    plugin.text().of(sender, "debug.restart-database-manager-done").send();
  }

  private void handleShopCacheResetting(final CommandSender sender, final List<String> subParams) {

    final SimpleShopManager shopManager = (SimpleShopManager) plugin.getShopManager();
    final SimpleShopCache simpleShopCache = (SimpleShopCache) shopManager.getShopCache();
    simpleShopCache.getCaches().values().forEach(Cache::invalidateAll);
    sender.sendMessage("Cleared!");
  }

  private void handleProperty(final CommandSender sender, final List<String> subParams) {

    if (subParams.isEmpty()) {
      plugin.text().of(sender, "debug.property-incorrect").send();
      return;
    }
    if (subParams.size() > 1) {
      plugin.text().of(sender, "debug.property-incorrect").send();
      return;
    }
    final String[] split = subParams.getFirst().split("=");
    if (split.length < 1) {
      plugin.text().of(sender, "debug.property-incorrect").send();
      return;
    }
    final String key = split[0];
    String value = null;
    if (split.length > 1) {
      value = split[1];
    }
    if (!key.startsWith("com.ghostchu.quickshop") && !key.startsWith("quickshop")) {
      plugin.text().of(sender, "debug.property-security-block").send();
      return;
    }
    if (value == null) {
      System.clearProperty(key);
      plugin.text().of(sender, "debug.property-removed", key).send();
    } else {
      final String oldOne = System.setProperty(key, value);
      plugin.text().of(sender, "debug.property-changed", key, oldOne, value).send();
    }
  }

  private void handleShopInfo(final CommandSender sender, final List<String> subParams) {

    final Shop shop = getLookingShop(sender);
    if (shop == null) {
      plugin.text().of(sender, "not-looking-at-shop").send();
      return;
    }
    MsgUtil.sendDirectMessage(sender, shop.toString());
  }

  private void handleShopLoading(final CommandSender sender, final List<String> remove) {

    final Shop shop = getLookingShop(sender);
    if (shop == null) {
      plugin.text().of(sender, "not-looking-at-shop").send();
      return;
    }
    if (shop.isLoaded()) {
      plugin.getShopManager().unloadShop(shop);
    } else {
      plugin.getShopManager().loadShop(shop);
    }
    plugin.text().of(sender, "debug.toggle-shop-loaded-status", shop.isLoaded());
  }

  private void handleShopDebug(final CommandSender sender, final List<String> remove) {

    final Shop shop = getLookingShop(sender);
    if (shop == null) {
      plugin.text().of(sender, "not-looking-at-shop").send();
      return;
    }
    plugin.text().of(sender, "debug.shop-internal-data", shop.toString()).send();
  }

  private void handleShopsLoaderReload(final CommandSender sender, final List<String> remove) {

    plugin.text().of(sender, "debug.force-shop-loader-reload").send();
    final List<Shop> allShops = new ArrayList<>(plugin.getShopManager().getAllShops());
    plugin
        .text()
        .of(sender, "debug.force-shop-loader-reload-unloading-shops-from-memory", allShops.size())
        .send();
    allShops.forEach(shop -> plugin.getShopManager().unloadShop(shop));
    plugin.text().of(sender, "debug.force-shop-loader-reload-reloading-shop-loader").send();
    Util.asyncThreadRun(
        () -> {
          plugin.getShopLoader().loadShops();
          plugin.text().of(sender, "debug.force-shop-loader-reload-complete").send();
        });
  }

  private void handleShopsReload(final CommandSender sender, final List<String> remove) {

    plugin.text().of(sender, "debug.force-shop-reload").send();
    final List<Shop> shops = new ArrayList<>(plugin.getShopManager().getLoadedShops());
    shops.forEach(s -> plugin.getShopManager().unloadShop(s));
    shops.forEach(s -> plugin.getShopManager().loadShop(s));
    plugin.text().of(sender, "debug.force-shop-reload-complete", shops.size()).send();
  }

  public void switchDebug(@NotNull final CommandSender sender) {

    final boolean debug = plugin.getConfig().getBoolean("dev-mode");

    if (debug) {
      plugin.getJavaPlugin().reloadConfig();
      plugin.getConfig().set("dev-mode", false);
      plugin.getJavaPlugin().saveConfig();
      plugin.getReloadManager().reload();
      plugin.text().of(sender, "command.now-nolonger-debuging").send();
      return;
    }

    plugin.getJavaPlugin().reloadConfig();
    plugin.getConfig().set("dev-mode", true);
    plugin.getJavaPlugin().saveConfig();
    plugin.getReloadManager().reload();
    plugin.text().of(sender, "command.now-debuging").send();
  }

  private void handleHandlerList(@NotNull final CommandSender sender, final List<String> remove) {

    if (remove.isEmpty()) {
      plugin.text().of(sender, "debug.handler-list-not-valid-bukkit-event-class", "null");
      return;
    }
    printHandlerList(sender, remove.getFirst());
  }

  private void handleSigns(@NotNull final CommandSender sender) {

    final Shop shop = getLookingShop(sender);
    if (shop == null) {
      plugin.text().of(sender, "not-looking-at-shop").send();
      return;
    }
    shop.getSigns()
        .forEach(sign -> plugin.text().of(sender, "debug.sign-located", sign.getLocation()).send());
  }

  private void handleDatabase(
      @NotNull final CommandSender sender, @NotNull final List<String> remove) {

    if (remove.isEmpty()) {
      plugin.text().of("debug.operation-missing");
      return;
    }
    plugin.text().of(sender, "debug.operation-invalid", remove.getFirst()).send();
  }

  private void handleSignsUpdate(final CommandSender sender, final List<String> remove) {

    if (remove.isEmpty()) {
      plugin.text().of(sender, "debug.update-player-shops-signs-no-username-given").send();
      return;
    }
    plugin.text().of(sender, "debug.update-player-shops-signs-create-async-task").send();
    plugin
        .getPlayerFinder()
        .name2UuidFuture(remove.getFirst())
        .whenComplete(
            (uuid, throwable) -> {
              if (throwable != null) {
                plugin.text().of(sender, "internal-error", throwable.getMessage()).send();
                return;
              }
              plugin.text().of(sender, "debug.update-player-shops-player-selected", uuid).send();
              final List<Shop> shops = plugin.getShopManager().getAllShops(uuid);
              plugin
                  .text()
                  .of(sender, "debug.update-player-shops-player-shops", shops.size())
                  .send();
              final BatchBukkitExecutor<Shop> updateExecutor = new BatchBukkitExecutor<>();
              updateExecutor.addTasks(shops);
              plugin
                  .text()
                  .of(sender, "debug.update-player-shops-task-started", shops.size())
                  .send();
              updateExecutor
                  .startHandle(plugin.getJavaPlugin(), Shop::setSignText)
                  .whenComplete(
                      (aVoid, th) -> {
                        if (th != null) {
                          plugin.text().of(sender, "internal-error", th.getMessage()).send();
                          return;
                        }
                        final long usedTime =
                            updateExecutor
                                .getStartTime()
                                .until(Instant.now(), java.time.temporal.ChronoUnit.MILLIS);
                        plugin.text().of(sender, "debug.update-player-shops-complete", usedTime);
                      });
            });
  }

  public void printHandlerList(@NotNull final CommandSender sender, final String event) {

    try {
      final Class<?> clazz = Class.forName(event);
      final Method method = clazz.getMethod("getHandlerList");
      final Object[] obj = new Object[0];
      final HandlerList list = (HandlerList) method.invoke(null, obj);

      for (final RegisteredListener listener1 : list.getRegisteredListeners()) {
        MsgUtil.sendDirectMessage(
            sender,
            LegacyComponentSerializer.legacySection()
                .deserialize(
                    ChatColor.AQUA
                        + listener1.getPlugin().getName()
                        + ChatColor.YELLOW
                        + " # "
                        + ChatColor.GREEN
                        + listener1.getListener().getClass().getCanonicalName()));
      }
    } catch (final Exception th) {
      MsgUtil.sendDirectMessage(
          sender, Component.text("ERR " + th.getMessage()).color(NamedTextColor.RED));
      plugin.logger().warn("An error has occurred while getting the HandlerList", th);
    }
  }

  @NotNull
  @Override
  public List<String> onTabComplete(
      @NotNull final CommandSender sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().size() == 1) {
      return List.copyOf(subParamMapping.keySet()).stream()
          .filter(s -> s.startsWith(parser.getArgs().getFirst()))
          .toList();
    }
    return Collections.emptyList();
  }
}
