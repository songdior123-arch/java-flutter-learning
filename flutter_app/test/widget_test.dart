import 'package:flutter_test/flutter_test.dart';

import 'package:flutter_learning_app/models/user.dart';

void main() {
  test('User.fromJson 能正确解析后端返回的 JSON', () {
    final user = User.fromJson({'id': 1, 'name': '阿伟', 'age': 28});
    expect(user.id, 1);
    expect(user.name, '阿伟');
    expect(user.age, 28);
  });

  test('User.toJson 只提交 name 和 age（id 由数据库生成）', () {
    const user = User(name: '小蓝', age: 20);
    expect(user.toJson(), {'name': '小蓝', 'age': 20});
  });
}
