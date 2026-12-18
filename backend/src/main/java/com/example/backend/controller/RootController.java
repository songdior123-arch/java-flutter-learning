package com.example.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 根路径 "/" 映射：直接访问 http://localhost:8080 时给一个友好提示页，
 * 而不是 Spring Boot 默认的 Whitelabel Error Page（404）。
 *
 * <p>注意：它和 HelloController 的 @RequestMapping("/api") 互不影响，
 * 这里是独立的 "/" 路径。
 */
@RestController
public class RootController {

    @GetMapping(value = "/", produces = "text/html;charset=UTF-8")
    public String home() {
        return "<!DOCTYPE html>"
                + "<html lang='zh-CN'><head><meta charset='UTF-8'><title>后端服务已启动</title>"
                + "<style>body{font-family:'Microsoft YaHei',sans-serif;background:#f0f4f8;color:#1f2937;"
                + "padding:48px 24px;} .box{max-width:560px;margin:0 auto;background:#fff;border-radius:12px;"
                + "padding:32px;box-shadow:0 1px 3px rgba(0,0,0,.08);} h1{font-size:22px;margin-bottom:8px;}"
                + "p{color:#6b7280;font-size:14px;margin:8px 0;} a{color:#2563eb;text-decoration:none;}"
                + "a:hover{text-decoration:underline;} code{background:#f3f4f6;padding:2px 6px;"
                + "border-radius:4px;color:#d33;font-size:13px;} li{margin:8px 0;font-size:14px;}</style>"
                + "</head><body><div class='box'>"
                + "<h1>✅ 后端服务已启动</h1>"
                + "<p>Spring Boot 运行在 <code>http://localhost:8080</code>，可以访问下面这些接口：</p>"
                + "<ul>"
                + "<li><a href='/api/hello'>GET /api/hello</a> — 连通性测试</li>"
                + "<li><a href='/api/users'>GET /api/users</a> — 用户列表（内存演示）</li>"
                + "</ul>"
                + "<p>👉 <a href='/frontend/index.html'>打开前端页面（frontend/index.html）</a></p>"
                + "</div></body></html>";
    }
}