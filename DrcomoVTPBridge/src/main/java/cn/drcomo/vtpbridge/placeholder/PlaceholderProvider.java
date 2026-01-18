package cn.drcomo.vtpbridge.placeholder;

import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.DrcomoVTPBridge;
import cn.drcomo.vtpbridge.config.BridgeConfigManager;
import cn.drcomo.vtpbridge.teleport.TeleportExecutor;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * PlaceholderAPI 扩展
 * <p>
 * 提供以下占位符:
 * <ul>
 *   <li>%drcomovtp_state% - 玩家当前传送状态</li>
 *   <li>%drcomovtp_last_result% - 最后一次传送结果</li>
 *   <li>%drcomovtp_last_target% - 最后一次传送目标</li>
 * </ul>
 */
public class PlaceholderProvider extends PlaceholderExpansion {

    private final DrcomoVTPBridge plugin;
    private final BridgeConfigManager configManager;
    private final DebugUtil logger;

    public PlaceholderProvider(DrcomoVTPBridge plugin, BridgeConfigManager configManager, DebugUtil logger) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.logger = logger;
    }

    @Override
    public @NotNull String getIdentifier() {
        return configManager.getPlaceholderExpansionId();
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getDescription().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        // 插件重载时保持注册状态
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) {
            return null;
        }

        String stateKey = configManager.getPlaceholderStateKey();
        String lastResultKey = configManager.getPlaceholderLastResultKey();
        String lastTargetKey = configManager.getPlaceholderLastTargetKey();

        TeleportExecutor.TeleportState state = plugin.getTeleportExecutor().getPlayerState(player.getUniqueId());

        // %drcomovtp_state%
        if (params.equalsIgnoreCase(stateKey)) {
            if (state == null) {
                return "IDLE";
            }
            return state.getState().name();
        }

        // %drcomovtp_last_result%
        if (params.equalsIgnoreCase(lastResultKey)) {
            if (state == null) {
                return "NONE";
            }
            return state.getState().name();
        }

        // %drcomovtp_last_target%
        if (params.equalsIgnoreCase(lastTargetKey)) {
            if (state == null || state.getLastTarget() == null) {
                return "N/A";
            }
            return state.getLastTarget();
        }

        return null;
    }

    /**
     * 注册占位符扩展
     */
    public void registerExpansion() {
        if (super.register()) {
            logger.info("PlaceholderAPI 扩展已注册: %" + getIdentifier() + "_*%");
        } else {
            logger.warn("PlaceholderAPI 扩展注册失败");
        }
    }
}
