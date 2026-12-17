package com.ghostchu.quickshop.util;

/*
 * QuickShop-Hikari
 * Copyright (C) 2024 Daniel "creatorfromhell" Vidmar
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import static com.ghostchu.quickshop.QuickShop.taskCache;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.economy.EconomyProvider;
import com.ghostchu.quickshop.api.event.Phase;
import com.ghostchu.quickshop.api.event.settings.type.ShopOwnerEvent;
import com.ghostchu.quickshop.api.event.settings.type.ShopPriceEvent;
import com.ghostchu.quickshop.api.inventory.InventoryWrapper;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.shop.IShopType;
import com.ghostchu.quickshop.api.shop.Info;
import com.ghostchu.quickshop.api.shop.PriceLimiter;
import com.ghostchu.quickshop.api.shop.PriceLimiterCheckResult;
import com.ghostchu.quickshop.api.shop.PriceLimiterStatus;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.ShopAction;
import com.ghostchu.quickshop.api.shop.ShopManager;
import com.ghostchu.quickshop.api.shop.permission.BuiltInShopPermission;
import com.ghostchu.quickshop.common.util.CalculateUtil;
import com.ghostchu.quickshop.economy.transaction.QSEconomyTransaction;
import com.ghostchu.quickshop.obj.QUserImpl;
import com.ghostchu.quickshop.shop.SimpleInfo;
import com.ghostchu.quickshop.shop.inventory.BukkitInventoryWrapper;
import com.ghostchu.quickshop.util.logger.Log;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * ShopUtil
 *
 * @author creatorfromhell
 * @since 6.2.0.8
 */
public class ShopUtil {

  public static boolean canChangeShopType(
      @NotNull final QuickShop plugin,
      @NotNull final Player player,
      @NotNull final Shop shop,
      @NotNull final IShopType newType) {

    if (shop.shopType().identifier().equalsIgnoreCase(newType.identifier())) {
      return true;
    }
    final PriceLimiterCheckResult result =
        plugin
            .getShopManager()
            .getPriceLimiter()
            .check(player, shop.getItem(), shop.getCurrency(), shop.getPrice(), newType);
    if (result.getStatus() == PriceLimiterStatus.PASS) {
      return true;
    }
    plugin
        .text()
        .of(
            player,
            "shop-type-change-price-restricted",
            plugin.text().of(player, newType.translationKey()).forLocale(),
            plugin.getShopManager().format(result.getMin(), shop),
            plugin.getShopManager().format(result.getMax(), shop))
        .send();
    return false;
  }

  public static boolean allowed(final Shop shop, final ItemStack itemStack) {

    if (shop.bukkitLocation().getWorld() != null) {

      final Block block = shop.bukkitLocation().getBlock();
      return allowed(block, itemStack);
    }

    return true;
  }

  public static boolean allowed(final Block shopBlock, final ItemStack itemStack) {

    if (shopBlock.getState(false) instanceof ShulkerBox
        && itemStack.getItemMeta() instanceof final BlockStateMeta blockMeta
        && blockMeta.getBlockState() instanceof ShulkerBox) {
      return false;
    }

    return true;
  }

  public static void transferRequest(
      @NotNull final UUID sender,
      @NotNull final UUID uuid,
      @NotNull final String name,
      @NotNull final Shop shop) {

    transferRequest(sender, uuid, name, List.of(shop));
  }

  public static void transferRequest(
      @NotNull final UUID sender,
      @NotNull final UUID uuid,
      @NotNull final String name,
      @NotNull final List<Shop> shopsToTransfer) {

    final Player player = Bukkit.getPlayer(sender);
    final Player receiver = Bukkit.getPlayer(uuid);
    if (receiver == null || player == null) {
      QuickShop.getInstance().text().of(sender, "player-offline", name).send();
      return;
    }
    if (sender.equals(uuid)) {
      QuickShop.getInstance().text().of(sender, "transfer-no-self", name).send();
      return;
    }
    final QUser senderQUser = QUserImpl.createFullFilled(player);
    final QUser receiverQUser = QUserImpl.createFullFilled(receiver);

    final ShopUtil.PendingTransferTask task =
        new ShopUtil.PendingTransferTask(senderQUser, receiverQUser, shopsToTransfer);
    taskCache.put(uuid, task);
    QuickShop.getInstance().text().of(sender, "transfer-sent", name).send();
    QuickShop.getInstance().text().of(receiver, "transfer-single-request", player.getName()).send();
    QuickShop.getInstance().text().of(receiver, "transfer-single-ask", 60).send();
  }

