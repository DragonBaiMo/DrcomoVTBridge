package cn.drcomo.vtpbridge.teleport;

import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.config.BridgeConfigManager;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.Set;

/**
 * 世界限制服务
 * <p>
 * 负责检查世界是否被限制传送。
 */
public class RestrictionService {

    private final BridgeConfigManager configManager;
    private final DebugUtil logger;

    public RestrictionService(BridgeConfigManager configManager, DebugUtil logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    /**
     * 检查世界是否被禁止传送
     *
     * @param world 世界对象
     * @return true 禁止传送，false 允许
     */
    public boolean isWorldBlocked(World world) {
        if (world == null) {
            return true;
        }
        return isWorldBlocked(world.getName());
    }

    /**
     * 检查世界名称是否被禁止传送
     *
     * @param worldName 世界名称
     * @return true 禁止传送，false 允许
     */
    public boolean isWorldBlocked(String worldName) {
        if (worldName == null || worldName.isEmpty()) {
            return true;
        }

        Set<String> blockedWorlds = configManager.getBlockedWorlds();
        boolean blocked = blockedWorlds.contains(worldName.toLowerCase());

        if (blocked) {
            logger.debug("世界被限制: " + worldName);
        }

        return blocked;
    }

    /**
     * 检查位置是否在被禁止的区域内
     * <p>
     * 预留接口，可与 WorldGuard 等区域保护插件集成。
     *
     * @param location 位置
     * @return true 禁止传送，false 允许
     */
    public boolean isRegionBlocked(Location location) {
        if (!configManager.isBlockedRegionsEnabled()) {
            return false;
        }

        // TODO: 与 WorldGuard 等插件集成
        // 检查位置是否在受保护区域内

        return false;
    }

    /**
     * 综合检查位置是否允许传送
     *
     * @param location 位置
     * @return null 允许传送，否则返回拒绝原因
     */
    public String checkRestrictions(Location location) {
        if (location == null) {
            return "Location is null";
        }

        if (location.getWorld() == null) {
            return "World is null";
        }

        if (isWorldBlocked(location.getWorld())) {
            return "World '" + location.getWorld().getName() + "' is blocked";
        }

        if (isRegionBlocked(location)) {
            return "Location is in a protected region";
        }

        return null;
    }
}
