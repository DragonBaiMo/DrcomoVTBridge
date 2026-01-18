package cn.drcomo.vtp.messaging;

import cn.drcomo.vtp.DrcomoVTP;
import cn.drcomo.vtp.protocol.ProtocolCodec;
import cn.drcomo.vtp.protocol.TeleportRequest;
import cn.drcomo.vtp.protocol.TeleportResponse;
import cn.drcomo.vtp.transfer.TransferResult;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;

import java.io.IOException;

/**
 * Service for handling plugin messaging between Velocity and Bridge
 */
public class BridgeMessagingService {

    private final DrcomoVTP plugin;
    private final ChannelIdentifier channel;
    private final ProtocolCodec codec;

    public BridgeMessagingService(DrcomoVTP plugin, ChannelIdentifier channel) {
        this.plugin = plugin;
        this.channel = channel;
        this.codec = new ProtocolCodec(plugin.getConfigManager().getHmacSecret());
    }

    /**
     * Send a teleport request to the bridge plugin on the target's server
     * @param target the target player (used to route the message)
     * @param request the request to send
     * @return true if the message was sent successfully
     */
    public boolean sendRequest(Player target, TeleportRequest request) {
        // Get the server connection
        ServerConnection serverConn = target.getCurrentServer().orElse(null);
        if (serverConn == null) {
            plugin.getLogger().warn("Cannot send request: target {} has no server connection",
                    target.getUsername());
            return false;
        }

        // Encode request
        byte[] data = codec.encodeRequest(request);

        // Send to server
        boolean sent = serverConn.sendPluginMessage(channel, data);
        if (sent) {
            plugin.getLogger().debug("Sent request {} to server {}",
                    request.getRequestId(), serverConn.getServerInfo().getName());
        } else {
            plugin.getLogger().warn("Failed to send request {} to server {}",
                    request.getRequestId(), serverConn.getServerInfo().getName());
        }

        return sent;
    }

    /**
     * Handle incoming plugin messages from servers
     */
    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        // Check if this is our channel
        if (!event.getIdentifier().equals(channel)) {
            return;
        }

        // Only handle messages from server connections
        if (!(event.getSource() instanceof ServerConnection)) {
            return;
        }

        // Mark as handled
        event.setResult(PluginMessageEvent.ForwardResult.handled());

        // Process message
        byte[] data = event.getData();
        try {
            TeleportResponse response = codec.decodeResponse(data);
            handleResponse(response);
        } catch (IOException e) {
            plugin.getLogger().error("Failed to decode response: {}", e.getMessage());
        }
    }

    /**
     * Handle a decoded response
     */
    private void handleResponse(TeleportResponse response) {
        plugin.getLogger().debug("Received response: {}", response);

        // Convert to TransferResult and pass to transfer service
        TransferResult result = response.toTransferResult();
        plugin.getTransferService().handleResponse(response.getRequestId(), result);
    }

    /**
     * Get the protocol codec
     */
    public ProtocolCodec getCodec() {
        return codec;
    }
}