  /**
   * Initiates a transfer request for a single shop from a sender user to a receiver user.
   *
   * @param senderQUser The sending user initiating the transfer. Must not be null. The user must
   *     have a valid unique ID.
   * @param receiverQUser The receiving user for the transfer. Must not be null. The user must have
   *     a valid unique ID. Cannot be the same user as the sender.
   * @param name The string name of the receiving player. Must not be null.
   * @param shop The shop to be transferred as part of the request. Must not be null.
   */
  public static void transferRequest(
      @NotNull final QUser senderQUser,
      @NotNull final QUser receiverQUser,
      @NotNull final String name,
      @NotNull final Shop shop) {

    transferRequest(senderQUser, receiverQUser, name, List.of(shop));
  }

  /**
   * Initiates a transfer request of shops from a sender user to a receiver user.
   *
   * @param senderQUser The sending user initiating the transfer. Must not be null. The user must
   *     have a valid unique ID.
   * @param receiverQUser The receiving user for the transfer. Must not be null. The user must have
   *     a valid unique ID. Cannot be the same user as the sender.
   * @param name The string name of the receiving player. Must not be null.
   * @param shopsToTransfer A list of shops to be transferred. Must not be null. The provided list
   *     should contain valid shop entries.
   */
  public static void transferRequest(
      @NotNull final QUser senderQUser,
      @NotNull final QUser receiverQUser,
      @NotNull final String name,
      @NotNull final List<Shop> shopsToTransfer) {

    if (senderQUser.getUniqueId() == null || receiverQUser.getUniqueId() == null) {
      // TODO: send error message/will this happen?
      return;
    }

    if (senderQUser.getUniqueId().equals(receiverQUser.getUniqueId())) {
      QuickShop.getInstance().text().of(senderQUser, "transfer-no-self", name).send();
      return;
    }

    final ShopUtil.PendingTransferTask task =
        new ShopUtil.PendingTransferTask(senderQUser, receiverQUser, shopsToTransfer);
    taskCache.put(receiverQUser.getUniqueId(), task);
    QuickShop.getInstance().text().of(senderQUser, "transfer-sent", name).send();
    QuickShop.getInstance()
        .text()
        .of(receiverQUser, "transfer-single-request", senderQUser.getDisplay())
        .send();
    QuickShop.getInstance().text().of(receiverQUser, "transfer-single-ask", 60).send();
  }

  // check if the price will fit within DECIMAL(32,2)
  public static boolean isValidPrice(final BigDecimal price) {

    // At most 2 decimal places
    if (price.scale() > 2) {
      return false;
    }

    // max 32 total digits
    return price.precision() <= 32;
  }

