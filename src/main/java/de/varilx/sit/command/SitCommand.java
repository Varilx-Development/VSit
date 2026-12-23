package de.varilx.sit.command;

import com.mojang.brigadier.Command;
import de.varilx.BaseAPI;
import de.varilx.configuration.VaxConfiguration;
import de.varilx.sit.VSit;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.concurrent.CompletableFuture;

public class SitCommand {

    public SitCommand(VSit plugin) {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(
                    Commands.literal("sit")
                            .requires(ctx -> ctx.getSender().hasPermission("vsit.sit") || ctx.getSender().hasPermission("vsit.reload"))
                            .executes(ctx -> {
                                if (!(ctx.getSource().getSender() instanceof Player player)) {
                                    return 0;
                                }
                                if (!player.hasPermission("vsit.sit")) {
                                    return 0;
                                }

                                VaxConfiguration configuration = BaseAPI.get().getConfiguration();
                                if (!configuration.getBoolean("enabled")) {
                                    return 0;
                                }
                                if (configuration.getStringList("blocks.blocked-worlds").contains(player.getWorld().getName())) {
                                    return 0;
                                }
                                if (configuration.getBoolean("blocks.require-empty-hand") && !player.getInventory().getItemInMainHand().isEmpty()) {
                                    plugin.sendMessage(player, "commands.sit.empty-hand-required");
                                    return 0;
                                }

                                Block blockBelow = getBlockBelow(player);
                                if (blockBelow == null) {
                                    plugin.sendMessage(player, "commands.sit.no-block");
                                    return 0;
                                }

                                boolean isSpecialBlock = false;
                                boolean seated = false;
                                for (String block : configuration.getStringList("blocks.blocks")) {
                                    if (blockBelow.getType().name().toLowerCase().contains(block.toLowerCase())) {
                                        seated = plugin.sitDown(player, blockBelow, false);
                                        isSpecialBlock = true;
                                        break;
                                    }
                                }

                                if (!isSpecialBlock) {
                                    seated = plugin.sitDown(player, blockBelow, true);
                                }

                                if (seated) {
                                    plugin.sendMessage(player, "commands.sit.success");
                                    return Command.SINGLE_SUCCESS;
                                }
                                return 0;
                            })
                            .then(Commands.literal("toggle")
                                    .requires(ctx -> ctx.getSender() instanceof Player && ctx.getSender().hasPermission("vsit.toggle"))
                                    .executes(ctx -> {
                                        Player player = (Player) ctx.getSource().getSender();
                                        if (player.getPersistentDataContainer().getOrDefault(plugin.getSitBlockedKey(), PersistentDataType.BOOLEAN, false)) {
                                            player.getPersistentDataContainer().set(plugin.getSitBlockedKey(), PersistentDataType.BOOLEAN, false);
                                            plugin.sendMessage(player, "commands.toggle.enabled");
                                        } else {
                                            player.getPersistentDataContainer().set(plugin.getSitBlockedKey(), PersistentDataType.BOOLEAN, true);
                                            plugin.sendMessage(player, "commands.toggle.disabled");
                                        }
                                        return Command.SINGLE_SUCCESS;
                                    })
                            )
                            .then(Commands.literal("reload")
                                    .requires(ctx -> ctx.getSender().hasPermission("vsit.reload"))
                                    .executes(ctx -> {
                                        CompletableFuture.runAsync(() -> {
                                            VaxConfiguration config = BaseAPI.get().getConfiguration();
                                            if (config != null) config.reload();
                                            VaxConfiguration dbConfig = BaseAPI.get().getDatabaseConfiguration();
                                            if (dbConfig != null) dbConfig.reload();
                                            VaxConfiguration langConfig = BaseAPI.get().getCurrentLanguageConfiguration();
                                            if (langConfig != null) langConfig.reload();
                                            plugin.sendMessage(ctx.getSource().getSender(), "commands.reload");
                                        });
                                        return Command.SINGLE_SUCCESS;
                                    })
                            )
                            .build()
            );
        });
    }

    public static Block getBlockBelow(Player player) {
        Location location = player.getLocation();

        for (int y = location.getBlockY(); y > location.getBlockY() - 5; y--) {
            Location checkLocation = new Location(
                    location.getWorld(),
                    location.getBlockX(),
                    y,
                    location.getBlockZ()
            );

            Block block = checkLocation.getBlock();

            if (!block.getType().isCollidable()) continue;
            if (!block.getType().isAir()) return block;
        }

        return null;
    }
}
