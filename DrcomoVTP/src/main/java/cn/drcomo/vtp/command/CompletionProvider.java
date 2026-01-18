package cn.drcomo.vtp.command;

import cn.drcomo.vtp.DrcomoVTP;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.velocitypowered.api.command.CommandSource;
import com.velocitypowered.api.proxy.Player;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Tab completion provider for player names
 */
public class CompletionProvider implements SuggestionProvider<CommandSource> {

    private final DrcomoVTP plugin;

    public CompletionProvider(DrcomoVTP plugin) {
        this.plugin = plugin;
    }

    @Override
    public CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSource> ctx,
                                                          SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();

        // Get protected permissions
        List<String> protectedPerms = plugin.getConfigManager().getDenyTargetsWithPermission();

        // Get source player (for excluding self)
        Player sourcePlayer = ctx.getSource() instanceof Player p ? p : null;

        // Suggest all online players
        for (Player player : plugin.getServer().getAllPlayers()) {
            // Skip self
            if (sourcePlayer != null && player.getUniqueId().equals(sourcePlayer.getUniqueId())) {
                continue;
            }

            // Skip protected players
            boolean isProtected = false;
            for (String perm : protectedPerms) {
                if (player.hasPermission(perm)) {
                    isProtected = true;
                    break;
                }
            }
            if (isProtected) {
                continue;
            }

            // Check prefix match
            String name = player.getUsername();
            if (name.toLowerCase().startsWith(remaining)) {
                builder.suggest(name);
            }
        }

        return builder.buildFuture();
    }
}
