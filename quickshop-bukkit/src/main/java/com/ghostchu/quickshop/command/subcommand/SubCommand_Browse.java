package com.ghostchu.quickshop.command.subcommand;

import static com.ghostchu.quickshop.menu.ShopBrowseMenu.BROWSE_FILTER;
import static com.ghostchu.quickshop.menu.ShopBrowseMenu.BROWSE_SEARCH;
import static com.ghostchu.quickshop.menu.ShopBrowseMenu.BROWSE_SORT;
import static com.ghostchu.quickshop.menu.ShopBrowseMenu.BROWSE_WORLD_ONLY;
import static com.ghostchu.quickshop.menu.ShopBrowseMenu.SHOPS_DATA;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.menu.browse.BrowseFilterMode;
import com.ghostchu.quickshop.menu.browse.BrowseSortMode;
import com.ghostchu.quickshop.menu.browse.data.MarketShopData;
import com.ghostchu.quickshop.menu.browse.data.MarketShopDataFactory;
import com.ghostchu.quickshop.util.Util;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.tnemc.menu.core.compatibility.MenuPlayer;
import net.tnemc.menu.core.manager.MenuManager;
import net.tnemc.menu.core.viewer.MenuViewer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SubCommand_Browse implements CommandHandler<Player> {

  private final QuickShop plugin;

  public SubCommand_Browse(final QuickShop plugin) {

    this.plugin = plugin;
  }

  @Override
  public void onCommand(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    final MenuViewer viewer = new MenuViewer(sender.getUniqueId());
    MenuManager.instance().addViewer(viewer);

    final MenuPlayer menuPlayer = QuickShop.getInstance().createMenuPlayer(sender);

    final boolean world =
        (!parser.getArgs().isEmpty() && parser.getArgs().getFirst().equalsIgnoreCase("world"));

    // Initialize browse state
    viewer.addData(BROWSE_SORT, BrowseSortMode.PRICE_ASC);
    viewer.addData(BROWSE_FILTER, BrowseFilterMode.ALL);
    viewer.addData(BROWSE_SEARCH, "");
    viewer.addData(BROWSE_WORLD_ONLY, world);

    Util.asyncThreadRun(
        () -> {
          final List<Shop> shops = new ArrayList<>();

          if (world) {
            shops.addAll(plugin.getShopManager().getShopsInWorld(sender.getWorld()));
          } else {
            shops.addAll(plugin.getShopManager().getAllShops());
          }

          final List<MarketShopData> marketData = MarketShopDataFactory.captureAll(shops);
          viewer.addData(SHOPS_DATA, marketData);
          MenuManager.instance().open("qs:browse", 1, menuPlayer);
        });
  }

  @Override
  public @Nullable List<String> onTabComplete(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().size() == 1) {
      return List.of("world", plugin.text().of(sender, "browse-command-leave-blank").plain());
    }
    return Collections.emptyList();
  }
}
