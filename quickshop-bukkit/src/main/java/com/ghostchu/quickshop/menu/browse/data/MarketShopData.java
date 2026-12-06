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

/**
 * Immutable data snapshot describing a market shop entry for browsing or display.
 *
 * Captures the shop identifier, traded item, physical location, owner display name,
 * pricing information, shop capabilities, stock or space state, type identifiers,
 * and translation keys used to render the shop state in user interfaces.
 *
 * @author creatorfromhell
 * @since 6.3.0.5
 */
public record MarketShopData(long shopId, MarketItemData item, MarketLocationData location,
                             String ownerDisplay, double price, String formattedPrice,
                             boolean selling, boolean buying, boolean unlimited,
                             int stock, int space, int stackingAmount, String shopTypeIdentifier,
                             String tradingTranslationKey, String outOfStockTranslationKey,
                             String stateTranslationKey, boolean overrideShopTypeText) {

  public boolean stacking() {

    return stackingAmount > 1;
  }


  public boolean hasAvailability() {

    return unlimited || ((selling)? stock : space) > 0;
  }

  public int remaining() {

    return (unlimited)? -1 : ((selling)? stock : space);
  }

  public String effectiveTradingKey() {

    return (overrideShopTypeText)? stateTranslationKey : tradingTranslationKey;
  }
}
