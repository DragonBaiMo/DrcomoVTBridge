package cn.drcomo.vtp.command;

import cn.drcomo.vtp.DrcomoVTP;
import cn.drcomo.vtp.config.ConfigManager;
import cn.drcomo.vtp.config.LangManager;
import cn.drcomo.vtp.transfer.ActionType;
import cn.drcomo.vtp.transfer.TransferResult;
import cn.drcomo.vtp.transfer.TransferService;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.velocitypowered.api.command.BrigadierCommand;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.permission.Tristate;
import com.velocitypowered.api.proxy.ConsoleCommandSource;
import com.velocitypowered.api.proxy.Player;

import java.util.List;
import java.util.Optional;

/**
 * Main command handler for DrcomoVTP
 * Implements BrigadierCommand for Velocity 3.x
 */
public class VtpCommand {

    // Hardcoded permission nodes
    private static final String PERM_BASE = "drcomovtp.admin";
    private static final String PERM_TP = "drcomovtp.tp";
    private static final String PERM_HERE = "drcomovtp.here";
    private static final String PERM_WHERE = "drcomovtp.where";
    private static final String PERM_RELOAD = "drcomovtp.reload";
    private static final String PERM_DEBUG = "drcomovtp.debug";

    private VtpCommand() {
        // Static factory only
    }

