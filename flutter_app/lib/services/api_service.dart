import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/user.dart';

/// 后端 API 封装类。
///
/// 对应 Java 后端 `UserController` 的三个接口：
///   GET    /api/users        查询全部用户
///   POST   /api/users        新增用户
///   DELETE /api/users/{id}   删除用户
/// 以及 HelloController 的连通测试：
///   GET    /api/hello
///
/// 学习要点：
/// 1. Flutter 用 `http` 包发请求（类似前端 JS 的 fetch）
/// 2. 地址必须是完整 URL（http://localhost:8080/...）
/// 3. 中文响应要用 utf8.decode(resp.bodyBytes)，否则可能乱码
class ApiService {
  /// 后端根地址。
  /// - Web / Windows 桌面：localhost 可以直接访问本机后端
  /// - 以后跑 Android 模拟器：要改成 http://10.0.2.2:8080/api
  static const String baseUrl = 'http://localhost:8080/api';

  static const Duration _timeout = Duration(seconds: 8);

  static const Map<String, String> _jsonHeaders = {
    'Content-Type': 'application/json',
  };

  /// 连通性测试：GET /api/hello
  Future<Map<String, dynamic>> hello() async {
    final resp = await http.get(Uri.parse('$baseUrl/hello')).timeout(_timeout);
    _ensureOk(resp);
    return jsonDecode(utf8.decode(resp.bodyBytes)) as Map<String, dynamic>;
  }

  /// 查询全部用户：GET /api/users
  Future<List<User>> getUsers() async {
    final resp = await http.get(Uri.parse('$baseUrl/users')).timeout(_timeout);
    _ensureOk(resp);
    final list = jsonDecode(utf8.decode(resp.bodyBytes)) as List<dynamic>;
    return list
        .map((item) => User.fromJson(item as Map<String, dynamic>))
        .toList();
  }

  /// 新增用户：POST /api/users
  Future<User> addUser(String name, int age) async {
    final resp = await http
        .post(
          Uri.parse('$baseUrl/users'),
          headers: _jsonHeaders,
          body: jsonEncode({'name': name, 'age': age}),
        )
        .timeout(_timeout);
    _ensureOk(resp);
    // 后端返回带自增 id 的新用户，例如 {"id":5,"name":"小蓝","age":20}
    return User.fromJson(jsonDecode(utf8.decode(resp.bodyBytes)) as Map<String, dynamic>);
  }

  /// 按 id 删除用户：DELETE /api/users/{id}
  /// 返回 true 表示确实删了一条，false 表示本来就没这条
  Future<bool> deleteUser(int id) async {
    final resp =
        await http.delete(Uri.parse('$baseUrl/users/$id')).timeout(_timeout);
    _ensureOk(resp);
    final data = jsonDecode(utf8.decode(resp.bodyBytes)) as Map<String, dynamic>;
    return data['deleted'] == true;
  }

  /// 统一的错误处理：HTTP 状态码不是 2xx 就抛异常
  void _ensureOk(http.Response resp) {
    if (resp.statusCode < 200 || resp.statusCode >= 300) {
      throw Exception('请求失败：HTTP ${resp.statusCode}');
    }
  }
}