  public static void setPrice(
      final QuickShop plugin,
      @NotNull final QUser user,
      final double price,
      @NotNull final Shop shop) {

    if (user.getUniqueId() == null || user.getBukkitPlayer().isEmpty()) {
      return;
    }

    final boolean format = plugin.getConfig().getBoolean("use-decimal-format");

    double fee = 0;

    if (plugin.isPriceChangeRequiresFee()) {
      fee = plugin.getConfig().getDouble("shop.fee-for-price-change");
    }

    final PriceLimiter limiter = plugin.getShopManager().getPriceLimiter();

    if (!shop.playerAuthorize(user.getUniqueId(), BuiltInShopPermission.SET_PRICE)
        && !plugin.perm().hasPermission(user, "quickshop.other.price")) {
      plugin.text().of(user.getUniqueId(), "not-managed-shop").send();
      return;
    }

    if (shop.getPrice() == price) {
      // Stop here if there isn't a price change
      plugin.text().of(user.getUniqueId(), "no-price-change").send();
      return;
    }

    final BigDecimal priceBigDecimal = BigDecimal.valueOf(price);
    if (!isValidPrice(priceBigDecimal)) {
      plugin.text().of(user, "digits-reach-the-limit", Component.text(32)).send();
      return;
    }

    final int maximumDigitsInPrice = plugin.getConfig().getInt("shop.maximum-digits-in-price", -1);
    if (maximumDigitsInPrice != -1) {
      final int inputScale = Math.max(priceBigDecimal.stripTrailingZeros().scale(), 0);
      if (inputScale > maximumDigitsInPrice) {
        plugin
            .text()
            .of(user, "digits-reach-the-limit", Component.text(maximumDigitsInPrice))
            .send();
        return;
      }
    }

    final PriceLimiterCheckResult checkResult =
        limiter.check(user, shop.getItem(), plugin.getCurrency(), price, shop.shopType());
    final String currency =
        (shop.getCurrency() == null)
            ? ((plugin.getCurrency() == null) ? "" : plugin.getCurrency())
            : shop.getCurrency();
    final World world = shop.bukkitLocation().getWorld();
    final EconomyProvider econ = plugin.getEconomyManager().provider();

    final double min = checkResult.getMin();
    final double max = checkResult.getMax();
    final String minFormatted =
        econ != null
            ? econ.format(BigDecimal.valueOf(min), world.getName(), currency)
            : String.valueOf(min);
    final String maxFormatted =
        econ != null
            ? econ.format(BigDecimal.valueOf(max), world.getName(), currency)
            : String.valueOf(max);

    switch (checkResult.getStatus()) {
      case PRICE_RESTRICTED -> {
        if (min > 0 && max >= 0) {
          plugin
              .text()
              .of(
                  user.getUniqueId(),
                  "restricted-prices",
                  Util.getItemStackName(shop.getItem()),
                  minFormatted,
                  maxFormatted)
              .send();
        } else if (min > 0) {
          plugin
              .text()
              .of(
                  user.getUniqueId(),
                  "restricted-price-min",
                  Util.getItemStackName(shop.getItem()),
                  minFormatted)
              .send();
        } else {
          plugin
              .text()
              .of(
                  user.getUniqueId(),
                  "restricted-price-max",
                  Util.getItemStackName(shop.getItem()),
                  maxFormatted)
              .send();
        }
        return;
      }
      case REACHED_PRICE_MIN_LIMIT -> {
        plugin.text().of(user, "price-too-cheap", minFormatted).send();
        return;
      }
      case REACHED_PRICE_MAX_LIMIT -> {
        plugin.text().of(user, "price-too-high", maxFormatted).send();
        return;
      }
      case NOT_A_WHOLE_NUMBER -> {
        plugin.text().of(user, "not-a-integer", price).send();
        return;
      }
    }

    ShopPriceEvent event = new ShopPriceEvent(Phase.PRE, shop, shop.getPrice(), price);
    event.callEvent();

    event = event.clone(Phase.MAIN);

    if (event.callCancellableEvent()) {
      Log.debug("A plugin cancelled the price change event.");
      plugin.text().of(user, "plugin-cancelled", event.getCancelReason()).send();
      return;
    }

    if (fee > 0) {
      final QSEconomyTransaction transaction =
          QSEconomyTransaction.builder()
              .from(QUserImpl.createFullFilled(user.getBukkitPlayer().get()))
              .amount(BigDecimal.valueOf(fee))
              .world(Objects.requireNonNull(shop.bukkitLocation().getWorld()).getName())
              .currency(plugin.getCurrency())
              .build();
      if (!transaction.completable()) {
        plugin
            .text()
            .of(user, "you-cant-afford-to-change-price", plugin.getShopManager().format(fee, shop))
            .send();
        return;
      }
      if (!transaction.safeCommit()) {
        plugin.text().of(user, "economy-transaction-failed", transaction.lastError()).send();
        return;
      }
    }

    if (plugin.isPriceChangeRequiresFee()) {
      plugin
          .text()
          .of(user, "fee-charged-for-price-change", plugin.getShopManager().format(fee, shop))
          .send();
    }

    // Update the shop
    shop.setPrice(event.updated());
    plugin
        .text()
        .of(user, "price-is-now", plugin.getShopManager().format(event.updated(), shop))
        .send();

    event = event.clone(Phase.POST);
    event.callEvent();
  }

