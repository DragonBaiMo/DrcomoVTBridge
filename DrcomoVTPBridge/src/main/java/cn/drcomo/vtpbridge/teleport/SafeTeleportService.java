package cn.drcomo.vtpbridge.teleport;

import cn.drcomo.corelib.util.DebugUtil;
import cn.drcomo.vtpbridge.config.BridgeConfigManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

import java.util.EnumSet;
import java.util.Set;

/**
 * 安全传送服务
 * <p>
 * 计算安全落点，确保玩家不会传送到危险位置。
 * 策略:
 * <ul>
 *   <li>NEAR_TARGET: 优先目标位置，然后向外扩散搜索</li>
 *   <li>HIGHEST: 搜索最高的安全位置</li>
 * </ul>
 */
public class SafeTeleportService {

    /** 危险方块集合 */
    private static final Set<Material> DANGEROUS_BLOCKS = EnumSet.of(
            Material.LAVA,
            Material.FIRE,
            Material.CACTUS,
            Material.MAGMA_BLOCK,
            Material.CAMPFIRE,
            Material.SOUL_CAMPFIRE,
            Material.SOUL_FIRE,
            Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE,
            Material.POWDER_SNOW
    );

    /** 不可站立的方块集合 */
    private static final Set<Material> NON_SOLID_BLOCKS = EnumSet.of(
            Material.AIR,
            Material.CAVE_AIR,
            Material.VOID_AIR,
            Material.WATER,
            Material.LAVA
    );

    private final BridgeConfigManager configManager;
    private final DebugUtil logger;

    public SafeTeleportService(BridgeConfigManager configManager, DebugUtil logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    /**
     * 计算安全落点
     *
     * @param target 目标位置
     * @return 安全落点，找不到则返回 null
     */
    public Location findSafeLocation(Location target) {
        if (!configManager.isSafeTeleportEnabled()) {
            logger.debug("安全传送已禁用，直接返回目标位置");
            return target;
        }

        if (target == null || target.getWorld() == null) {
            return null;
        }

        // 首先检查目标位置是否安全
        if (isSafeLocation(target)) {
            logger.debug("目标位置安全: " + formatLocation(target));
            return target;
        }

        String strategy = configManager.getSafeTeleportStrategy();
        int radius = configManager.getSafeTeleportRadius();
        int maxRadius = configManager.getSafeTeleportMaxRadius();

        logger.debug("搜索安全位置，策略: " + strategy + ", 初始半径: " + radius + ", 最大半径: " + maxRadius);

        Location safeLocation;
        if ("HIGHEST".equalsIgnoreCase(strategy)) {
            safeLocation = findHighestSafeLocation(target, maxRadius);
        } else {
            // 默认 NEAR_TARGET 策略
            safeLocation = findNearestSafeLocation(target, radius, maxRadius);
        }

        if (safeLocation != null) {
            logger.debug("找到安全位置: " + formatLocation(safeLocation));
        } else {
            logger.warn("未能找到安全位置，目标: " + formatLocation(target));
        }

        return safeLocation;
    }

    /**
     * 检查位置是否安全
     */
    public boolean isSafeLocation(Location loc) {
        if (loc == null || loc.getWorld() == null) {
            return false;
        }

        Block feet = loc.getBlock();
        Block head = feet.getRelative(BlockFace.UP);
        Block ground = feet.getRelative(BlockFace.DOWN);

        // 1. 脚下必须有固体方块
        if (!ground.getType().isSolid()) {
            return false;
        }

        // 2. 脚下不能是危险方块
        if (DANGEROUS_BLOCKS.contains(ground.getType())) {
            return false;
        }

        // 3. 脚部和头部必须可通过
        if (!isPassable(feet) || !isPassable(head)) {
            return false;
        }

        // 4. 脚部和头部不能有危险
        if (DANGEROUS_BLOCKS.contains(feet.getType()) || DANGEROUS_BLOCKS.contains(head.getType())) {
            return false;
        }

        return true;
    }

    /**
     * 检查方块是否可通过
     */
    private boolean isPassable(Block block) {
        Material type = block.getType();
        return !type.isSolid() || type == Material.WATER;
    }

    /**
     * NEAR_TARGET 策略：从目标位置向外扩散搜索
     */
    private Location findNearestSafeLocation(Location target, int initialRadius, int maxRadius) {
        World world = target.getWorld();
        int centerX = target.getBlockX();
        int centerY = target.getBlockY();
        int centerZ = target.getBlockZ();

        // 从初始半径开始逐渐扩大
        for (int radius = 0; radius <= maxRadius; radius++) {
            // 在当前半径的立方体表面搜索
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    // 只搜索表面（跳过内部）
                    if (Math.abs(x) != radius && Math.abs(z) != radius && radius > 0) {
                        continue;
                    }

                    for (int y = -radius; y <= radius; y++) {
                        Location check = new Location(world,
                                centerX + x + 0.5,
                                centerY + y,
                                centerZ + z + 0.5,
                                target.getYaw(),
                                target.getPitch()
                        );

                        if (isSafeLocation(check)) {
                            return check;
                        }
                    }
                }
            }
        }

        return null;
    }

    /**
     * HIGHEST 策略：在目标位置附近搜索最高安全点
     */
    private Location findHighestSafeLocation(Location target, int radius) {
        World world = target.getWorld();
        int centerX = target.getBlockX();
        int centerZ = target.getBlockZ();

        Location bestLocation = null;
        int bestY = Integer.MIN_VALUE;

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                // 获取该位置的最高方块
                int highestY = world.getHighestBlockYAt(centerX + x, centerZ + z);

                Location check = new Location(world,
                        centerX + x + 0.5,
                        highestY + 1,
                        centerZ + z + 0.5,
                        target.getYaw(),
                        target.getPitch()
                );

                if (isSafeLocation(check) && highestY > bestY) {
                    bestLocation = check;
                    bestY = highestY;
                }
            }
        }

        return bestLocation;
    }

    /**
     * 格式化位置为字符串
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("%s (%.2f, %.2f, %.2f)",
                loc.getWorld() != null ? loc.getWorld().getName() : "null",
                loc.getX(), loc.getY(), loc.getZ());
    }
}
