package com.ghostchu.quickshop.api.registry.builtin.itemexpression;

import com.ghostchu.quickshop.api.registry.PrefixAlreadyRegisteredException;
import com.ghostchu.quickshop.api.registry.Registry;
import java.util.Set;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public interface ItemExpressionRegistry extends Registry {

  Set<ItemExpressionHandler> getHandlers();

  boolean match(ItemStack stack, String expression);

  void registerHandler(ItemExpressionHandler handler) throws PrefixAlreadyRegisteredException;

  boolean registerHandlerSafely(ItemExpressionHandler handler);

  void unregisterHandler(ItemExpressionHandler handler);

  void unregisterHandler(String prefix);

  void unregisterHandlers(Plugin plugin);
}
