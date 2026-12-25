package com.example.backend.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 飘窗服务 —— Redis 的核心教学类。
 *
 * <p>业务场景：前端有个浮窗在页面上飘来飘去，用户可以设置"飘多少秒"，
 * 到点自动停止。这个"还剩多少秒"不能只存在前端内存里，否则刷新页面就丢了。
 *
 * <p>为什么用 Redis 而不是 MySQL？
 * <ul>
 *   <li>这是<b>临时状态</b>，不是业务数据，没必要落库</li>
 *   <li>Redis 原生支持 <b>键过期（TTL）</b>，时间到了自动删除，不用写定时任务清理</li>
 *   <li>读写都在内存，毫秒级，适合高频查询剩余时间</li>
 * </ul>
 *
 * <p>本类用到 4 个 Redis 命令（学习重点）：
 * <table border="1">
 *   <tr><th>Redis 命令</th><th>Java API</th><th>作用</th></tr>
 *   <tr><td>SET key value EX 60</td><td>opsForValue().set(k, v, 60, SECONDS)</td><td>写入 + 同时设置过期时间</td></tr>
 *   <tr><td>TTL key</td><td>getExpire(k, SECONDS)</td><td>查还剩多少秒（-2=key不存在，-1=没设过期）</td></tr>
 *   <tr><td>GET key</td><td>opsForValue().get(k)</td><td>读取值</td></tr>
 *   <tr><td>DEL key</td><td>delete(k)</td><td>立即删除（用户点"停止"时用）</td></tr>
 * </table>
 */
@Service
public class FloatingWindowService {

    /** Redis key 前缀。加前缀是为了和其他业务数据区分，方便排查 */
    private static final String KEY_PREFIX = "floating:window:";

    /** 所有飘窗的 key 前缀，用于统计总数（本例演示用） */
    private static final String KEY_PATTERN = KEY_PREFIX + "*";

    /** 累计启动次数（Redis 的 INCR 计数器，永不过期，演示"自增"命令） */
    private static final String KEY_TOTAL_COUNT = "floating:stats:total";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StringRedisTemplate redis;

    /**
     * 构造器注入 StringRedisTemplate。
     * 它专门操作字符串，且设置过期时间最方便（本例大量用到 TTL）。
     */
    public FloatingWindowService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 启动一个飘窗：写入 Redis 并设置过期时间（核心方法）。
     *
     * @param durationSeconds 飘多少秒，范围 1 ~ 3600
     * @return 当前状态
     */
    public Map<String, Object> start(int durationSeconds) {
        // 1. 参数校验（秒数范围 1 秒 ~ 1 小时）
        if (durationSeconds < 1 || durationSeconds > 3600) {
            throw new IllegalArgumentException("飘窗时长必须在 1 ~ 3600 秒之间");
        }

        String key = KEY_PREFIX + "current";
        String startedAt = LocalDateTime.now().format(TIME_FORMAT);

        // 2. 写入 Redis，同时设置过期时间 EX = durationSeconds
        //    ⭐ 这一行就是整个倒计时的灵魂：
        //    Redis 会在 durationSeconds 秒后自动删掉这个 key，
        //    不需要我们自己写定时器去清理
        redis.opsForValue().set(key, startedAt, durationSeconds, TimeUnit.SECONDS);

        // 3. 累计启动次数 +1（INCR 原子自增，多线程/多实例安全）
        Long total = redis.opsForValue().increment(KEY_TOTAL_COUNT);

        // 4. 返回给前端的状态：刚写入，所以是 active=true，剩余秒数 = 总时长
        return buildStatus(true, durationSeconds, startedAt, total);
    }

    /**
     * 查询飘窗当前状态（前端每秒轮询一次，用来更新倒计时）。
     *
     * @return 包含 active / remainingSeconds / totalSeconds 等字段
     */
    public Map<String, Object> status() {
        String key = KEY_PREFIX + "current";

        // ⭐ TTL 命令：返回剩余秒数
        //   >= 0  : 还剩这么多秒
        //   -1    : key 存在但没有设置过期时间（本例不会出现）
        //   -2    : key 不存在（已经过期被 Redis 自动删了）
        Long remaining = redis.getExpire(key, TimeUnit.SECONDS);

        // key 不存在或已过期 → 飘窗已停止
        if (remaining == null || remaining < 0) {
            Long total = getTotalCount();
            return buildStatus(false, 0, null, total);
        }

        String startedAt = redis.opsForValue().get(key);
        Long total = getTotalCount();
        return buildStatus(true, remaining.intValue(), startedAt, total);
    }

    /**
     * 手动停止飘窗（用户点"停止"按钮）。
     *
     * <p>用 DEL 直接删除 key，比等它自然过期更即时。
     *
     * @return 是否真的删掉了一个 key（false 表示本来就没有运行中的飘窗）
     */
    public Map<String, Object> stop() {
        String key = KEY_PREFIX + "current";
        Boolean deleted = redis.delete(key);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stopped", Boolean.TRUE.equals(deleted));
        result.put("message", Boolean.TRUE.equals(deleted) ? "飘窗已停止" : "当前没有运行中的飘窗");
        result.put("active", false);
        result.put("remainingSeconds", 0);
        result.put("totalCount", getTotalCount());
        return result;
    }

    /**
     * 读取累计启动次数。
     * Redis 的 INCR 是基于字符串的数值自增，这里做一次空值兜底。
     */
    private Long getTotalCount() {
        String value = redis.opsForValue().get(KEY_TOTAL_COUNT);
        return value == null ? 0L : Long.parseLong(value);
    }

    /**
     * 组装返回给前端的统一结构。
     *
     * @param active           飘窗是否在飘
     * @param remainingSeconds 剩余秒数
     * @param startedAt        启动时间（没启动时为 null）
     * @param totalCount       历史累计启动次数
     */
    private Map<String, Object> buildStatus(boolean active, int remainingSeconds,
                                            String startedAt, Long totalCount) {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("active", active);
        status.put("remainingSeconds", active ? remainingSeconds : 0);
        status.put("startedAt", startedAt);
        // 已飘了多少秒 = 总时长 - 剩余（这里仅展示，前端也能自己算）
        status.put("totalCount", totalCount);
        status.put("redisKey", KEY_PREFIX + "current");
        return status;
    }
}
