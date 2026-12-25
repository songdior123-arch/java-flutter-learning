# Redis 实战学习笔记：飘窗动画 + TTL 倒计时

> 本笔记对应功能：页面上的浮窗来回飘动，可设置飘多少**分钟**（预设 1 / 2 / 5 / 10 分钟），倒计时由 Redis 的 TTL 驱动。
> 代码位置：`backend/.../service/FloatingWindowService.java` + `frontend/floating.html`
> 数据结构：Redis **Hash**（一个 key 存 startedAt / totalSeconds / totalMinutes 三个字段）

---

## 一、为什么这个功能适合学 Redis

| 需求 | 为什么用 Redis 而不是 MySQL |
|---|---|
| 「飘窗还能飘多少分钟」 | 临时状态，不是业务数据，不需要落库 |
| 时间到自动停止 | Redis 原生 TTL，**到点自动删 key**，不用写定时任务 |
| 前端每秒查询剩余时间 | 内存操作，毫秒级响应，高频轮询无压力 |
| 刷新页面要能恢复状态 | key 在 Redis 里，跟着服务端走，不依赖浏览器内存 |

**核心认知**：Redis 是「带过期时间的键值内存数据库」。它的价值不在于存数据，
而在于 **TTL（Time To Live）能帮你自动清理过期数据**。

---

## 二、Redis 环境（便携版）

| 项 | 值 |
|---|---|
| 版本 | Redis 5.0.14.1（Windows 版，tporadowski 编译） |
| 位置 | `D:\workbuddy\tools\redis` |
| 启动 | 双击 `start-redis.bat`，或 `redis-server.exe redis.windows.conf` |
| 客户端 | `D:\workbuddy\tools\redis\redis-cli.exe` |
| 端口 | 6379（无密码，仅本机） |
| Spring 配置 | `spring.redis.host/port/timeout/database` (application.properties) |

```bash
# 验证 Redis 活着
redis-cli ping                      # 返回 PONG 就正常

# 交互式命令行（最常用的学习工具）
redis-cli
```

---

## 三、功能链路图

```
浏览器 floating.html
  │
  ├─ 点「2 分钟」→「开始飘」──POST /api/floating/start {"durationMinutes":2}──┐
  │                                                                          ↓
  │                                                        FloatingWindowController
  │                                                （取 durationMinutes，兼容 minutes 别名）
  │                                                                          ↓
  │                                                  FloatingWindowService.start(2)
  │                                                                          ↓
  │                                          ① 分钟 × 60 = 120 秒
  │                                          ② HSET floating:window:current
  │                                               startedAt / totalSeconds / totalMinutes
  │                                          ③ EXPIRE floating:window:current 120
  │                                                                          ↓
  │                                                                    ┌──────────┐
  │                                                                    │  Redis   │
  │                                                                    └──────────┘
  │                                                                          ↑
  └─ 每秒轮询 ──GET /api/floating/status──→ status() ──TTL + HGETALL──→ 返回剩余秒数/分钟
                                                                             ↓
                                                                    时间到 → Redis 自动删 key
                                                                             ↓
                                                                     TTL 返回 -2 → 前端停止飘窗
```

---

## 四、用到的 Redis 命令（重点）

| Redis 命令 | Spring API | 作用 | 本例用在哪 |
|---|---|---|---|
| `HSET key f1 v1 f2 v2` | `opsForHash().putAll(k, map)` | 一次写多个字段 | 启动飘窗 |
| `EXPIRE key 120` | `expire(k, 120, SECONDS)` | 给 key 设过期 | 启动飘窗 |
| `TTL key` | `getExpire(k, SECONDS)` | 查剩余秒数 | 每秒查状态 |
| `HGET key field` | `opsForHash().get(k, f)` | 读一个字段 | 取总时长 |
| `HGETALL key` | `opsForHash().entries(k)` | 读所有字段 | 取启动时间 |
| `DEL key` | `delete(k)` | 立即删除 | 点「停止」 |
| `INCR key` | `opsForValue().increment(k)` | 数值自增 | 累计启动次数 |

### 为什么用 Hash 而不是 String（很关键的设计选择）

第一版只用了一个 String 存「启动时间」：

```java
redis.opsForValue().set(key, startedAt, durationSeconds, SECONDS);
```

问题来了：`status()` 里能拿到 **TTL（还剩多久）**，但拿不到 **总时长**，
于是进度条 `剩余 / 总时长` 算不出来，接口里 `totalSeconds` 只能返回 `-1`。

改成一个 Hash 存三个字段，总时长就随时可读了：

```
floating:window:current   (type = hash, TTL = 剩余秒数)
  ├─ startedAt    : 2026-12-25 18:21:02
  ├─ totalSeconds : 120
  └─ totalMinutes : 2
```

**要点**：TTL 是挂在 **key** 上的，不是挂在 field 上的。
所以一个 Hash 里的所有字段共享同一个过期时间——这正好符合「一次飘窗 = 一个整体」的语义。

