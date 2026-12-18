import 'dart:convert';

import 'package:material_ui/material_ui.dart';

import '../services/api_service.dart';

/// 后端连通性测试页：点按钮调用 GET /api/hello，把返回的 JSON 显示出来。
/// 用来学习：异步请求 + loading 状态 + 错误处理 + 展示结果。
class HelloPage extends StatefulWidget {
  const HelloPage({super.key});

  @override
  State<HelloPage> createState() => _HelloPageState();
}

class _HelloPageState extends State<HelloPage> {
  final ApiService _api = ApiService();

  bool _loading = false;
  bool _success = false;
  String? _result;

  Future<void> _testBackend() async {
    setState(() {
      _loading = true;
      _result = null;
    });
    try {
      final data = await _api.hello();
      const encoder = JsonEncoder.withIndent('  ');
      if (!mounted) return;
      setState(() {
        _loading = false;
        _success = true;
        _result = encoder.convert(data);
      });
    } catch (e) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _success = false;
        _result = '请求失败：$e\n\n'
            '请先启动后端：\n'
            'cd backend\n'
            'java -jar target/backend-1.0.0.jar';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: const Text('连通性测试')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('后端接口地址', style: theme.textTheme.titleMedium),
                  const SizedBox(height: 8),
                  SelectableText(
                    '${ApiService.baseUrl}/hello',
                    style: const TextStyle(fontFamily: 'monospace'),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    'Flutter 用 http 包请求 Spring Boot；跨域已由后端 CorsConfig 放开。',
                    style: theme.textTheme.bodySmall,
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 16),
          FilledButton.icon(
            onPressed: _loading ? null : _testBackend,
            icon: _loading
                ? const SizedBox(
                    width: 16,
                    height: 16,
                    child: CircularProgressIndicator(strokeWidth: 2),
                  )
                : const Icon(Icons.wifi_tethering),
            label: Text(_loading ? '请求中...' : '测试 GET /api/hello'),
          ),
          if (_result != null) ...[
            const SizedBox(height: 16),
            Card(
              color: _success
                  ? theme.colorScheme.surfaceContainerHighest
                  : theme.colorScheme.errorContainer,
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      _success ? '✅ 后端返回' : '❌ 请求失败',
                      style: theme.textTheme.titleMedium,
                    ),
                    const SizedBox(height: 8),
                    SelectableText(
                      _result!,
                      style: const TextStyle(fontFamily: 'monospace'),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ],
      ),
    );
  }
}
