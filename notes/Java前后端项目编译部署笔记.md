# Java 前后端项目编译部署实战笔记

> 日期：2026-12-17 ｜ 目标：从零走通「写代码 → 编译 → 打包 → 部署 → 前后端联调」全流程

---

## 一、项目概览

一个极简前后端分离项目：

- **后端**：Spring Boot 2.7.18（Java 8 兼容），REST API + 内存用户 CRUD
- **前端**：纯 HTML + CSS + JS（无 Node 构建依赖），VS Code 编辑
- **编辑器**：IDEA 打开后端；VS Code 打开前端

### 目录结构

```
D:\workbuddy\2026-12-17-18-12-27\
├── backend\                              ← IDEA 打开
│   ├── pom.xml                           ← Maven 配置
│   └── src\main\java\com\example\backend\
│       ├── BackendApplication.java       ← 启动类（main 入口）
│       ├── controller\
│       │   ├── HelloController.java      ← GET /api/hello
│       │   ├── UserController.java       ← /api/users CRUD
│       │   └── RootController.java       ← GET / 友好提示页
│       ├── config\
│       │   ├── CorsConfig.java           ← 跨域放开
│       │   └── WebConfig.java            ← /frontend/** 静态资源映射
│       └── model\User.java               ← 用户实体
├── frontend\                             ← VS Code 打开
│   ├── index.html
│   ├── style.css
│   └── app.js
└── tools\apache-maven-3.9.9\             ← 便携 Maven
```

---

## 二、环境与工具

| 项 | 版本 / 位置 | 备注 |
|---|---|---|
| JDK | 1.8.0_66 | 所以选 Spring Boot 2.7.18（3.x 要 JDK17+） |
| Maven | 3.9.9 @ `D:\workbuddy\tools\apache-maven-3.9.9` | 阿里云镜像 + 本地仓库 `D:\workbuddy\tools\maven-repo` |
| IntelliJ IDEA | Community 2021.3 | `D:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2021.3` |
| VS Code | 1.146 | `D:\Programs\Microsoft VS Code`，新版结构用 `bin\code.cmd` 启动 |

### Maven 配置要点（`conf/settings.xml`）

```xml
<localRepository>D:/workbuddy/tools/maven-repo</localRepository>
<mirrors>
  <mirror>
    <id>aliyun</id>
    <url>https://maven.aliyun.com/repository/public</url>
    <mirrorOf>*</mirrorOf>
  </mirror>
</mirrors>
```

---

## 三、完整流程

```
写代码(.java/.html)
   │
   ▼
mvn clean package         ← 编译：.java → .class，测试，打包
   │  （首次构建下载依赖较慢，之后秒级）
   ▼
target/backend-1.0.0.jar   ← 17MB 可执行 jar（代码+依赖+内嵌Tomcat）
   │
   ▼
java -jar target/backend-1.0.0.jar   ← 部署运行
   │  Tomcat 监听 8080，约 3.8 秒启动
   ▼
浏览器/前端页面 fetch 接口 → 联调
```

### Step 1｜编译打包

```bash
cd D:\workbuddy\2026-12-17-18-12-27\backend
D:\workbuddy\tools\apache-maven-3.9.9\bin\mvn package
```

Maven 关键阶段（`mvn package` 会依次走完）：

| 阶段 | 做什么 |
|---|---|
| `clean` | 删除旧 `target` |
| `compile` | `.java` → `.class`（输出到 `target/classes`）|
| `test` | 运行测试（`BackendApplicationTests` 上下文启动测试）|
| `package` | 打成 jar；Spring Boot 插件 repackage 成**可执行 jar** |

成功标志：
```
Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
Building jar: ...\target\backend-1.0.0.jar
BUILD SUCCESS
```

### Step 2｜部署运行

```bash
java -jar target/backend-1.0.0.jar
```

启动日志关键两行：
```
Tomcat started on port(s): 8080 (http)
Started BackendApplication in 3.8xx seconds
```

验证接口：

```bash
curl http://localhost:8080/api/hello
curl http://localhost:8080/api/users
```

### Step 3｜前端联调