### TTL 返回值的含义（很重要）

| 返回值 | 含义 |
|---|---|
| `>= 0` | 剩余秒数 |
| `-1` | key 存在，但**没设置过期时间**（永不过期） |
| `-2` | key **不存在**（没创建过，或已过期被删） |

代码里的判断：
```java
Long remaining = redis.getExpire(KEY_CURRENT, TimeUnit.SECONDS);
if (remaining == null || remaining < 0) {
    // -2 或 -1 → 飘窗已停止
}
```

---

## 五、核心代码解读

### 1. 写数据 + 设过期（分钟的本质）

```java
// 接口按「分钟」收参，写 Redis 前必须换算成「秒」——EXPIRE 只认秒
int durationSeconds = durationMinutes * 60;

Map<String, String> fields = new LinkedHashMap<>();
fields.put("startedAt", startedAt);
fields.put("totalSeconds", String.valueOf(durationSeconds));
fields.put("totalMinutes", String.valueOf(durationMinutes));
redis.opsForHash().putAll(KEY_CURRENT, fields);          // HSET（批量）

redis.expire(KEY_CURRENT, durationSeconds, TimeUnit.SECONDS);  // ⭐ 灵魂
```

**第二个 `expire` 是整个人机倒计时的灵魂**：Redis 会在 120 秒后自行删掉整个 Hash，
**不需要任何定时器、不需要扫表、不需要 Quartz**。

### 2. 查剩余时间

```java
Long remaining = redis.getExpire(KEY_CURRENT, TimeUnit.SECONDS);
```

对应 Redis 的 `TTL` 命令。前端每秒调一次，所以能看到数字往下降。

### 3. 取总时长（Hash 的价值所在）

```java
Object raw = redis.opsForHash().get(KEY_CURRENT, "totalSeconds");
int totalSeconds = raw == null ? 0 : Integer.parseInt(String.valueOf(raw));
```

对应 `HGET`。有了这个，进度条在任何时刻都能算对，不依赖前端缓存。

### 4. 分钟/秒双份返回

```java
status.put("remainingSeconds", remainingSeconds);
status.put("remainingMinutes", round1(remainingSeconds / 60.0));  // 1 位小数
```

为什么后端就换算好？因为 Redis TTL 只给秒，而界面按分钟更直观。
统一在后端转，前端各处就不用重复写 `/60`，也不会出现 0.30000000000000004 这种浮点误差。

### 5. 手动停止

```java
redis.delete(KEY_CURRENT);
```

对应 `DEL`。比等自然过期更即时。

### 6. 原子计数器

```java
Long total = redis.opsForValue().increment("floating:stats:total");
```

对应 `INCR`。**原子操作**，多线程/多实例并发也不会算错（这是 Redis 的一大优势，
如果用 `get` 再 `set` 就会出现并发覆盖问题）。

---

## 六、要注意的两个坑

### 坑 1：默认序列化存进去是乱码

Spring Boot 自动配置的 `RedisTemplate` 默认用 **JDK 序列化**，写进 Redis 是这样：

```
127.0.0.1:6379> get floating:window:current
"\xac\xed\x00\x05t\x00\x132026-12-25 17:58:03"
```

用 `redis-cli` 完全看不懂。**解决**：配置类里把序列化改成 `StringRedisSerializer`（key）
+ `Jackson2JsonRedisSerializer`（value），见 `config/RedisConfig.java`。

本例的倒计时用的是 `StringRedisTemplate`（Spring Boot 自动配置好的），
它默认就是字符串序列化，所以存进去直接可读。

### 坑 2：start() 返回 active 写错了

第一版代码里 `start()` 最后调用 `buildStatus(false, ...)`，导致启动后接口返回
`active: false`，前端不启动动画。改成 `true` 才对。

**教训**：这类状态字段最好统一由一个方法生成，别在多处手写布尔值。

### 坑 3：status() 拿不到「总时长」→ totalSeconds 返回 -1

改分钟维度时暴露出来的。第一版只往 String 写了启动时间：

```java
redis.opsForValue().set(key, startedAt, durationSeconds, SECONDS);  // 只存了时间
```

于是 `status()` 里只有 `TTL`（剩余），**没有总时长**，进度条永远算不出来，
接口只能返回 `"totalSeconds": -1`。

**两种解法**：

| 解法 | 做法 | 评价 |
|---|---|---|
| 前端自己记 | 前端 `start` 时记下 `分钟×60`，刷新页面后靠 `remainingSeconds` 兜底 | 只能糊过去，刷新后进度条会错 |
| **后端存全（选了这个）** | 改成 Hash，把 `totalSeconds` 一起存进去 | 任何时刻、任何客户端都能算对 |

**通用教训**：凡是「进度」「比率」类展示，分母（总量）必须和分子（剩余）来自**同一个可信源头**，
否则页面一刷新、换个客户端就露馅。这正是 Hash 相对 String 的实用价值——
**它让"一组相关字段"共享同一个 TTL，天然适合"一次性任务"这类对象**。

