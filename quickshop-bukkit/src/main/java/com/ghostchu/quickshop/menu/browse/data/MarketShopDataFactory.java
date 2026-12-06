package com.ghostchu.quickshop.menu.browse.data;
/*
 * QuickShop-Hikari
 * Copyright (C) 2026 Daniel "creatorfromhell" Vidmar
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

import com.ghostchu.quickshop.api.shop.IShopType;
import com.ghostchu.quickshop.api.shop.Shop;
import com.ghostchu.quickshop.api.shop.state.ShopState;
import com.ghostchu.quickshop.common.util.CommonUtil;
import com.ghostchu.quickshop.menu.browse.MarketUtils;
import com.ghostchu.quickshop.util.Util;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Utility factory for creating {@link MarketShopData} snapshots from shop instances.
 *
 * Captured data includes the shop item, display names, location, owner display,
 * price information, trading direction, availability values, stacking amount,
 * shop type metadata, and current shop state metadata.
 *
 * The produced data represents the shop state at the time of capture and is not
 * automatically updated when the source shop changes.
 *
 * @author creatorfromhell
 * @since 6.3.0.5
 */
public final class MarketShopDataFactory {

  private MarketShopDataFactory() {

  }

  public static MarketShopData capture(final Shop<?, ?> shop) {

    final ItemStack item = shop.getItem().clone();
    final ItemMeta meta = item.getItemMeta();
    final String materialName = CommonUtil.prettifyText(item.getType().name());
    final String customName = (meta != null && meta.hasDisplayName())? meta.getDisplayName() : "";
    final String displayName = (meta != null && meta.hasDisplayName())? customName : materialName;
    final MarketItemData itemData = new MarketItemData(item.getType(),
                                                       materialName,
                                                       displayName,
                                                       Util.getItemStackName(item),
                                                       item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' '),
                                                       materialName.toLowerCase(Locale.ROOT), customName.toLowerCase(Locale.ROOT), item);

    final Location location = shop.bukkitLocation();
    final World world = location.getWorld();
    final String worldName = (world == null)? "Unknown" : world.getName();
    final MarketLocationData locationData = new MarketLocationData((world == null)? null : world.getUID(), worldName, location.getBlockX(), location.getBlockY(), location.getBlockZ());
    final IShopType type = shop.shopType();
    final ShopState state = shop.shopState();

    return new MarketShopData(shop.getShopId(), itemData, locationData, shop.getOwner().getDisplay(),
            shop.getPrice(), shop.format(worldName, shop.getCurrency()), shop.isSelling(), shop.isBuying(),
            shop.isUnlimited(), MarketUtils.getStockFromCache(shop), MarketUtils.getSpaceFromCache(shop),
            shop.getShopStackingAmount(), type.identifier(),
            (shop.isStackingShop())? type.stackTradingTranslationKey() : type.tradingTranslationKey(),
            type.outOfStockTranslationKey(), state.translationKey(), state.overrideShopTypeText());
  }

  public static List<MarketShopData> captureAll(final Iterable<? extends Shop> shops) {

    final List<MarketShopData> result = new ArrayList<>();
    for(final Shop<?, ?> shop : shops) {

      result.add(capture(shop));
    }
    return List.copyOf(result);
  }
}