  public static boolean sellToShop(
      @NotNull final Player p, @Nullable final Shop shop, final boolean direct, final boolean all) {

    if (shop == null) {
      return false;
    }
    if (!shop.isBuying()) {
      return false;
    }
    if (!QuickShop.getInstance().perm().hasPermission(p, "quickshop.use")) {
      return false;
    }
    QuickShop.getInstance().getShopManager().sendShopInfo(p, shop);
    Util.playClickSound(p);
    shop.onClick(p);
    if (shop.getRemainingSpace() == 0) {
      QuickShop.getInstance().text().of(p, "purchase-out-of-space", shop.ownerName()).send();
      return true;
    }
    final EconomyProvider eco = QuickShop.getInstance().getEconomyManager().provider();
    final double price = shop.getPrice();
    final Inventory playerInventory = p.getInventory();
    final String tradeAllWord =
        QuickShop.getInstance().getConfig().getString("shop.word-for-trade-all-items", "all");
    final double ownerBalance =
        eco.balance(shop.getOwner(), shop.bukkitLocation().getWorld().getName(), shop.getCurrency())
            .doubleValue();
    final int items =
        getPlayerCanSell(shop, ownerBalance, price, new BukkitInventoryWrapper(playerInventory));
    final ShopManager.InteractiveManager actions =
        QuickShop.getInstance().getShopManager().getInteractiveManager();
    if (shop.playerAuthorize(p.getUniqueId(), BuiltInShopPermission.PURCHASE)
        || QuickShop.getInstance().perm().hasPermission(p, "quickshop.other.use")) {
      final Info info =
          new SimpleInfo(shop.bukkitLocation(), ShopAction.PURCHASE_SELL, null, null, shop, false);
      actions.put(p.getUniqueId(), info);
      if (!direct) {
        if (shop.isStackingShop()) {
          QuickShop.getInstance()
              .text()
              .of(p, "how-many-sell-stack", shop.getItem().getAmount(), items, tradeAllWord)
              .send();
        } else {
          QuickShop.getInstance().text().of(p, "how-many-sell", items, tradeAllWord).send();
        }
      } else {
        final int arg;
        if (all) {
          arg = buyingShopAllCalc(eco, shop, p);
        } else {
          // if it's not all, it's one
          arg = 1;
        }
        if (arg == 0) {
          return true;
        }
        QuickShop.getInstance()
            .getShopManager()
            .actionBuying(p, new BukkitInventoryWrapper(p.getInventory()), eco, info, shop, arg);
      }
    }
    return true;
  }

  public static boolean buyFromShop(
      @NotNull final Player p, @Nullable final Shop shop, final boolean direct, final boolean all) {

    if (shop == null) {
      return false;
    }
    if (!shop.isSelling()) {
      return false;
    }

    final EconomyProvider eco = QuickShop.getInstance().getEconomyManager().provider();
    final int arg;
    if (all) {
      arg = sellingShopAllCalc(eco, shop, p);
    } else {
      // if it's not all, it's one
      arg = 1;
    }

    if (arg == 0) {
      return true;
    }
    return buyFromShop(p, shop, arg, direct, all);
  }

