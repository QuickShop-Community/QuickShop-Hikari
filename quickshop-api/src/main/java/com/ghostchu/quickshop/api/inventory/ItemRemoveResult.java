package com.ghostchu.quickshop.api.inventory;

import java.util.Map;
import org.bukkit.inventory.ItemStack;

public record ItemRemoveResult(
    Map<Integer, ItemStack> leftovers, Map<Integer, ItemStack> removed) {}
