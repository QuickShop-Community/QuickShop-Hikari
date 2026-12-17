package com.ghostchu.quickshop.command.subcommand;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.database.DataTables;
import com.ghostchu.quickshop.database.SimpleDatabaseHelperV2;
import com.ghostchu.quickshop.util.FastPlayerFinder;
import com.ghostchu.quickshop.util.Util;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SubCommand_Database implements CommandHandler<CommandSender> {

  private final QuickShop plugin;

  public SubCommand_Database(final QuickShop plugin) {

    this.plugin = plugin;
  }

  /**
   * Calling while command executed by specified sender
   *
   * @param sender The command sender but will automatically convert to specified instance
   * @param commandLabel The command prefix (/quickshop = qs, /shop = shop)
   * @param parser The arguments (/quickshop create stone will receive stone)
   */
  @Override
  public void onCommand(
      @NotNull final CommandSender sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().isEmpty()) {
      plugin.text().of(sender, "bad-command-usage-detailed", "trim").send();
      return;
    }
    final List<String> subParams = new ArrayList<>(parser.getArgs());
    subParams.remove(0);
    switch (parser.getArgs().getFirst()) {
      case "trim" -> handleTrim(sender, subParams);
      case "save" -> saveShops(sender, subParams);
      case "purgelogs" -> purgeLogs(sender, subParams);
      case "purgeplayerscache" -> purgePlayersCache(sender, subParams);
      default -> plugin.text().of(sender, "bad-command-usage-detailed", "trim").send();
    }
  }

  @Override
  public @Nullable List<String> onTabComplete(
      @NotNull final CommandSender sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().size() < 2) {
      return List.of("trim");
    }
    return Collections.emptyList();
  }

  private void handleTrim(
      @NotNull final CommandSender sender, @NotNull final List<String> subParams) {

    if (subParams.isEmpty() || !"confirm".equalsIgnoreCase(subParams.getFirst())) {
      plugin.text().of(sender, "database.trim-warning").send();
      return;
    }
    plugin.text().of(sender, "database.trim-start").send();
    final SimpleDatabaseHelperV2 databaseHelper =
        (SimpleDatabaseHelperV2) plugin.getDatabaseHelper();
    databaseHelper
        .purgeIsolated()
        .thenAccept(i -> plugin.text().of(sender, "database.trim-complete", i).send())
        .exceptionally(
            err -> {
              plugin.text().of(sender, "internal-error", err.getMessage()).send();
              return null;
            });
  }

  private void saveShops(final CommandSender sender, @NotNull final List<String> subParams) {

    plugin.logger().info("Saving all in-memory changed shops...");
    final List<CompletableFuture> futures =
        plugin.getShopManager().getAllShops().stream()
            .filter(Shop::isDirty)
            .map(Shop::update)
            .toList();

    plugin.logger().info("Shops needed saved: " + futures.size());
    final CompletableFuture<?>[] completableFutures = futures.toArray(new CompletableFuture<?>[0]);

    try {

      CompletableFuture.allOf(completableFutures).orTimeout(15, TimeUnit.SECONDS).join();

    } catch (final CompletionException ex) {

      plugin
          .logger()
          .info("Timed out, running saving synchronously to determine shop with issue.", ex);
      for (final Shop shop : plugin.getShopManager().getAllShops()) {

        if (shop.isDirty()) {
          try {

            shop.updateSync();
          } catch (final RuntimeException re) {

            plugin
                .logger()
                .warn(
                    "Issue occurred while saving a shop. This may cause data loss. Please check the logs for more information. ID: "
                        + shop.getShopId()
                        + " Location: "
                        + shop.bukkitLocation(),
                    re);
          }
        }
      }
    }
  }

  //
  //    private void handleStatus(@NotNull CommandSender sender) {
  //        DatabaseStatusHolder holder = plugin.getDatabaseMaintenanceWatcher().getResult();
  //        if (holder == null) {
  //            plugin.text().of(sender, "database.scanning-sync").send();
  //            plugin.getDatabaseMaintenanceWatcher().runTaskAsynchronously(plugin);
  //            return;
  //        }
  //        Component statusComponent = switch (holder.getStatus()) {
  //            case GOOD -> plugin.text().of(sender, "database.status-good").forLocale();
  //            case MAINTENANCE_REQUIRED -> plugin.text().of(sender,
  // "database.status-bad").forLocale();
  //        };
  //        ChatSheetPrinter printer = new ChatSheetPrinter(sender);
  //        printer.printHeader();
  //        printer.printLine(plugin.text().of(sender, "database.status",
  // statusComponent).forLocale());
  //        printer.printLine(plugin.text().of(sender, "database.isolated").forLocale());
  //        printer.printLine(plugin.text().of(sender, "database.isolated-data-ids",
  // holder.getDataIds().getIsolated().size()).forLocale());
  //        printer.printLine(plugin.text().of(sender, "database.isolated-shop-ids",
  // holder.getShopIds().getIsolated().size()).forLocale());
  //        if (holder.getStatus() == DatabaseStatusHolder.Status.MAINTENANCE_REQUIRED) {
  //            printer.printLine(plugin.text().of(sender, "database.suggestion.trim").forLocale());
  //        }
  //        printer.printFooter();
  //    }

  private void purgeLogs(
      @NotNull final CommandSender sender, @NotNull final List<String> subParams) {
    // TODO: Only purge before x days
    if (subParams.isEmpty()) {
      plugin
          .text()
          .of(sender, "command-incorrect", "/quickshop database purgelogs <before-days>")
          .send();
      return;
    }
    if (subParams.size() < 2 || !"confirm".equalsIgnoreCase(subParams.get(1))) {
      plugin.text().of(sender, "database.purge-warning").send();
      return;
    }
    try {
      final int days = Integer.parseInt(subParams.getFirst());
      final Calendar calendar = Calendar.getInstance();
      calendar.add(Calendar.DATE, days);
      plugin.text().of(sender, "database.purge-task-created").send();
      final SimpleDatabaseHelperV2 databaseHelper =
          (SimpleDatabaseHelperV2) plugin.getDatabaseHelper();
      databaseHelper
          .purgeLogsRecords(calendar.getTime())
          .whenComplete(
              (r, e) -> {
                if (e != null) {
                  plugin.logger().warn("Failed to execute database purge.", e);
                  plugin.text().of(sender, "database.purge-done-with-error", r).send();
                } else {
                  if (r == -1) {
                    plugin
                        .logger()
                        .warn("Failed to execute database purge, check the exception above.");
                    plugin.text().of(sender, "database.purge-done-with-error", r).send();
                  } else {
                    plugin.text().of(sender, "database.purge-done-with-line", r).send();
                  }
                }
              });
      // Then we need also purge the isolated data after purge the logs.
      plugin.text().of(sender, "database.trim-start").send();
      databaseHelper
          .purgeIsolated()
          .whenComplete(
              (data, err) -> plugin.text().of(sender, "database.trim-complete", data).send());
    } catch (final NumberFormatException e) {
      plugin.text().of(sender, "not-a-number", subParams.getFirst()).send();
    }
  }

  private void purgePlayersCache(
      final CommandSender sender, @NotNull final List<String> subParams) {

    plugin.text().of(sender, "database.purge-players-cache").send();
    Util.asyncThreadRun(
        () ->
            DataTables.PLAYERS
                .createDelete()
                .build()
                .executeAsync(
                    (lines) -> {
                      ((FastPlayerFinder) plugin.getPlayerFinder()).getNameCache().invalidateAll();
                      plugin.text().of(sender, "database.purge-players-completed", lines).send();
                    },
                    (error, sqlAction) -> {
                      plugin.logger().error("Failed to purge players caches!", error);
                      plugin.text().of(sender, "database.purge-players-error").send();
                    }));
  }
}