    /**
     * Create the BrigadierCommand for registration
     * @param plugin the plugin instance
     * @return the configured BrigadierCommand
     */
    public static BrigadierCommand createCommand(DrcomoVTP plugin) {
        LangManager lang = plugin.getLangManager();

        // Build command tree
        // NOTE: Do NOT use requires() for permission checks on subcommands!
        // Using requires() causes Brigadier to hide nodes from clients without permission,
        // making the command tree appear incomplete and causing client-side syntax errors.
        // Instead, check permissions inside the execute handlers.
        LiteralCommandNode<CommandSource> rootNode = LiteralArgumentBuilder
                .<CommandSource>literal("drcomovtp")

                // /drcomovtp tp <player>
                .then(LiteralArgumentBuilder.<CommandSource>literal("tp")
                        .then(RequiredArgumentBuilder.<CommandSource, String>argument("player", StringArgumentType.word())
                                .suggests(new CompletionProvider(plugin))
                                .executes(ctx -> executeTp(ctx, plugin))))

                // /drcomovtp here <player>
                .then(LiteralArgumentBuilder.<CommandSource>literal("here")
                        .then(RequiredArgumentBuilder.<CommandSource, String>argument("player", StringArgumentType.word())
                                .suggests(new CompletionProvider(plugin))
                                .executes(ctx -> executeHere(ctx, plugin))))

                // /drcomovtp where <player>
                .then(LiteralArgumentBuilder.<CommandSource>literal("where")
                        .then(RequiredArgumentBuilder.<CommandSource, String>argument("player", StringArgumentType.word())
                                .suggests(new CompletionProvider(plugin))
                                .executes(ctx -> executeWhere(ctx, plugin))))

                // /drcomovtp reload
                .then(LiteralArgumentBuilder.<CommandSource>literal("reload")
                        .executes(ctx -> executeReload(ctx, plugin)))

                // /drcomovtp debug [level]
                .then(LiteralArgumentBuilder.<CommandSource>literal("debug")
                        .executes(ctx -> executeDebugShow(ctx, plugin))
                        .then(RequiredArgumentBuilder.<CommandSource, String>argument("level", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (String level : List.of("OFF", "ERROR", "WARN", "INFO", "DEBUG", "TRACE")) {
                                        if (level.toLowerCase().startsWith(builder.getRemainingLowerCase())) {
                                            builder.suggest(level);
                                        }
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> executeDebugSet(ctx, plugin))))

                // Root command (show usage)
                .executes(ctx -> {
                    ctx.getSource().sendMessage(lang.get("command.usage"));
                    return Command.SINGLE_SUCCESS;
                })
                .build();

        return new BrigadierCommand(rootNode);
    }

    /**
     * Check if the source has the specified permission.
     * - Console: always allowed
     * - Player with permission TRUE: allowed
     * - Player with permission FALSE or UNDEFINED: denied (must configure in LuckPerms)
     */
    private static boolean hasPermission(CommandSource source, String permission) {
        // Console always has permission
        if (source instanceof ConsoleCommandSource) {
            return true;
        }

        // Check specific permission
        if (source.getPermissionValue(permission) == Tristate.TRUE) {
            return true;
        }

        // Check base admin permission as fallback
        if (source.getPermissionValue(PERM_BASE) == Tristate.TRUE) {
            return true;
        }

        // Default deny
        return false;
    }

    /**
     * Execute /drcomovtp tp <player>
     */
    private static int executeTp(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();

        // Check permission
        if (!hasPermission(source, PERM_TP)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        // Must be a player
        if (!(source instanceof Player admin)) {
            source.sendMessage(lang.get("command.player_only"));
            return Command.SINGLE_SUCCESS;
        }

        String targetName = StringArgumentType.getString(ctx, "player");

        // Find target player
        Optional<Player> targetOpt = plugin.getServer().getPlayer(targetName);
        if (targetOpt.isEmpty()) {
            source.sendMessage(lang.get("player.not_found", targetName));
            return Command.SINGLE_SUCCESS;
        }

        Player target = targetOpt.get();

        // Check self-teleport
        if (admin.getUniqueId().equals(target.getUniqueId())) {
            source.sendMessage(lang.get("player.same_player"));
            return Command.SINGLE_SUCCESS;
        }

        // Check if target is protected
        if (isProtected(target, plugin)) {
            source.sendMessage(lang.get("player.is_protected", target.getUsername()));
            return Command.SINGLE_SUCCESS;
        }

        // Send starting message
        source.sendMessage(lang.get("tp.start", target.getUsername()));

        // Start transfer
        TransferService service = plugin.getTransferService();
        service.startTransfer(ActionType.TP_ADMIN_TO_TARGET, admin, target)
                .thenAccept(result -> {
                    if (result.isSuccess()) {
                        admin.sendMessage(lang.get("tp.success", target.getUsername()));
                    } else {
                        String reason = lang.getReasonMessage(result.getReasonCode());
                        admin.sendMessage(lang.get("tp.failed", reason));
                    }
                });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute /drcomovtp here <player>
     */
    private static int executeHere(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();

        // Check permission
        if (!hasPermission(source, PERM_HERE)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        // Must be a player
        if (!(source instanceof Player admin)) {
            source.sendMessage(lang.get("command.player_only"));
            return Command.SINGLE_SUCCESS;
        }

        String targetName = StringArgumentType.getString(ctx, "player");

        // Find target player
        Optional<Player> targetOpt = plugin.getServer().getPlayer(targetName);
        if (targetOpt.isEmpty()) {
            source.sendMessage(lang.get("player.not_found", targetName));
            return Command.SINGLE_SUCCESS;
        }

        Player target = targetOpt.get();

        // Check self-summon
        if (admin.getUniqueId().equals(target.getUniqueId())) {
            source.sendMessage(lang.get("player.same_player"));
            return Command.SINGLE_SUCCESS;
        }

        // Check if target is protected
        if (isProtected(target, plugin)) {
            source.sendMessage(lang.get("player.is_protected", target.getUsername()));
            return Command.SINGLE_SUCCESS;
        }

        // Send starting message
        source.sendMessage(lang.get("here.start", target.getUsername()));

        // Start transfer
        TransferService service = plugin.getTransferService();
        service.startTransfer(ActionType.SUMMON_TARGET_TO_ADMIN, admin, target)
                .thenAccept(result -> {
                    if (result.isSuccess()) {
                        admin.sendMessage(lang.get("here.success", target.getUsername()));
                        // Notify target
                        target.sendMessage(lang.get("here.target_notify", admin.getUsername()));
                    } else {
                        String reason = lang.getReasonMessage(result.getReasonCode());
                        admin.sendMessage(lang.get("here.failed", reason));
                    }
                });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute /drcomovtp where <player>
     */
    private static int executeWhere(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();
        ConfigManager config = plugin.getConfigManager();

        // Check permission
        if (!hasPermission(source, PERM_WHERE)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        String targetName = StringArgumentType.getString(ctx, "player");

        // Find target player
        Optional<Player> targetOpt = plugin.getServer().getPlayer(targetName);
        if (targetOpt.isEmpty()) {
            source.sendMessage(lang.get("player.not_found", targetName));
            return Command.SINGLE_SUCCESS;
        }

        Player target = targetOpt.get();

        // Check if target is protected (for non-players or players without override)
        if (source instanceof Player admin && isProtected(target, plugin)) {
            source.sendMessage(lang.get("player.is_protected", target.getUsername()));
            return Command.SINGLE_SUCCESS;
        }

        // Get current server (always available)
        String serverName = target.getCurrentServer()
                .map(conn -> conn.getServerInfo().getName())
                .orElse("Unknown");

        // If exact location is not enabled, just show server
        if (!config.isWhereReturnExactLocation()) {
            source.sendMessage(lang.get("where.result_simple", target.getUsername(), serverName));
            return Command.SINGLE_SUCCESS;
        }

        // Need to query exact location from bridge
        source.sendMessage(lang.get("where.querying", target.getUsername()));

        // For where command, we need a player to be the "admin" for the request
        Player requestor = source instanceof Player p ? p : target;

        TransferService service = plugin.getTransferService();
        service.startTransfer(ActionType.QUERY_TARGET_LOCATION, requestor, target)
                .thenAccept(result -> {
                    if (result.isSuccess() && result.hasLocation()) {
                        source.sendMessage(lang.get("where.result",
                                target.getUsername(),
                                result.getWorldName().orElse("Unknown"),
                                String.format("%.2f", result.getX()),
                                String.format("%.2f", result.getY()),
                                String.format("%.2f", result.getZ())));
                    } else if (result.isSuccess()) {
                        // Success but no location data, show server only
                        source.sendMessage(lang.get("where.result_simple", target.getUsername(), serverName));
                    } else {
                        String reason = lang.getReasonMessage(result.getReasonCode());
                        source.sendMessage(lang.get("where.failed", reason));
                    }
                });

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute /drcomovtp reload
     */
    private static int executeReload(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();

        // Check permission
        if (!hasPermission(source, PERM_RELOAD)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        source.sendMessage(lang.get("reload.start"));

        if (plugin.reload()) {
            source.sendMessage(lang.get("reload.success"));
        } else {
            source.sendMessage(lang.get("reload.failed", "See console for details"));
        }

        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute /drcomovtp debug (show current level)
     */
    private static int executeDebugShow(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();
        ConfigManager config = plugin.getConfigManager();

        // Check permission
        if (!hasPermission(source, PERM_DEBUG)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        source.sendMessage(lang.get("debug.current_level", config.getDebugLevel()));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Execute /drcomovtp debug <level>
     */
    private static int executeDebugSet(CommandContext<CommandSource> ctx, DrcomoVTP plugin) {
        CommandSource source = ctx.getSource();
        LangManager lang = plugin.getLangManager();
        ConfigManager config = plugin.getConfigManager();

        // Check permission
        if (!hasPermission(source, PERM_DEBUG)) {
            source.sendMessage(lang.get("command.no_permission"));
            return Command.SINGLE_SUCCESS;
        }

        String level = StringArgumentType.getString(ctx, "level").toUpperCase();

        // Validate level
        if (!List.of("OFF", "ERROR", "WARN", "INFO", "DEBUG", "TRACE").contains(level)) {
            source.sendMessage(lang.get("debug.invalid_level"));
            return Command.SINGLE_SUCCESS;
        }

        config.setDebugLevel(level);
        source.sendMessage(lang.get("debug.set_level", level));
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Create shortcut command /t <player> for quick teleport
     * @param plugin the plugin instance
     * @return the configured BrigadierCommand
     */
    public static BrigadierCommand createTpShortcut(DrcomoVTP plugin) {
        LiteralCommandNode<CommandSource> node = LiteralArgumentBuilder
                .<CommandSource>literal("t")
                .then(RequiredArgumentBuilder.<CommandSource, String>argument("player", StringArgumentType.word())
                        .suggests(new CompletionProvider(plugin))
                        .executes(ctx -> executeTp(ctx, plugin)))
                .executes(ctx -> {
                    ctx.getSource().sendMessage(plugin.getLangManager().get("command.usage_t"));
                    return Command.SINGLE_SUCCESS;
                })
                .build();
        return new BrigadierCommand(node);
    }

    /**
     * Check if a player is protected from being targeted
     */
    private static boolean isProtected(Player target, DrcomoVTP plugin) {
        List<String> protectedPerms = plugin.getConfigManager().getDenyTargetsWithPermission();
        for (String perm : protectedPerms) {
            if (target.hasPermission(perm)) {
                return true;
            }
        }
        return false;
    }
}
