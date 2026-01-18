package cn.drcomo.vtpbridge.protocol;

import cn.drcomo.corelib.util.DebugUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 重放攻击防护器
 * <p>
 * 使用 LRU 缓存存储已处理的 nonce，防止重放攻击。
 * 同时验证时间戳是否在允许的时间窗口内。
 */
public class ReplayProtector {

    private final LinkedHashMap<Long, Long> nonceCache;
    private final int cacheSize;
    private final long timestampWindowMs;
    private final DebugUtil logger;

    /**
     * 构造重放保护器
     *
     * @param cacheSize         nonce 缓存容量
     * @param timestampWindowMs 时间窗口 (毫秒)
     * @param logger            日志工具
     */
    public ReplayProtector(int cacheSize, long timestampWindowMs, DebugUtil logger) {
        this.cacheSize = cacheSize;
        this.timestampWindowMs = timestampWindowMs;
        this.logger = logger;

        // 使用 LinkedHashMap 作为 LRU 缓存
        this.nonceCache = new LinkedHashMap<>(cacheSize, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Long> eldest) {
                return size() > cacheSize;
            }
        };
    }

    /**
     * 验证请求是否有效（非重放）
     *
     * @param nonce             请求的 nonce 值
     * @param timestampEpochMs  请求的时间戳
     * @return true 验证通过，false 验证失败（重放或超时）
     */
    public synchronized boolean validate(long nonce, long timestampEpochMs) {
        long now = System.currentTimeMillis();

        // 1. 检查时间戳是否在允许的时间窗口内
        long diff = Math.abs(now - timestampEpochMs);
        if (diff > timestampWindowMs) {
            logger.warn("请求时间戳超出允许窗口: diff=" + diff + "ms, window=" + timestampWindowMs + "ms");
            return false;
        }

        // 2. 检查 nonce 是否已存在（重放检测）
        if (nonceCache.containsKey(nonce)) {
            logger.warn("检测到重放攻击: nonce=" + nonce);
            return false;
        }

        // 3. 记录 nonce
        nonceCache.put(nonce, now);
        logger.debug("Nonce 已记录: " + nonce + ", 缓存大小: " + nonceCache.size());

        return true;
    }

    /**
     * 获取当前缓存大小
     */
    public synchronized int getCacheSize() {
        return nonceCache.size();
    }

    /**
     * 清空缓存
     */
    public synchronized void clear() {
        nonceCache.clear();
        logger.debug("Nonce 缓存已清空");
    }
}
