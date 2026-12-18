# flutter_learning_app

用于学习 Flutter 的独立前端项目，对接现有的 Spring Boot + MySQL 后端（`../backend`）。

## 一、项目定位

| 项 | 说明 |
|---|---|
| 位置 | `D:\workbuddy\2026-12-17-18-12-27\flutter_app`（独立目录，不影响 backend / frontend） |
| 技术 | Flutter 3.50.3 + Dart 3.14.3，Material 3 |
| 运行平台 | Web（Chrome，8081 端口） |
| 对接后端 | `http://localhost:8080/api`（用户列表 CRUD + 连通测试） |
| 状态管理 | 原生 `StatefulWidget + setState`（入门阶段不引入第三方框架） |

## 二、目录结构

```
flutter_app/
├── lib/
│   ├── main.dart                 # 入口：MaterialApp + 底部导航（首页）
│   ├── models/
│   │   └── user.dart             # User 模型：fromJson / toJson
│   ├── services/
│   │   └── api_service.dart      # 网络层：封装 GET/POST/DELETE 请求
│   └── pages/
│       ├── users_page.dart       # 用户管理页：列表 + 新增对话框 + 删除
│       └── hello_page.dart       # 连通性测试页：调用 /api/hello 显示 JSON
├── test/widget_test.dart         # 单元测试：User 模型 JSON 解析
├── tool/serve_web.js             # 极简静态服务器（托管 build/web 到 8081）
├── web/                          # Web 平台模板文件
└── pubspec.yaml                  # 依赖：flutter、material_ui、http
```

## 三、怎么运行

### 方式 A：直接访问（当前已启动）

浏览器打开 **http://127.0.0.1:8081**（后端 8080 需在运行）。

### 方式 B：开发模式（推荐自己练手时用，支持热重载）

在自己的终端（不经过沙箱）里执行：

```bash
cd D:\workbuddy\2026-12-17-18-12-27\flutter_app
flutter run -d chrome
```

改完代码保存会自动热重载（Hot Reload），秒级看到界面变化。

### 方式 C：构建产物 + 静态服务器（当前 8081 的跑法）

```bash
flutter build web --release --no-web-resources-cdn
node tool/serve_web.js
```

> `--no-web-resources-cdn`：让 CanvasKit 引擎文件打包到本地，国内不依赖 Google CDN。

### 启动顺序（完整联调）

1. MySQL：`D:\workbuddy\tools\mysql-8.0.29-winx64\bin\mysqld.exe --defaults-file=D:\workbuddy\tools\my.ini --console`
2. 后端：`cd backend && java -jar target/backend-1.0.0.jar`
3. Flutter：方式 A/B/C 任选

## 四、核心代码怎么读

### 1. 入口 `lib/main.dart`

- `runApp(const FlutterLearningApp())`：Flutter 的启动入口，对应 JS 的挂载根节点
- `MaterialApp`：配置主题 `ThemeData(colorSchemeSeed: Colors.blue)` 和首页
- `HomePage`：`IndexedStack` + `NavigationBar` 实现底部两个 Tab，`IndexedStack` 会保留各页面状态

### 2. 网络层 `lib/services/api_service.dart`

和前端 `app.js` 的 `fetch` 一一对应：

| Flutter 方法 | HTTP 请求 | 对应后端接口 |
|---|---|---|
| `hello()` | `GET /api/hello` | `HelloController` |
| `getUsers()` | `GET /api/users` | `UserController.list()` |
| `addUser(name, age)` | `POST /api/users` | `UserController.create()` |
| `deleteUser(id)` | `DELETE /api/users/{id}` | `UserController.delete()` |

要点：
- 用 `http` 包发请求，返回 `Response`
- 中文响应必须 `utf8.decode(resp.bodyBytes)`，否则可能乱码
- 统一 `_ensureOk` 检查状态码，非 2xx 抛异常
- `baseUrl` 以后跑 Android 模拟器要改成 `http://10.0.2.2:8080/api`

### 3. 用户页 `lib/pages/users_page.dart`

Flutter 最重要的「状态驱动 UI」套路：

1. `initState()` 里调 `_loadUsers()` 首次加载
2. `_loadUsers()` 中 `await _api.getUsers()` 后 **`setState(() { ... })`**，框架会自动重建界面
3. 三种界面状态：`_loading` → 转圈；`_error` → 错误页 + 重试按钮；正常 → `ListView.separated` 渲染列表
4. 新增：`showDialog` + `AlertDialog` + 两个 `TextField`，保存后 `Navigator.pop(true)` 关闭并刷新列表
5. 删除：先弹确认框，确认后 `DELETE` 再刷新
6. `RefreshIndicator` 实现下拉刷新，`FloatingActionButton` 是右下角新增按钮

### 4. 模型 `lib/models/user.dart`

Dart 没有注解反射自动映射，`fromJson` / `toJson` 手写即可，逻辑很简单。

## 五、Flutter 必备概念速记

| 概念 | 一句话解释 |
|---|---|
| Widget | 界面上的一切都是 Widget（文本、按钮、布局），类似组件 |
| StatelessWidget | 无状态组件，数据不可变 |
| StatefulWidget + State | 有状态组件，`setState` 触发重建 |
| `setState` | 告诉框架「状态变了，重新 build」 |
| `Future` / `async` / `await` | Dart 的异步语法，对应 JS 的 Promise / async / await |
| `mounted` | 异步回来后判断页面是否还活着，避免销毁后 setState 报错 |
| `BuildContext` | 组件在树中的位置，找主题、弹窗、跳转都要用 |

## 六、怎么练手（按难度递增）

- [ ] 改 `hello_page.dart` 的文字，重新构建看效果
- [ ] 给 `User` 加一个 `email` 字段：Java 后端加字段 → Flutter 模型加字段 → 列表显示
- [ ] 给后端加 `PUT /api/users/{id}`，Flutter 加「编辑」按钮复用新增对话框
- [ ] 列表顶部用 `Card` 包一层，换不同 `colorSchemeSeed` 看主题变化
- [ ] 引入 `provider` 或 `riverpod` 做状态管理（先把原生 setState 用熟）

## 七、常见问题

- **页面显示「加载失败，请确认后端已启动」**：后端 8080 没起来，或 MySQL 没起来（执行第三种启动顺序）
- **`flutter` 命令找不到**：已配置用户环境变量，重开一个终端即可
- **`flutter run` 报 reg.exe 错误**：在普通终端运行，不要用受限的沙箱环境
- **修改后端后 Flutter 页面没变化**：Flutter 页面每次下拉刷新/重启页面会重新请求接口；后端重启后点刷新按钮即可