  public static boolean buyFromShop(
      @NotNull final Player p,
      @Nullable final Shop shop,
      final int arg,
      final boolean direct,
      final boolean all) {

    if (shop == null) {
      return false;
    }
    if (!shop.isSelling()) {
      return false;
    }
    if (!QuickShop.getInstance().perm().hasPermission(p, "quickshop.use")) {
      return false;
    }
    QuickShop.getInstance().getShopManager().sendShopInfo(p, shop);
    Util.playClickSound(p);
    shop.onClick(p);
    if (shop.getRemainingStock() == 0) {
      QuickShop.getInstance().text().of(p, "purchase-out-of-stock", shop.ownerName()).send();
      return true;
    }
    final EconomyProvider eco = QuickShop.getInstance().getEconomyManager().provider();
    final double price = shop.getPrice();
    final Inventory playerInventory = p.getInventory();
    final String tradeAllWord =
        QuickShop.getInstance().getConfig().getString("shop.word-for-trade-all-items", "all");
    final ShopManager.InteractiveManager actions =
        QuickShop.getInstance().getShopManager().getInteractiveManager();
    final double traderBalance =
        eco.balance(
                QUserImpl.createFullFilled(p),
                shop.bukkitLocation().getWorld().getName(),
                shop.getCurrency())
            .doubleValue();
    final int itemAmount =
        getPlayerCanBuy(shop, traderBalance, price, new BukkitInventoryWrapper(playerInventory));
    if (shop.playerAuthorize(p.getUniqueId(), BuiltInShopPermission.PURCHASE)
        || QuickShop.getInstance().perm().hasPermission(p, "quickshop.other.use")) {
      final Info info =
          new SimpleInfo(shop.bukkitLocation(), ShopAction.PURCHASE_BUY, null, null, shop, false);
      actions.put(p.getUniqueId(), info);
      if (!direct) {
        if (shop.isStackingShop()) {
          QuickShop.getInstance()
              .text()
              .of(p, "how-many-buy-stack", shop.getItem().getAmount(), itemAmount, tradeAllWord)
              .send();
        } else {
          QuickShop.getInstance().text().of(p, "how-many-buy", itemAmount, tradeAllWord).send();
        }
      } else {
        QuickShop.getInstance()
            .getShopManager()
            .actionSelling(p, new BukkitInventoryWrapper(p.getInventory()), eco, info, shop, arg);
      }
    }
    return true;
  }

  private static int getPlayerCanSell(
      @NotNull final Shop shop,
      final double ownerBalance,
      final double price,
      @NotNull final InventoryWrapper playerInventory) {

    final boolean isContainerCountingNeeded = shop.isUnlimited();
    if (shop.isFreeShop()) {
      return isContainerCountingNeeded
          ? Util.countItems(playerInventory, shop)
          : Math.min(shop.getRemainingSpace(), Util.countItems(playerInventory, shop));
    }

    int items = Util.countItems(playerInventory, shop);
    final int ownerCanAfford = (int) (ownerBalance / price);
    if (!isContainerCountingNeeded) {
      // Amount check player amount and shop empty slot
      items = Math.min(items, shop.getRemainingSpace());
      // Amount check player selling item total cost and the shop owner's balance
      items = Math.min(items, ownerCanAfford);
    } else if (QuickShop.getInstance().getConfig().getBoolean("shop.pay-unlimited-shop-owners")) {
      // even if the shop is unlimited, the config option pay-unlimited-shop-owners is set to
      // true,
      // the unlimited shop owner should have enough money.
      items = Math.min(items, ownerCanAfford);
    }
    if (items < 0) {
      items = 0;
    }
    return items;
  }

