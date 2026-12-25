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
 * <p>业务场景：前端有个浮窗在页面上飘来飘去，用户可以设置"飘多少分钟"，
 * 到点自动停止。这个"还剩多少时间"不能只存在前端内存里，否则刷新页面就丢了。
 *
 * <p>为什么用 Redis 而不是 MySQL？
 * <ul>
 *   <li>这是<b>临时状态</b>，不是业务数据，没必要落库</li>
 *   <li>Redis 原生支持 <b>键过期（TTL）</b>，时间到了自动删除，不用写定时任务清理</li>
 *   <li>读写都在内存，毫秒级，适合高频查询剩余时间</li>
 * </ul>
 *
 * <p><b>数据结构选择</b>：用 Hash（哈希）而不是 String。
 * 因为一个飘窗需要存多个字段（启动时间、总时长、总分钟），
 * Hash 可以把它们放进同一个 key 的不同 field 里，并且过期时间对整个 key 生效：
 * <pre>
 * floating:window:current  （Hash，TTL = 剩余秒数）
 *   ├─ startedAt      : 2026-12-25 18:18:46
 *   ├─ totalSeconds   : 120
 *   └─ totalMinutes   : 2
 * </pre>
 *
 * <p>本类用到的 Redis 命令（学习重点）：
 * <table border="1">
 *   <tr><th>Redis 命令</th><th>Java API</th><th>作用</th></tr>
 *   <tr><td>HSET key field value</td><td>opsForHash().put(k, f, v)</td><td>写一个字段</td></tr>
 *   <tr><td>EXPIRE key 60</td><td>expire(k, 60, SECONDS)</td><td>给整个 key 设过期</td></tr>
 *   <tr><td>HGETALL key</td><td>opsForHash().entries(k)</td><td>读所有字段</td></tr>
 *   <tr><td>TTL key</td><td>getExpire(k, SECONDS)</td><td>查剩余秒数（-2=不存在，-1=无过期）</td></tr>
 *   <tr><td>DEL key</td><td>delete(k)</td><td>立即删除</td></tr>
 *   <tr><td>INCR key</td><td>opsForValue().increment(k)</td><td>数值自增（累计次数）</td></tr>
 * </table>
 */
@Service
public class FloatingWindowService {

    /** 当前飘窗的 key（Hash 结构） */
    private static final String KEY_CURRENT = "floating:window:current";

    /** 累计启动次数（Redis 的 INCR 计数器，永不过期） */
    private static final String KEY_TOTAL_COUNT = "floating:stats:total";

    /** Hash 里的字段名 */
    private static final String FIELD_STARTED_AT = "startedAt";
    private static final String FIELD_TOTAL_SECONDS = "totalSeconds";
    private static final String FIELD_TOTAL_MINUTES = "totalMinutes";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final StringRedisTemplate redis;

    /**
     * 构造器注入 StringRedisTemplate。
     * 它专门操作字符串（Hash 的 field/value 也是字符串），设过期时间最方便。
     */
    public FloatingWindowService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /**
     * 启动一个飘窗：写入 Redis Hash 并设置过期时间（核心方法）。
     *
     * <p>注意：接口层按「分钟」传参，但写 Redis 时必须换算成「秒」，
     * 因为 Redis 的 EXPIRE/EX 单位是秒（也支持毫秒，但不支持分钟）。
     *
     * @param durationMinutes 飘多少分钟，范围 1 ~ 60
     * @return 当前状态
     */
    public Map<String, Object> start(int durationMinutes) {
        // 1. 参数校验（分钟范围 1 分钟 ~ 60 分钟 = 1 小时）
        if (durationMinutes < 1 || durationMinutes > 60) {
            throw new IllegalArgumentException("飘窗时长必须在 1 ~ 60 分钟之间");
        }

        // 2. 分钟 → 秒（Redis 过期时间只认秒）
        int durationSeconds = durationMinutes * 60;
        String startedAt = LocalDateTime.now().format(TIME_FORMAT);

        // 3. 写入 Hash 的三个字段
        //    ⭐ 这相当于 Redis 命令：HSET floating:window:current startedAt ... totalSeconds 120 totalMinutes 2
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(FIELD_STARTED_AT, startedAt);
        fields.put(FIELD_TOTAL_SECONDS, String.valueOf(durationSeconds));
        fields.put(FIELD_TOTAL_MINUTES, String.valueOf(durationMinutes));
        redis.opsForHash().putAll(KEY_CURRENT, fields);

        // 4. ⭐ 给整个 key 设置过期时间（这是整个倒计时的灵魂）
        //    Redis 会在 durationSeconds 秒后自动删掉这个 Hash，
        //    不需要我们自己写定时器去清理
        redis.expire(KEY_CURRENT, durationSeconds, TimeUnit.SECONDS);

        // 5. 累计启动次数 +1（INCR 原子自增，多线程/多实例安全）
        Long total = redis.opsForValue().increment(KEY_TOTAL_COUNT);

        // 6. 返回给前端的状态：刚写入，所以 active=true
        return buildStatus(true, durationSeconds, startedAt, total);
    }

