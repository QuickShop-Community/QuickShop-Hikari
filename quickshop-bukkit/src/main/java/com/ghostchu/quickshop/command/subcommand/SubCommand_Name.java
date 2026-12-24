package com.ghostchu.quickshop.command.subcommand;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.event.Phase;
import com.ghostchu.quickshop.api.event.settings.type.ShopNameEvent;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.permission.BuiltInShopPermission;
import com.ghostchu.quickshop.economy.transaction.QSEconomyTransaction;
import com.ghostchu.quickshop.obj.QUserImpl;
import com.ghostchu.quickshop.util.logger.Log;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class SubCommand_Name implements CommandHandler<Player> {

  private final QuickShop plugin;

  public SubCommand_Name(final QuickShop plugin) {

    this.plugin = plugin;
  }

  @Override
  public void onCommand(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    final Shop shop = getLookingShop(sender);
    if (shop == null) {
      plugin.text().of(sender, "not-looking-at-shop").send();
      return;
    }
    if (!shop.playerAuthorize(sender.getUniqueId(), BuiltInShopPermission.SET_NAME)
        && !plugin.perm().hasPermission(sender, "quickshop.other.shopnaming")) {
      plugin.text().of(sender, "not-managed-shop").send();
      return;
    }

    if (parser.getArgs().isEmpty()) {

      ShopNameEvent event = new ShopNameEvent(Phase.PRE, shop, shop.getShopName(), null);

      event = event.clone(Phase.MAIN);

      if (event.callCancellableEvent()) {
        Log.debug("Other plugin cancelled shop naming.");
        return;
      }

      shop.setShopName(event.updated());

      event.clone(Phase.POST).callEvent();

      plugin.text().of(sender, "shop-name-unset").send();
      return;
    }

    String shopName = parser.getArgs().getFirst();
    // Translate the all chat colors
    shopName = ChatColor.translateAlternateColorCodes('&', shopName);
    // Then strip all of them, Shop name reference is disallow any color
    shopName = ChatColor.stripColor(shopName);

    if (shopName.isBlank()) {
      plugin.text().of(sender, "shop-name-invalid", parser.getArgs().getFirst()).send();
      return;
    }

    final int maxLength = plugin.getConfig().getInt("shop.name-max-length", 32);
    if (shopName.length() > maxLength) {
      plugin.text().of(sender, "shop-name-too-long", maxLength).send();
      return;
    }

    final double fee = plugin.getConfig().getDouble("shop.name-fee", 0.0);
    QSEconomyTransaction transaction = null;
    if (fee > 0) {
      if (!plugin.perm().hasPermission(sender, "quickshop.bypass.namefee")) {
        transaction =
            QSEconomyTransaction.builder()
                .world(shop.bukkitLocation().getWorld().getName())
                .from(QUserImpl.createFullFilled(sender))
                .to(shop.getTaxAccount())
                .currency(plugin.getCurrency())
                .taxer(shop.getTaxAccount())
                .amount(BigDecimal.valueOf(fee))
                .build();
        if (!transaction.completable()) {
          plugin
              .text()
              .of(
                  sender,
                  "you-cant-afford-shop-naming",
                  plugin
                      .getShopManager()
                      .format(fee, shop.bukkitLocation().getWorld(), plugin.getCurrency()))
              .send();
          return;
        }
      }
    }

    ShopNameEvent event = new ShopNameEvent(Phase.PRE, shop, shop.getShopName(), shopName);

    event = event.clone(Phase.MAIN, shop.getShopName(), shopName);

    if (event.callCancellableEvent()) {
      Log.debug("Other plugin cancelled shop naming.");
      return;
    }

    shopName = event.updated();

    if (transaction != null && !transaction.safeCommit()) {

      plugin.text().of(sender, "economy-transaction-failed", transaction.lastError()).send();
      plugin.logger().error("EconomyTransaction Failed, last error: {}", transaction.lastError());
      return;
    }

    shop.setShopName(shopName);

    event.clone(Phase.POST).callEvent();

    plugin.text().of(sender, "shop-name-success", shopName).send();
  }

  @NotNull
  @Override
  public List<String> onTabComplete(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    return parser.getArgs().size() == 1
        ? Collections.singletonList(plugin.text().of(sender, "tabcomplete.name").legacy())
        : Collections.emptyList();
  }
}
