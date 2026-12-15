package com.ghostchu.quickshop.command.subcommand;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.api.event.display.ItemPreviewComponentPrePopulateEvent;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.permission.BuiltInShopPermission;
import com.ghostchu.quickshop.util.MsgUtil;
import com.ghostchu.quickshop.util.Util;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.NumberConversions;
import org.jetbrains.annotations.NotNull;

public class SubCommand_Find implements CommandHandler<Player> {

  private final QuickShop plugin;

  public SubCommand_Find(final QuickShop plugin) {

    this.plugin = plugin;
  }

  @Override
  public void onCommand(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().isEmpty()) {
      plugin.text().of(sender, "command.no-type-given").send();
      return;
    }

    // cooldown to prevent data abuse.
    final UUID uuid = sender.getUniqueId();
    final long cooldown = plugin.getShopManager().findCooldown().getOrDefault(uuid, 0L);
    if (cooldown != 0L && cooldown > System.currentTimeMillis()) {
      return;
    }
    plugin
        .getShopManager()
        .findCooldown()
        .put(
            uuid,
            System.currentTimeMillis()
                + plugin.getConfig().getLong("shop.finding.cooldown", 20L) * 1000);

    final Location loc = sender.getLocation();

    // Combing command args
    final StringBuilder sb = new StringBuilder(parser.getArgs().getFirst());
    for (int i = 1; i < parser.getArgs().size(); i++) {
      sb.append("_").append(parser.getArgs().get(i));
    }

    final String lookFor = sb.toString().toLowerCase(Locale.ROOT);

    final StringBuilder originLookForSb = new StringBuilder(parser.getArgs().getFirst());
    for (int i = 1; i < parser.getArgs().size(); i++) {
      originLookForSb.append(" ").append(parser.getArgs().get(i));
    }
    final String originLookFor = originLookForSb.toString();
    final double maxDistanceSquared =
        NumberConversions.square(plugin.getConfig().getInt("shop.finding.distance"));
    final boolean usingOldLogic = plugin.getConfig().getBoolean("shop.finding.oldLogic");
    final int shopLimit = usingOldLogic ? 1 : plugin.getConfig().getInt("shop.finding.limit");
    final boolean allShops = plugin.getConfig().getBoolean("shop.finding.all");
    final boolean global = plugin.getConfig().getBoolean("shop.finding.global", false);
    final boolean excludeOutOfStock =
        plugin.getConfig().getBoolean("shop.finding.exclude-out-of-stock");

    // Rewrite by Ghost_chu - Use vector to replace old chunks finding.

    final Map<Shop, Double> aroundShops = new HashMap<>();

    // Choose finding source
    final Collection<Shop> scanPool;
    if (allShops) {
      scanPool = plugin.getShopManager().getAllShops();
    } else {
      scanPool = plugin.getShopManager().getLoadedShops();
    }

    final boolean canSearchOther = plugin.perm().hasPermission(sender, "quickshop.other.search");

    // Calc distance between player and shop
    for (final Shop shop : scanPool) {
      if (!Objects.equals(shop.bukkitLocation().getWorld(), loc.getWorld())) {
        continue;
      }
      if (aroundShops.size() == shopLimit) {
        break;
      }
      final Location shopLocation = shop.bukkitLocation();
      final double distanceSquared = shopLocation.distanceSquared(loc);
      // Check distance
      if (distanceSquared <= maxDistanceSquared || global) {
        if (!shop.playerAuthorize(sender.getUniqueId(), BuiltInShopPermission.SEARCH)
            && !canSearchOther) {
          continue;
        }
        // Collect valid shop that trading items we want
        if (!ChatColor.stripColor(
                    LegacyComponentSerializer.legacySection()
                        .serialize(Util.getItemStackName(shop.getItem())))
                .toLowerCase(Locale.ROOT)
                .contains(lookFor)
            && !shop.getItem().getType().name().toLowerCase(Locale.ROOT).contains(lookFor)
            && !Util.findStringInList(Util.getEnchantsForItemStack(shop.getItem()), lookFor)
            && plugin.getItemMarker().get(originLookFor) == null) {
          continue;
        }
        if (excludeOutOfStock) {
          if ((shop.isSelling() && shop.getRemainingStock() == 0)
              || (shop.isBuying() && shop.getRemainingSpace() == 0)) {
            continue;
          }
        }
        aroundShops.put(shop, Math.sqrt(distanceSquared));
      }
    }
    // Check if no shops found
    if (aroundShops.isEmpty()) {
      plugin.text().of(sender, "no-nearby-shop", lookFor).send();
      return;
    }

    // Okay now all shops is our wanted shop in Map
    final List<Map.Entry<Shop, Double>> sortedShops =
        aroundShops.entrySet().stream()
            .sorted(Map.Entry.<Shop, Double>comparingByValue(Double::compare).reversed())
            .toList();

    // Function
    if (usingOldLogic) {

      final Map.Entry<Shop, Double> closest = sortedShops.getFirst();
      final Location lookAt = closest.getKey().bukkitLocation().clone().add(0.5, 0.5, 0.5);
      sender.teleportAsync(
          Util.lookAt(sender.getEyeLocation(), lookAt).add(0, -1.62, 0),
          PlayerTeleportEvent.TeleportCause.UNKNOWN);

      plugin.text().of(sender, "nearby-shop-this-way", closest.getValue().intValue()).send();
    } else {
      plugin.text().of(sender, "nearby-shop-header", lookFor).send();
      for (final Map.Entry<Shop, Double> shopDoubleEntry : sortedShops) {

        final Shop shop = shopDoubleEntry.getKey();
        final Location location = shop.bukkitLocation();
        ItemStack previewItemStack = shop.getItem().clone();

        final ItemPreviewComponentPrePopulateEvent previewComponentPrePopulateEvent =
            new ItemPreviewComponentPrePopulateEvent(previewItemStack, sender);

        previewComponentPrePopulateEvent.callEvent();
        previewItemStack = previewComponentPrePopulateEvent.getItemStack();

        Component entryComponent =
            plugin
                .text()
                .of(
                    sender,
                    "nearby-shop-entry",
                    shop.getSignText(plugin.text().findRelativeLanguages(sender)).get(1),
                    shop.getSignText(plugin.text().findRelativeLanguages(sender)).get(3),
                    location.getBlockX(),
                    location.getBlockY(),
                    location.getBlockZ(),
                    shopDoubleEntry.getValue().intValue())
                .forLocale();
        entryComponent = plugin.platform().setItemStackHoverEvent(entryComponent, previewItemStack);
        MsgUtil.sendDirectMessage(sender, entryComponent);
      }
    }
  }
}
