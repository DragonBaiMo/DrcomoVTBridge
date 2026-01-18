package cn.drcomo.vtp.protocol;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Nonce-based replay attack protector using LRU cache
 */
public class ReplayProtector {

    private final int capacity;
    private final Map<Long, Long> nonceCache;

    public ReplayProtector(int capacity) {
        this.capacity = capacity;
        // LinkedHashMap with access order for LRU behavior
        this.nonceCache = new LinkedHashMap<>(capacity, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, Long> eldest) {
                return size() > capacity;
            }
        };
    }

    /**
     * Check if a nonce has been seen before and add it to the cache
     * @param nonce the nonce to check
     * @return true if this is a new nonce, false if it's a replay
     */
    public synchronized boolean checkAndAdd(long nonce) {
        if (nonceCache.containsKey(nonce)) {
            return false; // Replay detected
        }
        nonceCache.put(nonce, System.currentTimeMillis());
        return true;
    }

    /**
     * Check if a nonce has been seen before (without adding)
     * @param nonce the nonce to check
     * @return true if the nonce exists in cache
     */
    public synchronized boolean contains(long nonce) {
        return nonceCache.containsKey(nonce);
    }

    /**
     * Clear all cached nonces
     */
    public synchronized void clear() {
        nonceCache.clear();
    }

    /**
     * Get current cache size
     * @return number of cached nonces
     */
    public synchronized int size() {
        return nonceCache.size();
    }
}
