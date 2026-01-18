package cn.drcomo.vtp.transfer;

import cn.drcomo.vtp.DrcomoVTP;
import com.velocitypowered.api.proxy.ConnectionRequestBuilder;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Service for handling player server connections
 */
public class ConnectionService {

    private final DrcomoVTP plugin;

    public ConnectionService(DrcomoVTP plugin) {
        this.plugin = plugin;
    }

    /**
     * Connect a player to a server
     * @param player the player to connect
     * @param server the target server
     * @return future containing true if connection was successful
     */
    public CompletableFuture<Boolean> connectPlayer(Player player, RegisteredServer server) {
        if (!player.isActive()) {
            return CompletableFuture.completedFuture(false);
        }

        // Check if already on this server
        if (player.getCurrentServer()
                .map(conn -> conn.getServer().equals(server))
                .orElse(false)) {
            return CompletableFuture.completedFuture(true);
        }

        plugin.getLogger().debug("Connecting player {} to server {}",
                player.getUsername(), server.getServerInfo().getName());

        return player.createConnectionRequest(server)
                .connect()
                .orTimeout(plugin.getConfigManager().getConnectTimeoutMs(), TimeUnit.MILLISECONDS)
                .thenApply(result -> {
                    if (result.isSuccessful()) {
                        plugin.getLogger().debug("Player {} connected to server {} successfully",
                                player.getUsername(), server.getServerInfo().getName());
                        return true;
                    } else {
                        plugin.getLogger().warn("Failed to connect player {} to server {}: {}",
                                player.getUsername(),
                                server.getServerInfo().getName(),
                                result.getReasonComponent().orElse(null));
                        return false;
                    }
                })
                .exceptionally(ex -> {
                    plugin.getLogger().error("Exception connecting player {} to server {}",
                            player.getUsername(), server.getServerInfo().getName(), ex);
                    return false;
                });
    }

    /**
     * Connect a player to a server by name
     * @param player the player to connect
     * @param serverName the target server name
     * @return future containing true if connection was successful
     */
    public CompletableFuture<Boolean> connectPlayer(Player player, String serverName) {
        return plugin.getServer().getServer(serverName)
                .map(server -> connectPlayer(player, server))
                .orElseGet(() -> {
                    plugin.getLogger().warn("Server {} not found", serverName);
                    return CompletableFuture.completedFuture(false);
                });
    }
}