浏览器访问（两种方式均可）：

- 经后端静态映射：`http://localhost:8080/frontend/index.html`
- VS Code 装 Live Server 直接打开 `frontend/index.html`（跨域已放开）

---

## 四、踩坑记录（都是真实的）

### 1. Windows 下重新打包失败：jar 被占用

**现象**：`mvn package` 报
`Unable to rename backend-1.0.0.jar ... -> BUILD FAILURE`

**原因**：旧的 `java -jar` 进程还在跑，Windows 锁住了 jar 文件。

**正确部署顺序**：

> **停旧服务 → 重新打包 → 启动新版本**

```bash
# 找占 8080 的进程并结束
netstat -ano | grep ":8080" | grep -i listen
taskkill /PID <pid> /F
```

### 2. 访问 `http://localhost:8080/` 出现 Whitelabel Error Page (404)

**结论**：这**恰恰说明后端已经启动成功**！

- 若服务没起来，浏览器是「无法访问此网站 / 连接被拒绝」
- 看到 Spring Boot 的 WhiteLabel 页 = Tomcat 活着、只是该路径没有映射

**解决**：新增 `RootController` 映射 `GET /`，返回友好 HTML 提示页（200）。

### 3. 根路径提示页里 `frontend/index.html` 点击无效

**原因**：前端文件在 backend 工程外部，Spring Boot 默认不提供；文字也不是链接。

**解决**：
- 新增 `WebConfig`，`addResourceHandlers` 把 `file:D:/.../frontend/` 映射到 `/frontend/**`
- `RootController` 里的文字改成 `<a href='/frontend/index.html'>` 链接

### 4. 其他环境小坑

- **IDEA 启动带项目路径**：直接用 `Start-Process` 传项目路径，否则只停在欢迎页
- **VS Code 1.146 新结构**：核心资源在版本哈希目录 `69047191fc\resources\app`，需用 `bin\code.cmd` 启动（直接调 `Code.exe` 会报 Cannot find module）

---

## 五、命令速查

| 操作 | 命令 |
|---|---|
| 编译打包 | `cd backend && mvn package` |
| 跳过测试打包 | `mvn package -DskipTests` |
| 启动服务 | `java -jar target/backend-1.0.0.jar` |
| 查 8080 占用 | `netstat -ano \| grep ":8080" \| grep -i listen` |
| 停服务 | `taskkill /PID <pid> /F` |
| 验证接口 | `curl http://localhost:8080/api/hello` |
| 前端页面 | `http://localhost:8080/frontend/index.html` |

---

## 六、接口一览

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/` | 友好提示页（HTML） |
| GET | `/api/hello` | 连通性测试 |
| GET | `/api/users` | 用户列表（MySQL `t_user` 表） |
| POST | `/api/users` | 新增用户 `{"name":"张三","age":18}` |
| DELETE | `/api/users/{id}` | 删除用户 |
| GET | `/frontend/index.html` | 前端页面 |

---

## 七、下一步练习建议

- [ ] 在 IDEA 里右键 `BackendApplication` → Run（先停后台实例腾出 8080）
- [ ] 改 `HelloController` 返回内容，重新编译看变化
- [ ] 给 `UserController` 加 `GET /api/users/{id}` 按 ID 查询
- [ ] 用 IDEA 右侧 Maven 面板点 `package` / `clean`，不敲命令
- [ ] 接入 MySQL 做持久化（把内存 Map 换掉）→ ✅ 已完成，见第八节
- [ ] 给 `UserController` 加 `GET /api/users/{id}` 按 ID 查询（可在 Repository 基础上直接 `findById`）

---

## 八、接入 MySQL（数据库持久化）

> 目标：把内存 `Map` 换成真正的数据库，学习「实体 → 表 → 仓库 → 接口」整条链路。

### 8.1 数据库层的层级关系

```
HTTP 请求 → UserController（接请求）
              │ 调用
              ▼
         UserRepository（数据访问，JpaRepository 接口，Spring 自动生成实现）
              │ Hibernate 生成 SQL
              ▼
         MySQL 数据库 demo.t_user 表
