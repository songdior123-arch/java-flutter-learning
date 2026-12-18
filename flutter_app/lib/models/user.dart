/// 用户数据模型。
///
/// Flutter 里没有 Java 那样的注解反射自动映射，JSON 转对象要自己写：
/// 这个类负责把后端返回的 `{"id":1,"name":"阿伟","age":28}` 转成 Dart 对象。
class User {
  final int? id;
  final String name;
  final int? age;

  const User({this.id, required this.name, this.age});

  /// JSON Map -> User 对象（读取后端数据时用）
  factory User.fromJson(Map<String, dynamic> json) {
    return User(
      id: json['id'] as int?,
      name: json['name'] as String? ?? '',
      age: json['age'] as int?,
    );
  }

  /// User 对象 -> JSON Map（提交给后端时用）
  /// 注意：不传 id，因为 id 由 MySQL 自增生成
  Map<String, dynamic> toJson() {
    return {'name': name, 'age': age};
  }
}