---

## 七、接口一览

| 方法 | 路径 | 请求体 | 说明 |
|---|---|---|---|
| POST | `/api/floating/start` | `{"durationMinutes": 2}` | 启动飘窗（1 ~ 60 分钟） |
| GET | `/api/floating/status` | - | 查状态（前端每秒调） |
| POST | `/api/floating/stop` | - | 手动停止 |

**返回示例**（启动 2 分钟后的 status）：
```json
{
  "active": true,
  "remainingSeconds": 119,
  "remainingMinutes": 2.0,
  "totalSeconds": 120,
  "totalMinutes": 2.0,
  "startedAt": "2026-12-25 18:21:02",
  "totalCount": 7,
  "redisKey": "floating:window:current"
}
```

字段含义：

| 字段 | 含义 |
|---|---|
| `active` | 飘窗是否在飘（等价于「Redis 里 key 还存在吗」） |
| `remainingSeconds` | 剩余秒数，就是 Redis 的 `TTL` 原始值 |
| `remainingMinutes` | 剩余分钟，保留 1 位小数 |
| `totalSeconds` / `totalMinutes` | 本次总时长（从 Hash 读，刷新页面也不丢） |
| `totalCount` | 历史累计启动次数（INCR 计数器） |

---

## 八、验证结果（实测）

| 验证项 | 结果 |
|---|---|
| 启动 2 分钟 | ✅ 返回 `remainingSeconds: 120`、`totalSeconds: 120`、Redis TTL = 120 |
| 1 秒后再查 | ✅ `remainingSeconds: 119`，`totalSeconds` 仍为 120（不跟着掉）|
| 启动 1 分钟 / 10 分钟 | ✅ 分别返回 60 / 600 秒，换算正确 |
| Redis 内部结构 | ✅ `type` = `hash`，`hgetall` 三个字段齐全 |
| 到期后 | ✅ `active: false`，`exists` = 0，TTL = **-2**（key 被 Redis 自动删）|
| 累计计数 | ✅ `totalCount` 保留（这个 key 没设过期）|
| 手动停止 | ✅ `DEL` 后 `exists` = 0 |
| 参数校验 | ✅ 0 分钟、61 分钟、缺参数都返回中文错误提示 |
| 前端快捷按钮 | ✅ 1 / 2 / 5 / 10 分钟四个按钮，点了自动填进输入框 |
| 前端倒计时 | ✅ 显示 `m:ss` 格式（如 `2:11`）+ 「2.2 分钟」，进度条按 `剩余/总时长` 走 |

---

## 九、手工验证技巧（自己练手用）

```bash
# 进到 redis 目录（便携版，没配环境变量）
cd /d D:\workbuddy\tools\redis

# 1. 看所有飘窗相关的 key
redis-cli keys "floating:*"

# 2. 看剩余时间（-2 = 已过期，-1 = 永不过期）
redis-cli ttl floating:window:current

# 3. 看结构类型（应该是 hash）
redis-cli type floating:window:current

# 4. 看 Hash 里存了什么（三个字段）
redis-cli hgetall floating:window:current
#   startedAt      2026-12-25 18:21:02
#   totalSeconds   120
#   totalMinutes   2

# 5. 只取总时长
redis-cli hget floating:window:current totalSeconds

# 6. 手动造一个 10 秒过期的 key（不需要后端也能练）
redis-cli set test:key "hello" EX 10
redis-cli ttl test:key

# 7. 查看所有 key 数量
redis-cli dbsize
```

---

## 十、下一步可以练什么

- [ ] 加「暂停/继续」：用 `PERSIST`（去掉过期时间）+ 重新 `EXPIRE` 恢复
- [ ] **注意暂停要先把 TTL 剩余值存进 Hash**，否则 `PERSIST` 一执行剩余时间就丢了
- [ ] 支持多个飘窗：key 改成 `floating:window:{id}`，用 `keys` 或 `SCAN` 遍历
- [x] ~~换成 RedisTemplate 的 Hash 结构存多个字段（opsForHash）~~ ← 已经做了
- [ ] 把飘窗配置（颜色/文字/速度）加成 Hash 的第 4、5 个字段
- [ ] 学 Redis 的 `SETNX` 做「同一时间只允许一个飘窗」的分布式锁
- [ ] 前端加 WebSocket，把「每秒轮询」改成「服务端推送」

---

## 十一、启动顺序（重要）

```
1. start-mysql.bat     → 3306
2. start-redis.bat     → 6379
3. start-backend.bat   → 8080（会检查 MySQL，但不会检查 Redis）
4. 浏览器打开 http://localhost:8080/frontend/floating.html
```

⚠️ **Redis 没启动时**，后端能启动成功（Redis 是懒连接），
但访问飘窗接口会报 `Unable to connect to Redis`。看到这个错误先去启动 Redis。
