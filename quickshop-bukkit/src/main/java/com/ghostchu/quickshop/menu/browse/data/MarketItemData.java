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

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import java.util.Locale;

/**
 * Immutable data snapshot describing an item available in the market browser.
 *
 * Stores the item's material identity, display names, searchable normalized text,
 * display component, and a defensive copy of the template item stack used for
 * rendering or comparison.
 *
 * The template item stack is cloned during construction and whenever accessed,
 * preventing external mutation from changing the stored snapshot.
 *
 * @author creatorfromhell
 * @since 6.3.0.5
 */
public record MarketItemData(Material material, String materialName, String displayName,
                             Component displayComponent, String searchableMaterial,
                             String searchablePrettyName, String searchableDisplayName,
                             ItemStack template) {

  @Override
  public ItemStack template() {

    return template;
  }

  public String materialKey() {

    return material.key().asString();
  }

  public boolean matchesSearch(final String query) {

    final String normalized = query.trim().toLowerCase(Locale.ROOT);
    return searchableMaterial.contains(normalized)
           || searchablePrettyName.contains(normalized)
           || searchableDisplayName.contains(normalized);
  }
}
