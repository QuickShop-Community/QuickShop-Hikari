package com.ghostchu.quickshop.addon.discordsrv.message;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.event.economy.ShopSuccessPurchaseEvent;
import com.ghostchu.quickshop.api.event.management.ShopCreateEvent;
import com.ghostchu.quickshop.api.event.management.ShopDeleteEvent;
import com.ghostchu.quickshop.api.event.settings.type.ShopOwnerEvent;
import com.ghostchu.quickshop.api.event.settings.type.ShopPlayerGroupEvent;
import com.ghostchu.quickshop.api.event.settings.type.ShopPriceEvent;
import com.ghostchu.quickshop.api.obj.QUser;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.obj.QUserImpl;
import com.ghostchu.quickshop.util.Util;
import github.scarsz.discordsrv.dependencies.jda.api.entities.MessageEmbed;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.md_5.bungee.api.ChatColor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MessageFactory {

  private final QuickShop plugin;
  private final MessageManager messageManager;

  public MessageFactory(final QuickShop plugin, final MessageManager messageManager) {

    this.plugin = plugin;
    this.messageManager = messageManager;
  }

  @NotNull
  public MessageEmbed modShopCreated(@NotNull final ShopCreateEvent event) {

    final Shop shop = event.shop().get();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    return messageManager.getEmbedMessage("mod-shop-created", shop.getOwner(), placeHolders);
  }

  private @NotNull Map<String, String> applyPlaceHolders(
      @NotNull final Shop shop, @NotNull final Map<String, String> map) {

    return applyPlaceHolders(shop, map, null);
  }

  private @NotNull Map<String, String> applyPlaceHolders(
      @NotNull final Shop shop,
      @NotNull final Map<String, String> map,
      @Nullable final QUser langUser) {

    map.put("shop.name", ChatColor.stripColor(shop.getShopName()));
    map.put(
        "shop.owner.name",
        wrap(shop.ownerName(plugin.text().findRelativeLanguages(langUser, false))));
    map.put("shop.location.world", shop.bukkitLocation().getWorld().getName());
    map.put("shop.location.x", String.valueOf(shop.bukkitLocation().getBlockX()));
    map.put("shop.location.y", String.valueOf(shop.bukkitLocation().getBlockY()));
    map.put("shop.location.z", String.valueOf(shop.bukkitLocation().getBlockZ()));
    map.put("shop.location.id", String.valueOf(shop.getShopId()));
    final Component customName = Util.getItemCustomName(shop.getItem());
    if (customName != null) {
      map.put("shop.item.name", wrap(customName));
    } else {
      map.put("shop.item.name", CommonUtil.prettifyText(shop.getItem().getType().name()));
    }
    map.put("shop.item.amount", String.valueOf(shop.getItem().getAmount()));
    map.put("shop.item.material", shop.getItem().getType().name());
    map.put("shop.owner.currency", shop.getCurrency());
    // map.put("shop.remaining-space", String.valueOf(shop.getRemainingSpace()));
    // map.put("shop.remaining-stock", String.valueOf(shop.getRemainingStock()));
    map.put("shop.stacking-amount", String.valueOf(shop.getShopStackingAmount()));
    map.put("shop.unlimited", String.valueOf(shop.isUnlimited()));
    if (shop.getShopName() != null) {
      map.put("shop.display-name", shop.getShopName());
    } else {
      // world, x, y, z
      map.put(
          "shop.display-name",
          String.format(
              "%s %s, %s, %s",
              shop.bukkitLocation().getWorld().getName(),
              shop.bukkitLocation().getBlockX(),
              shop.bukkitLocation().getBlockY(),
              shop.bukkitLocation().getBlockZ()));
    }
    map.put("shop.type", shop.shopType().identifier());
    return map;
  }

  private String wrap(@NotNull final Component component) {

    return wrap(component, Collections.emptyMap());
  }

  private String wrap(
      @NotNull Component component, @NotNull final Map<String, String> placeholders) {

    for (final Map.Entry<String, String> entry : placeholders.entrySet()) {
      component =
          component.replaceText(
              b -> b.matchLiteral("%%" + entry.getKey() + "%%").replacement(entry.getValue()));
    }
    return PlainTextComponentSerializer.plainText().serialize(component);
  }

  @NotNull
  public MessageEmbed modShopRemoved(@NotNull final ShopDeleteEvent event) {

    final Shop shop = event.shop().get();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put("delete.reason", "N/A unsupported yet");
    return messageManager.getEmbedMessage("mod-remove-shop", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed shopPurchasedSelf(@NotNull final ShopSuccessPurchaseEvent event) {

    final Shop shop = event.getShop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    applyPlaceHoldersForPurchaseEvent(placeHolders, event.getPurchaser(), event);
    if (shop.isSelling()) {
      return messageManager.getEmbedMessage("bought-from-your-shop", shop.getOwner(), placeHolders);
    } else {
      return messageManager.getEmbedMessage("sold-to-your-shop", shop.getOwner(), placeHolders);
    }
  }

  @NotNull
  private Map<String, String> applyPlaceHoldersForPurchaseEvent(
      @NotNull final Map<String, String> placeHolders,
      @Nullable final QUser langUser,
      @NotNull final ShopSuccessPurchaseEvent event) {

    final Shop shop = event.getShop();
    placeHolders.put("purchase.uuid", event.getPurchaser().toString());
    placeHolders.put("purchase.name", getPlayerName(langUser));
    //noinspection DataFlowIssue
    placeHolders.put("purchase.world", shop.bukkitLocation().getWorld().getName());
    placeHolders.put("purchase.amount", String.valueOf(event.getAmount()));
    final double balance = shop.isSelling() ? event.getBalance() : event.getBalanceWithoutTax();
    placeHolders.put("purchase.balance", String.valueOf(balance));
    placeHolders.put(
        "purchase.balance-formatted", purgeColors(plugin.getShopManager().format(balance, shop)));
    placeHolders.put("purchase.taxes", String.valueOf(event.getTax()));
    placeHolders.put(
        "purchase.taxes-formatted",
        purgeColors(plugin.getShopManager().format(event.getTax(), shop)));
    return placeHolders;
  }

  private String getPlayerName(final QUser uuid) {

    if (uuid == null) {
      return "Unknown";
    }
    return uuid.getDisplay();
  }

  @NotNull
  private String purgeColors(@NotNull final String text) {

    final String purged = org.bukkit.ChatColor.stripColor(text);
    return ChatColor.stripColor(purged);
  }

  @NotNull
  public MessageEmbed shopOutOfSpace(@NotNull final ShopSuccessPurchaseEvent event) {

    final Shop shop = event.getShop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    applyPlaceHoldersForPurchaseEvent(placeHolders, event.getPurchaser(), event);
    return messageManager.getEmbedMessage("out-of-space", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed shopOutOfStock(@NotNull final ShopSuccessPurchaseEvent event) {

    final Shop shop = event.getShop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    applyPlaceHoldersForPurchaseEvent(placeHolders, event.getPurchaser(), event);
    return messageManager.getEmbedMessage("out-of-stock", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed modShopPurchase(@NotNull final ShopSuccessPurchaseEvent event) {

    final Shop shop = event.getShop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    applyPlaceHoldersForPurchaseEvent(placeHolders, event.getPurchaser(), event);
    return messageManager.getEmbedMessage("mod-shop-purchase", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed shopTransferToYou(@NotNull final ShopOwnerEvent event) {

    final Shop shop = event.shop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put("transfer.from", getPlayerName(event.old()));
    placeHolders.put("transfer.to", getPlayerName(event.updated()));
    return messageManager.getEmbedMessage("shop-transfer-to-you", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed modShopTransfer(@NotNull final ShopOwnerEvent event) {

    final Shop shop = event.shop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put("transfer.from", getPlayerName(event.old()));
    placeHolders.put("transfer.to", getPlayerName(event.updated()));
    return messageManager.getEmbedMessage("mod-shop-transfer", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed priceChanged(@NotNull final ShopPriceEvent event) {

    final Shop shop = event.shop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put("change-price.from", String.valueOf(event.old()));
    placeHolders.put("change-price.to", String.valueOf(event.updated()));
    return messageManager.getEmbedMessage("shop-price-changed", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed modPriceChanged(@NotNull final ShopPriceEvent event) {

    final Shop shop = event.shop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put("change-price.from", String.valueOf(event.old()));
    placeHolders.put("change-price.to", String.valueOf(event.updated()));
    return messageManager.getEmbedMessage("mod-shop-price-changed", shop.getOwner(), placeHolders);
  }

  @NotNull
  public MessageEmbed shopPermissionChanged(@NotNull final ShopPlayerGroupEvent event) {

    final Shop shop = event.shop();
    final Map<String, String> placeHolders = applyPlaceHolders(shop, new HashMap<>());
    placeHolders.put(
        "change-permission.player",
        getPlayerName(QUserImpl.createSync(plugin.getPlayerFinder(), event.player())));
    placeHolders.put("change-permission.from-group", event.old());
    placeHolders.put("change-permission.to-group", event.updated());
    final List<String> oldPermissions =
        plugin.getShopPermissionManager().getGroupPermissions(event.old());
    final List<String> newPermissions =
        new ArrayList<>(plugin.getShopPermissionManager().getGroupPermissions(event.updated()));
    newPermissions.removeAll(oldPermissions);
    final StringJoiner builder = new StringJoiner("\n");
    if (newPermissions.isEmpty()) {
      builder.add("N/A");
    } else {
      newPermissions.forEach(builder::add);
    }
    placeHolders.put("change-permission.perms-list", builder.toString());
    return messageManager.getEmbedMessage("shop-permission-changed", shop.getOwner(), placeHolders);
  }
}