```

### 8.2 安装启动 MySQL（便携版，无需安装服务）

```bash
# 1. 下载解压 mysql-8.0.29-winx64.zip 到 D:\workbuddy\tools\
# 2. 写 my.ini（basedir / datadir / port=3306 / bind-address=127.0.0.1 / utf8mb4）
# 3. 初始化数据目录（root 初始为空密码）
D:\workbuddy\tools\mysql-8.0.29-winx64\bin\mysqld --defaults-file=D:/workbuddy/tools/my.ini --initialize-insecure --console

# 4. 启动数据库（后台常驻）
D:\workbuddy\tools\mysql-8.0.29-winx64\bin\mysqld --defaults-file=D:/workbuddy/tools/my.ini --console

# 5. 建库
mysql -u root -h 127.0.0.1 -e "CREATE DATABASE demo CHARACTER SET utf8mb4;"

# 6. 查看数据
mysql -u root -h 127.0.0.1 -D demo -e "SELECT * FROM t_user;"
```

> 注意：`D:\workbuddy\tools\mysql-data` 是数据目录，**不要删**，删了数据就没了。

### 8.3 后端改动（4 步）

**① pom.xml 加两个依赖**

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
    <scope>runtime</scope>
</dependency>
```

> ⚠️ 坑：Spring Boot 2.7.18 管理的 MySQL 驱动坐标是 `com.mysql:mysql-connector-j`，
> 不是老的 `mysql:mysql-connector-java`（写错会报 `version is missing`）。

**② User 实体加 JPA 注解**（`model/User.java`）

```java
@Entity
@Table(name = "t_user")          // 映射到表 t_user
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // 主键自增
    private Long id;
    @Column(nullable = false, length = 50)
    private String name;
    private Integer age;
    // getter / setter 略
}
```

**③ 新建 UserRepository**（`repository/UserRepository.java`）

```java
public interface UserRepository extends JpaRepository<User, Long> {
}
```

不用写实现，`findAll` / `save` / `findById` / `deleteById` / `existsById` 全都有。

**④ UserController 改用仓库**（构造器注入）

```java
private final UserRepository userRepository;

public UserController(UserRepository userRepository) {   // 构造器注入
    this.userRepository = userRepository;
}

@GetMapping        public List<User> list()   { return userRepository.findAll(); }
@PostMapping       public User create(User u) { u.setId(null); return userRepository.save(u); }
@DeleteMapping("/{id}") public Map<String,Object> delete(Long id) { ... }
```

**⑤ 首次启动初始化数据**：`config/DataInitializer.java`（`CommandLineRunner`）
表里 `count() == 0` 时插入「阿伟」「小美」，之后重启不会重复插。

### 8.4 application.properties 数据源配置

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/demo?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true
spring.datasource.username=root
spring.datasource.password=
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

spring.jpa.hibernate.ddl-auto=update   # 启动时自动建表/补字段
spring.jpa.show-sql=true               # 控制台打印 SQL
spring.jpa.open-in-view=false
```

### 8.5 验证持久化（关键一步）

1. 启动日志出现 Hibernate 建表 SQL：
   `create table t_user (id bigint not null auto_increment, age integer, name varchar(50) not null, primary key (id)) engine=InnoDB`
2. 调接口新增「小红」→ 直接查库：`SELECT * FROM t_user;` → 有 `3 小红 29`
3. **重启后端** → 再查 `/api/users` → 小红还在 ✅（内存版会丢失，数据库版不会）
4. 重启日志里没有 `create table`、没有重复 `insert`（`count` 不为 0，初始化跳过）

### 8.6 数据库速查

| 操作 | 命令 |
|---|---|
| 启动 MySQL | `mysqld --defaults-file=D:/workbuddy/tools/my.ini --console` |
| 连接 | `mysql -u root -h 127.0.0.1 -D demo` |
| 查用户表 | `SELECT * FROM t_user;` |
| 看表结构 | `SHOW CREATE TABLE t_user\G` |
| 手动插入 | `INSERT INTO t_user(name, age) VALUES('测试', 20);` |
