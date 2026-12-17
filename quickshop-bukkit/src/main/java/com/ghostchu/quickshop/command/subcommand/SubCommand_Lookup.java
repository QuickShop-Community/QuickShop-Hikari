package com.ghostchu.quickshop.command.subcommand;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import com.ghostchu.quickshop.util.ItemMarker;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SubCommand_Lookup implements CommandHandler<Player> {

  private final QuickShop plugin;

  public SubCommand_Lookup(final QuickShop plugin) {

    this.plugin = plugin;
  }

  @Override
  public void onCommand(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    final ItemStack item = sender.getInventory().getItemInMainHand();
    if (parser.getArgs().isEmpty()) {
      plugin
          .text()
          .of(sender, "command-incorrect", "/quickshop lookup <create/remove/test> <name>")
          .send();
      return;
    }

    if (parser.getArgs().size() == 1) {
      if ("test".equals(parser.getArgs().getFirst().toLowerCase(Locale.ROOT))) {
        if (sender.getInventory().getItemInMainHand().getType().isAir()) {
          plugin.text().of(sender, "no-anythings-in-your-hand").send();
          return;
        }
        final String name = plugin.getItemMarker().get(item);
        if (name == null) {
          plugin.text().of(sender, "lookup-item-test-not-found").send();
        } else {
          plugin.text().of(sender, "lookup-item-test-found", name).send();
        }
        return;
      }
      plugin
          .text()
          .of(sender, "command-incorrect", "/quickshop lookup <create/remove/test> <name>")
          .send();
      return;
    }
    final String itemRefName = parser.getArgs().get(1);
    switch (parser.getArgs().getFirst().toLowerCase(Locale.ROOT)) {
      case "create" -> {
        if (sender.getInventory().getItemInMainHand().getType().isAir()) {
          plugin.text().of(sender, "no-anythings-in-your-hand").send();
          return;
        }

        final ItemMarker.OperationResult result = plugin.getItemMarker().save(itemRefName, item);
        switch (result) {
          case SUCCESS -> plugin.text().of(sender, "lookup-item-created", itemRefName).send();
          case REGEXP_FAILURE ->
              plugin
                  .text()
                  .of(
                      sender,
                      "lookup-item-name-regex",
                      ItemMarker.getNameRegExp(),
                      parser.getArgs().get(1))
                  .send();
          case NAME_CONFLICT -> plugin.text().of(sender, "lookup-item-exists", itemRefName).send();
          default -> plugin.text().of(sender, "internal-error", itemRefName).send();
        }
      }
      case "remove" -> {
        final ItemMarker.OperationResult result = plugin.getItemMarker().remove(itemRefName);
        switch (result) {
          case SUCCESS -> plugin.text().of(sender, "lookup-item-removed", itemRefName).send();
          case NOT_EXISTS -> plugin.text().of(sender, "lookup-item-not-found", itemRefName).send();
          default -> plugin.text().of(sender, "internal-error", itemRefName).send();
        }
      }
      default ->
          plugin
              .text()
              .of(sender, "command-incorrect", "/quickshop lookup <create/remove/test> <name>")
              .send();
    }
  }

  @Override
  public @Nullable List<String> onTabComplete(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().size() == 1) {
      return Arrays.asList("create", "remove", "test");
    }
    if (parser.getArgs().size() > 1) {
      if ("remove".equalsIgnoreCase(parser.getArgs().getFirst())) {
        return plugin.getItemMarker().getRegisteredItems();
      }
    }
    return Collections.emptyList();
  }
}
