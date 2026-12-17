package com.ghostchu.quickshop.command.subcommand.silent;

import static com.ghostchu.quickshop.menu.ShopHistoryMenu.HISTORY_DATA_RECORDS;
import static com.ghostchu.quickshop.menu.ShopHistoryMenu.HISTORY_RECORDS;
import static com.ghostchu.quickshop.menu.ShopHistoryMenu.HISTORY_SUMMARY;
import static com.ghostchu.quickshop.menu.ShopHistoryMenu.SHOPS_DATA;
import static com.ghostchu.quickshop.menu.ShopHistoryMenu.SHOPS_HEADERS;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.database.bean.DataRecord;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.permission.BuiltInShopPermission;
import com.ghostchu.quickshop.shop.history.ShopHistory;
import com.ghostchu.quickshop.util.Util;
import com.ghostchu.quickshop.util.logger.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.tnemc.menu.core.compatibility.MenuPlayer;
import net.tnemc.menu.core.manager.MenuManager;
import net.tnemc.menu.core.viewer.MenuViewer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class SubCommand_SilentHistory extends SubCommand_SilentBase {

  public SubCommand_SilentHistory(final QuickShop plugin) {

    super(plugin);
  }

  @Override
  protected void doSilentCommand(
      final Player sender, @NotNull final Shop shop, @NotNull final CommandParser parser) {

    if (!shop.playerAuthorize(sender.getUniqueId(), BuiltInShopPermission.VIEW_PURCHASE_LOGS)
        && !plugin.perm().hasPermission(sender, "quickshop.other.history")) {
      plugin.text().of(sender, "not-managed-shop").send();
      return;
    }

    final MenuViewer viewer = new MenuViewer(sender.getUniqueId());
    MenuManager.instance().addViewer(viewer);

    final MenuPlayer menuPlayer = QuickShop.getInstance().createMenuPlayer(sender);

    final List<Shop> shops = new ArrayList<>();
    shops.add(shop);
    Util.asyncThreadRun(
        () -> {
          final ShopHistory shopHistory = new ShopHistory(QuickShop.getInstance(), shops);

          final Map<Long, Component> shopHeader = HashMap.newHashMap(shops.size());
          for (final Shop shopObject : shops) {

            if (shopObject.getShopName() != null) {
              shopHeader.put(
                  shopObject.getShopId(),
                  QuickShop.getInstance()
                      .text()
                      .of("history.shop.header-icon-shop-name", shopObject.getShopName())
                      .forLocale());
              continue;
            }
            shopHeader.put(
                shopObject.getShopId(),
                QuickShop.getInstance()
                    .text()
                    .of(
                        "history.shop.header-icon-shop-empty-name",
                        shopObject.bukkitLocation().getWorld().getName(),
                        shopObject.bukkitLocation().getBlockX(),
                        shopObject.bukkitLocation().getBlockY(),
                        shopObject.bukkitLocation().getBlockZ())
                    .forLocale());
          }

          try {
            final List<ShopHistory.ShopHistoryRecord> queryResult = shopHistory.query();
            final ShopHistory.ShopSummary summary = shopHistory.generateSummary().join();
            Log.debug(summary.toString());

            if (queryResult == null) {
              return;
            }

            final Map<Long, DataRecord> dataRecords = new ConcurrentHashMap<>();
            final List<CompletableFuture<Void>> futures = new ArrayList<>();

            for (final ShopHistory.ShopHistoryRecord record : queryResult) {
              final long id = record.dataId();

              futures.add(
                  QuickShop.getInstance()
                      .getDatabaseHelper()
                      .getDataRecord(id)
                      .thenAccept(
                          data -> {
                            if (data != null) {

                              dataRecords.put(id, data);
                            }
                          })
                      .exceptionally(
                          ex -> {
                            QuickShop.getInstance()
                                .logger()
                                .warn("Failed to load DataRecord for id {}", id, ex);
                            return null;
                          }));
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            viewer.addData(SHOPS_DATA, shops);
            viewer.addData(SHOPS_HEADERS, shopHeader);
            viewer.addData(HISTORY_RECORDS, queryResult);
            viewer.addData(HISTORY_DATA_RECORDS, dataRecords);
            viewer.addData(HISTORY_SUMMARY, summary);
            Util.mainThreadRun(
                () -> {
                  MenuManager.instance().open("qs:history", 1, menuPlayer);
                });

          } catch (final Exception e) {
            MenuManager.instance().removeViewer(sender.getUniqueId());
            plugin.text().of(sender.getUniqueId(), "internal-error", sender.getUniqueId()).send();
            QuickShop.getInstance()
                .logger()
                .error("Couldn't query the shop history for shops {}.", shopHistory.shops(), e);
          }
        });
  }
}