  private static int buyingShopAllCalc(
      @NotNull final EconomyProvider eco, @NotNull final Shop shop, @NotNull final Player p) {

    int amount;
    final int shopHaveSpaces = Util.countSpace(shop.getInventory(), shop);
    final int invHaveItems = Util.countItems(new BukkitInventoryWrapper(p.getInventory()), shop);
    // Check if shop owner has enough money
    final double ownerBalance =
        eco.balance(shop.getOwner(), shop.bukkitLocation().getWorld().getName(), shop.getCurrency())
            .doubleValue();
    final double shopTaxRate =
        QuickShop.getInstance()
            .getShopManager()
            .taxManager()
            .provider()
            .calculateTax(shop, QUserImpl.createFullFilled(p))
            .shopRate();
    final double priceWithTax = CalculateUtil.multiply(shop.getPrice(), 1 + shopTaxRate);
    final int ownerCanAfford;
    if (shop.getPrice() != 0) {
      ownerCanAfford = (int) (ownerBalance / priceWithTax);
    } else {
      ownerCanAfford = Integer.MAX_VALUE;
    }
    if (!shop.isUnlimited()) {
      amount = Math.min(shopHaveSpaces, invHaveItems);
      amount = Math.min(amount, ownerCanAfford);
    } else {
      amount = invHaveItems;
      // even if the shop is unlimited, the config option pay-unlimited-shop-owners is set to
      // true,
      // the unlimited shop owner should have enough money.
      if (QuickShop.getInstance().getConfig().getBoolean("shop.pay-unlimited-shop-owners")) {
        amount = Math.min(amount, ownerCanAfford);
      }
    }
    if (amount < 1) { // typed 'all' but the auto set amount is 0
      if (shopHaveSpaces == 0) {
        // when typed 'all' but the shop doesn't have any empty space
        QuickShop.getInstance()
            .text()
            .of(p, "shop-has-no-space", shopHaveSpaces, Util.getItemStackName(shop.getItem()))
            .send();
        return 0;
      }
      if (ownerCanAfford == 0
          && (!shop.isUnlimited()
              || QuickShop.getInstance()
                  .getConfig()
                  .getBoolean("shop.pay-unlimited-shop-owners"))) {
        // when typed 'all' but the shop owner doesn't have enough money to buy at least 1
        // item (and shop isn't unlimited or pay-unlimited is true)
        QuickShop.getInstance()
            .text()
            .of(
                p,
                "the-owner-cant-afford-to-buy-from-you",
                QuickShop.getInstance()
                    .getShopManager()
                    .format(priceWithTax, shop.bukkitLocation().getWorld(), shop.getCurrency()),
                QuickShop.getInstance()
                    .getShopManager()
                    .format(ownerBalance, shop.bukkitLocation().getWorld(), shop.getCurrency()))
            .send();
        return 0;
      }
      // when typed 'all' but player doesn't have any items to sell
      QuickShop.getInstance()
          .text()
          .of(p, "you-dont-have-that-many-items", amount, Util.getItemStackName(shop.getItem()))
          .send();
      return 0;
    }
    return amount;
  }

  private static int getPlayerCanBuy(
      @NotNull final Shop shop,
      final double traderBalance,
      final double price,
      @NotNull final InventoryWrapper playerInventory) {

    final boolean isContainerCountingNeeded = shop.isUnlimited();
    if (shop.isFreeShop()) { // Free shop
      return isContainerCountingNeeded
          ? Util.countSpace(playerInventory, shop)
          : Math.min(shop.getRemainingStock(), Util.countSpace(playerInventory, shop));
    }
    int itemAmount =
        Math.min(Util.countSpace(playerInventory, shop), (int) Math.floor(traderBalance / price));
    if (!isContainerCountingNeeded) {
      itemAmount = Math.min(itemAmount, shop.getRemainingStock());
    }
    if (itemAmount < 0) {
      itemAmount = 0;
    }
    return itemAmount;
  }

