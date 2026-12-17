package com.ghostchu.quickshop.command.subcommand;

import com.ghostchu.quickshop.QuickShop;
import com.ghostchu.quickshop.api.command.CommandHandler;
import com.ghostchu.quickshop.api.command.CommandParser;
import java.util.Collections;
import java.util.List;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class SubCommand_Amount implements CommandHandler<Player> {

  private final QuickShop plugin;

  public SubCommand_Amount(final QuickShop plugin) {

    this.plugin = plugin;
  }

  @Override
  public void onCommand(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    if (parser.getArgs().isEmpty()) {
      plugin.text().of(sender, "command.wrong-args").send();
      return;
    }

    if (!plugin.getShopManager().getInteractiveManager().containsKey(sender.getUniqueId())) {
      plugin.text().of(sender, "no-pending-action").send();
      return;
    }

    plugin.getShopManager().handleChat(sender, parser.getArgs().getFirst());
  }

  @NotNull
  @Override
  public List<String> onTabComplete(
      @NotNull final Player sender,
      @NotNull final String commandLabel,
      @NotNull final CommandParser parser) {

    return parser.getArgs().size() == 1
        ? Collections.singletonList(plugin.text().of(sender, "tabcomplete.amount").legacy())
        : Collections.emptyList();
  }
}
