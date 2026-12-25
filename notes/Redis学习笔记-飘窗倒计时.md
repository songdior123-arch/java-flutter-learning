# Redis 实战学习笔记：飘窗动画 + TTL 倒计时

> 本笔记对应功能：页面上的浮窗来回飘动，可设置飘多少秒，倒计时由 Redis 的 TTL 驱动。
> 代码位置：`backend/.../service/FloatingWindowService.java` + `frontend/floating.html`

---

## 一、为什么这个功能适合学 Redis

| 需求 | 为什么用 Redis 而不是 MySQL |
|---|---|
| 「飘窗还能飘多少秒」 | 临时状态，不是业务数据，不需要落库 |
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
  ├─ 点「开始飘」 ──POST /api/floating/start {"durationSeconds":30}──┐
  │                                                                ↓
  │                                                    FloatingWindowController
  │                                                                ↓
  │                                                    FloatingWindowService.start()
  │                                                                ↓
  │                                       SET floating:window:current "时间" EX 30
  │                                                                ↓
  │                                                          ┌──────────┐
  │                                                          │  Redis   │
  │                                                          └──────────┘
  │                                                                ↑
  └─ 每秒轮询 ──GET /api/floating/status──→ status() ──TTL key──→ 返回剩余秒数
                                                                   ↓
                                                          时间到 → Redis 自动删 key
                                                                   ↓
                                                           TTL 返回 -2 → 前端停止飘窗
```

---

## 四、用到的 4 个 Redis 命令（重点）

| Redis 命令 | Spring API | 作用 | 本例用在哪 |
|---|---|---|---|
| `SET key value EX 30` | `opsForValue().set(k, v, 30, SECONDS)` | 写入 + 同时设过期 | 启动飘窗 |
| `TTL key` | `getExpire(k, SECONDS)` | 查剩余秒数 | 每秒查状态 |
| `GET key` | `opsForValue().get(k)` | 读取值 | 取启动时间 |
| `DEL key` | `delete(k)` | 立即删除 | 点「停止」 |
| `INCR key` | `opsForValue().increment(k)` | 数值自增 | 累计启动次数 |

### TTL 返回值的含义（很重要）

| 返回值 | 含义 |
|---|---|
| `>= 0` | 剩余秒数 |
| `-1` | key 存在，但**没设置过期时间**（永不过期） |
| `-2` | key **不存在**（没创建过，或已过期被删） |

代码里的判断：
```java
Long remaining = redis.getExpire(key, TimeUnit.SECONDS);
if (remaining == null || remaining < 0) {
    // -2 或 -1 → 飘窗已停止
}
```

---

## 五、核心代码解读

### 1. 写数据 + 设过期（一行搞定）

```java
String key = "floating:window:current";
redis.opsForValue().set(key, startedAt, durationSeconds, TimeUnit.SECONDS);
```

**这是整个功能最关键的一行**。`set` 的第 3、4 个参数就是过期时间，
Redis 会在 `durationSeconds` 秒后自行删除这个 key，**不需要任何定时器**。

### 2. 查剩余时间

```java
Long remaining = redis.getExpire(key, TimeUnit.SECONDS);
```

对应 Redis 的 `TTL` 命令。前端每秒调一次，所以能看到数字往下降。

### 3. 手动停止

```java
redis.delete(key);
```

对应 `DEL`。比等自然过期更即时。

### 4. 原子计数器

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

---

## 七、接口一览

| 方法 | 路径 | 请求体 | 说明 |
|---|---|---|---|
| POST | `/api/floating/start` | `{"durationSeconds": 30}` | 启动飘窗（1~3600 秒） |
| GET | `/api/floating/status` | - | 查状态（前端每秒调） |
| POST | `/api/floating/stop` | - | 手动停止 |

**返回示例**（status）：
```json
{
  "active": true,
  "remainingSeconds": 8,
  "startedAt": "2026-12-25 17:58:03",
  "totalCount": 2,
  "redisKey": "floating:window:current"
}
```

---

## 八、验证结果（实测）

| 验证项 | 结果 |
|---|---|
| 启动 12 秒飘窗 | ✅ 接口返回 `remainingSeconds: 12`，Redis TTL = 12 |
| 3 秒后查询 | ✅ `remainingSeconds: 8`，TTL = 8（同步递减）|
| 到期后 | ✅ `active: false`，`exists` = 0，TTL = **-2**（key 被 Redis 自动删）|
| 累计计数 | ✅ `totalCount` 保留（这个 key 没设过期）|
| 手动停止 60 秒飘窗 | ✅ `DEL` 后 `exists` = 0 |
| 参数校验 | ✅ 0 秒、9999 秒都返回错误提示 |
| 前端飘动动画 | ✅ 位置 `(360, 290)` → `(170, 100)`，确实在移动 |
| 前端倒计时 | ✅ 数字递减、进度条 75%、过期后飘窗隐藏 |

---

## 九、手工验证技巧（自己练手用）

```bash
# 1. 看所有飘窗相关的 key
redis-cli keys "floating:*"

# 2. 看剩余时间（-2 = 已过期，-1 = 永不过期）
redis-cli ttl floating:window:current

# 3. 看存的值
redis-cli get floating:window:current

# 4. 手动造一个 10 秒过期的 key（不需要后端也能练）
redis-cli set test:key "hello" EX 10
redis-cli ttl test:key

# 5. 查看所有 key 数量
redis-cli dbsize
```

---

## 十、下一步可以练什么

- [ ] 加「暂停/继续」：用 `PERSIST`（去掉过期时间）+ 重新 `EXPIRE` 恢复
- [ ] 支持多个飘窗：key 改成 `floating:window:{id}`，用 `keys` 或 `SCAN` 遍历
- [ ] 把飘窗配置（颜色/文字/速度）存成 JSON 对象，用 `RedisTemplate<String,Object>`
- [ ] 换成 `RedisTemplate` 的 Hash 结构存多个字段（`opsForHash()`）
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
