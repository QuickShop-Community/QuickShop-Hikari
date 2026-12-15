package com.ghostchu.quickshop.shop.display.virtual.packet;

/*
 * QuickShop-Hikari
 * Copyright (C) 2025 Daniel "creatorfromhell" Vidmar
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

import com.ghostchu.quickshop.api.shop.display.PacketFactory;
import com.ghostchu.quickshop.api.shop.display.PacketHandler;
import com.ghostchu.quickshop.shop.display.virtual.packet.packetevents.PacketFactoryv1_20;
import com.ghostchu.quickshop.shop.display.virtual.packet.packetevents.PacketFactoryv1_21;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import java.util.HashMap;
import java.util.Map;

/**
 * PacketEventsHandler
 *
 * @author creatorfromhell
 * @since 6.2.0.9
 */
public class PacketEventsHandler implements PacketHandler<PacketEventsAPI<?>> {

  protected static PacketEventsHandler instance;
  protected final Map<String, PacketFactory<?>> factories = new HashMap<>();
  protected PacketEventsAPI<?> eventsAPI;

  public PacketEventsHandler() {

    instance = this;
  }

  public static PacketEventsHandler instance() {

    return instance;
  }

  /**
   * Retrieves a map of PacketFactory instances keyed by the game version supported.
   *
   * @return Map of PacketFactory instances where keys are the game version supported.
   */
  @Override
  public Map<String, PacketFactory<?>> factories() {

    return factories;
  }

  /**
   * Retrieves the identifier for the PacketHandler.
   *
   * @return The identifier for the PacketHandler.
   */
  @Override
  public String identifier() {

    return "packetevents";
  }

  /**
   * Retrieves the name of the plugin.
   *
   * @return The name of the plugin as a String.
   */
  @Override
  public String pluginName() {

    return "packetevents";
  }

  /** Initializes the object or resource. */
  @Override
  public void initialize() {

    eventsAPI = PacketEvents.getAPI();

    final PacketFactoryv1_20 oneTwenty = new PacketFactoryv1_20();
    factories.put("1.20.1", oneTwenty);
    factories.put("1.20.2", oneTwenty);
    factories.put("1.20.3", oneTwenty);
    factories.put("1.20.4", oneTwenty);

    final PacketFactoryv1_21 oneTwentyOne = new PacketFactoryv1_21();
    factories.put("1.20.5", oneTwentyOne);
    factories.put("1.20.6", oneTwentyOne);
    factories.put("1.21", oneTwentyOne);
    factories.put("1.21.1", oneTwentyOne);
    factories.put("1.21.2", oneTwentyOne);
    factories.put("1.21.3", oneTwentyOne);
    factories.put("1.21.4", oneTwentyOne);
    factories.put("1.21.5", oneTwentyOne);
    factories.put("1.21.6", oneTwentyOne);
    factories.put("1.21.7", oneTwentyOne);
    factories.put("1.21.8", oneTwentyOne);
    factories.put("1.21.9", oneTwentyOne);
    factories.put("1.21.10", oneTwentyOne);
    factories.put("1.21.11", oneTwentyOne);
    factories.put("26.1", oneTwentyOne);
    factories.put("26.2", oneTwentyOne);
    factories.put("26.3", oneTwentyOne);
  }

  @Override
  public PacketEventsAPI<?> internal() {

    return eventsAPI;
  }

  @Override
  public org.bukkit.inventory.ItemStack filterEnchantments(
      final org.bukkit.inventory.ItemStack itemStack) {

    final org.bukkit.inventory.ItemStack cloned = itemStack.asOne();
    if (cloned.getEnchantments().isEmpty()) return cloned;

    final int count = cloned.getEnchantments().size();
    boolean removed = false;

    for (final org.bukkit.enchantments.Enchantment e :
        new java.util.ArrayList<>(cloned.getEnchantments().keySet())) {

      if (com.github.retrooper.packetevents.protocol.item.enchantment.type.EnchantmentTypes
              .getRegistry()
              .getByName(e.key().asString())
          == null) {
        cloned.removeEnchantment(e);
        removed = true;
      }
    }

    if (count == 1 && removed)
      cloned.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.UNBREAKING, 1);
    return cloned;
  }
}