    /**
     * 查询飘窗当前状态（前端每秒轮询一次，用来更新倒计时）。
     *
     * @return 包含 active / remainingSeconds / remainingMinutes / totalSeconds 等字段
     */
    public Map<String, Object> status() {
        // ⭐ TTL 命令：返回剩余秒数
        //   >= 0  : 还剩这么多秒
        //   -1    : key 存在但没有设置过期时间（本例不会出现）
        //   -2    : key 不存在（已经过期被 Redis 自动删了）
        Long remaining = redis.getExpire(KEY_CURRENT, TimeUnit.SECONDS);

        // key 不存在或已过期 → 飘窗已停止
        if (remaining == null || remaining < 0) {
            return buildStatus(false, 0, null, getTotalCount());
        }

        // ⭐ HGETALL：一次取回所有字段（这里是 Hash 相对 String 的优势）
        Map<Object, Object> fields = redis.opsForHash().entries(KEY_CURRENT);
        String startedAt = (String) fields.get(FIELD_STARTED_AT);

        return buildStatus(true, remaining.intValue(), startedAt, getTotalCount());
    }

    /**
     * 手动停止飘窗（用户点"停止"按钮）。
     *
     * <p>用 DEL 直接删除 key，比等它自然过期更即时。
     *
     * @return 是否真的删掉了一个 key（false 表示本来就没有运行中的飘窗）
     */
    public Map<String, Object> stop() {
        Boolean deleted = redis.delete(KEY_CURRENT);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("stopped", Boolean.TRUE.equals(deleted));
        result.put("message", Boolean.TRUE.equals(deleted) ? "飘窗已停止" : "当前没有运行中的飘窗");
        result.put("active", false);
        result.put("remainingSeconds", 0);
        result.put("remainingMinutes", 0.0);
        result.put("totalSeconds", 0);
        result.put("totalMinutes", 0.0);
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
     * <p>为什么同时返回秒和分钟？
     * Redis 的 TTL 只能拿到「秒」，但界面按分钟设置/展示更直观，
     * 所以在后端就换算好，前端直接用，避免前端各处重复算。
     *
     * @param active           飘窗是否在飘
     * @param remainingSeconds 剩余秒数（Redis TTL 原始值）
     * @param startedAt        启动时间（没启动时为 null）
     * @param totalCount       历史累计启动次数
     */
    private Map<String, Object> buildStatus(boolean active, int remainingSeconds,
                                            String startedAt, Long totalCount) {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("active", active);
        status.put("remainingSeconds", active ? remainingSeconds : 0);
        // 分钟维度（保留 1 位小数，例如 1.5 分钟）
        status.put("remainingMinutes", active ? round1(remainingSeconds / 60.0) : 0.0);

        // 总时长从 Hash 里读（这样进度条在任何时候都能算对）
        int totalSeconds = 0;
        if (active) {
            Object raw = redis.opsForHash().get(KEY_CURRENT, FIELD_TOTAL_SECONDS);
            if (raw != null) {
                totalSeconds = Integer.parseInt(String.valueOf(raw));
            }
        }
        status.put("totalSeconds", totalSeconds);
        status.put("totalMinutes", totalSeconds > 0 ? round1(totalSeconds / 60.0) : 0.0);

        status.put("startedAt", startedAt);
        status.put("totalCount", totalCount);
        status.put("redisKey", KEY_CURRENT);
        return status;
    }

    /** 保留 1 位小数，避免返回 0.30000000000000004 这种浮点误差 */
    private double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