  private static int sellingShopAllCalc(
      @NotNull final EconomyProvider eco, @NotNull final Shop shop, @NotNull final Player p) {

    int amount;
    final int shopHaveItems = shop.getRemainingStock();
    final int invHaveSpaces = Util.countSpace(new BukkitInventoryWrapper(p.getInventory()), shop);
    if (!shop.isUnlimited()) {
      amount = Math.min(shopHaveItems, invHaveSpaces);
    } else {
      // should check not having items but having empty slots, cause player is trying to buy
      // items from the shop.
      amount = invHaveSpaces;
    }
    // typed 'all', check if player has enough money than price * amount
    final double price = shop.getPrice();
    final QUser buyerQUser = QUserImpl.createFullFilled(p);
    final double interactorTaxRate =
        QuickShop.getInstance()
            .getShopManager()
            .taxManager()
            .provider()
            .calculateTax(shop, buyerQUser)
            .interactorRate();
    final double priceWithTax = CalculateUtil.multiply(price, 1 + interactorTaxRate);
    final double balance =
        eco.balance(buyerQUser, shop.bukkitLocation().getWorld().getName(), shop.getCurrency())
            .doubleValue();
    amount = Math.min(amount, (int) Math.floor(balance / priceWithTax));
    if (amount < 1) { // typed 'all' but the auto set amount is 0
      // when typed 'all' but player can't buy any items
      if (!shop.isUnlimited() && shopHaveItems < 1) {
        // but also the shop's stock is 0
        QuickShop.getInstance()
            .text()
            .of(
                p,
                "shop-stock-too-low",
                shop.getRemainingStock(),
                Util.getItemStackName(shop.getItem()))
            .send();
        return 0;
      } else {
        // when if player's inventory is full
        if (invHaveSpaces <= 0) {
          QuickShop.getInstance().text().of(p, "not-enough-space", invHaveSpaces).send();
          return 0;
        }
        QuickShop.getInstance()
            .text()
            .of(
                p,
                "you-cant-afford-to-buy",
                QuickShop.getInstance()
                    .getShopManager()
                    .format(priceWithTax, shop.bukkitLocation().getWorld(), shop.getCurrency()),
                QuickShop.getInstance()
                    .getShopManager()
                    .format(balance, shop.bukkitLocation().getWorld(), shop.getCurrency()))
            .send();
      }
      return 0;
    }
    return amount;
  }

  public static class PendingTransferTask {

    private final QUser from;
    private final QUser to;
    private final List<Shop> shops;

    public PendingTransferTask(final QUser from, final QUser to, final List<Shop> shops) {

      this.from = from;
      this.to = to;
      this.shops = shops;
    }

    public void cancel(final boolean sendMessage) {

      if (sendMessage) {
        QuickShop.getInstance().text().of(from, "transfer-rejected-fromside", to).send();
        QuickShop.getInstance().text().of(to, "transfer-rejected-toside", from).send();
      }
    }

    public void commit(final boolean sendMessage) {

      for (final Shop shop : shops) {
        QuickShop.folia()
            .getScheduler()
            .runAtLocation(
                shop.bukkitLocation(),
                task -> {
                  ShopOwnerEvent event = new ShopOwnerEvent(Phase.PRE, shop, shop.getOwner(), to);
                  event.callEvent();

                  event = event.clone(Phase.MAIN);
                  if (event.callCancellableEvent()) {
                    return;
                  }
                  shop.setOwner(event.updated());

                  if (QuickShop.getInstance()
                      .getConfig()
                      .getBoolean("shop.remove-perms-on-transfer", true)) {
                    shop.resetPermissions();
                  }

                  event = event.clone(Phase.POST);
                  event.callEvent();

                  if (sendMessage) {
                    QuickShop.getInstance()
                        .text()
                        .of(from, "transfer-accepted-fromside", event.updated())
                        .send();
                    QuickShop.getInstance()
                        .text()
                        .of(event.updated(), "transfer-accepted-toside", from)
                        .send();
                  }
                });
      }
    }

    public QUser getFrom() {

      return this.from;
    }

    public QUser getTo() {

      return this.to;
    }

    public List<Shop> getShops() {

      return this.shops;
    }

    @Override
    public boolean equals(final Object o) {

      if (o == this) return true;
      if (!(o instanceof ShopUtil.PendingTransferTask)) return false;
      final ShopUtil.PendingTransferTask other = (ShopUtil.PendingTransferTask) o;
      return Objects.equals(this.getFrom(), other.getFrom())
          && Objects.equals(this.getTo(), other.getTo())
          && Objects.equals(this.getShops(), other.getShops());
    }

    @Override
    public int hashCode() {

      return Objects.hash(this.getFrom(), this.getTo(), this.getShops());
    }

    @Override
    public String toString() {

      return "ShopUtil.PendingTransferTask(from="
          + this.getFrom()
          + ", to="
          + this.getTo()
          + ", shops="
          + this.getShops()
          + ")";
    }
  }
}
