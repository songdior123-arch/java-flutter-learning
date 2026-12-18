package com.example.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 静态资源映射：把项目根目录下的 frontend 文件夹暴露到 /frontend/** 路径。
 *
 * <p>为什么需要它？
 * 前端文件 frontend/index.html 在 backend 工程外边（前后端分离目录），
 * Spring Boot 默认只认识自己 classpath:/static 下的静态资源。
 * 这里加一条映射：浏览器访问 http://localhost:8080/frontend/index.html
 * 就能直接看到 VS Code 里编写的那份页面，不需要额外启动前端服务器。
 *
 * <p>注意：file: 后面必须是绝对路径（本地学习项目直接写死路径，生产环境应改为配置项）。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 前端目录的绝对路径 */
    private static final String FRONTEND_DIR = "D:/workbuddy/2026-12-17-18-12-27/frontend/";

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/frontend/**")
                .addResourceLocations("file:" + FRONTEND_DIR);
    }
}