package cn.drcomo.vtpbridge.messaging;

import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.DrcomoVTPBridge;
import cn.drcomo.vtpbridge.audit.AuditSink;
import cn.drcomo.vtpbridge.protocol.*;
import cn.drcomo.vtpbridge.teleport.TeleportExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

/**
 * Velocity -> Bukkit 的 Plugin Message 监听器
 * <p>
 * 负责:
 * <ul>
 *   <li>接收来自 Velocity 的消息</li>
 *   <li>验证 HMAC 签名</li>
 *   <li>检查重放保护</li>
 *   <li>分发到 TeleportExecutor 执行</li>
 *   <li>发送响应回 Velocity</li>
 * </ul>
 */
public class ProxyMessageListener implements PluginMessageListener {

    private final DrcomoVTPBridge plugin;
    private final ProtocolCodec codec;
    private final HmacSigner signer;
    private final ReplayProtector replayProtector;
    private final TeleportExecutor teleportExecutor;
    private final AuditSink auditSink;
    private final DebugUtil logger;

    public ProxyMessageListener(DrcomoVTPBridge plugin,
                                HmacSigner signer,
                                ReplayProtector replayProtector,
                                TeleportExecutor teleportExecutor,
                                AuditSink auditSink,
                                DebugUtil logger) {
        this.plugin = plugin;
        this.codec = new ProtocolCodec(logger);
        this.signer = signer;
        this.replayProtector = replayProtector;
        this.teleportExecutor = teleportExecutor;
        this.auditSink = auditSink;
        this.logger = logger;
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel,
                                        @NotNull Player player,
                                        byte @NotNull [] message) {
        // 确保是正确的通道
        if (!DrcomoVTPBridge.CHANNEL_ID.equals(channel)) {
            return;
        }

        logger.debug("收到来自 " + player.getName() + " 的消息，长度: " + message.length + " 字节");

        // 1. 解码请求
        TeleportRequest request = codec.decodeRequest(message);
        if (request == null) {
            logger.warn("消息解码失败");
            return;
        }

        logger.debug("解码请求成功: " + request);

        // 2. 验证签名
        byte[] signPayload = codec.getRequestSignPayload(request);
        if (!signer.verify(signPayload, request.getSignature())) {
            logger.warn("请求签名验证失败: requestId=" + request.getRequestId());
            auditSink.log("SIGNATURE_FAILED", request, null);
            sendResponse(player, TeleportResponse.failure(
                    request.getRequestId(),
                    TeleportResponse.ReasonCode.INTERNAL_ERROR,
                    "Signature verification failed"
            ));
            return;
        }

        // 3. 重放检查
        if (!replayProtector.validate(request.getNonce(), request.getTimestampEpochMs())) {
            logger.warn("重放检查失败: requestId=" + request.getRequestId());
            auditSink.log("REPLAY_DETECTED", request, null);
            sendResponse(player, TeleportResponse.failure(
                    request.getRequestId(),
                    TeleportResponse.ReasonCode.INTERNAL_ERROR,
                    "Replay detected or timestamp expired"
            ));
            return;
        }

        // 4. 在主线程执行传送操作
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            TeleportResponse response = teleportExecutor.execute(request);
            sendResponse(player, response);
        });
    }

    /**
     * 发送响应给代理服务器
     */
    private void sendResponse(Player player, TeleportResponse response) {
        logger.debug("发送响应: " + response);

        byte[] responseData = codec.encodeResponse(response, signer);
        if (responseData.length == 0) {
            logger.error("响应编码失败");
            return;
        }

        // 通过 player 发送回执
        player.sendPluginMessage(plugin, DrcomoVTPBridge.CHANNEL_ID, responseData);
        logger.debug("响应已发送，长度: " + responseData.length + " 字节");
    }
}
