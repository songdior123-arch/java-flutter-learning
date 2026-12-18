package com.example.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 后端启动类。
 *
 * <p>学习方法：
 * 1. @SpringBootApplication 等价于三个注解的组合：
 *    - @SpringBootConfiguration  ：标明这是配置类
 *    - @EnableAutoConfiguration  ：让 Spring Boot 根据引入的依赖自动装配
 *    - @ComponentScan            ：扫描本包及其子包下的 @Component/@Service/@RestController
 * 2. SpringApplication.run() 会启动内嵌的 Tomcat，并监听 application.properties 里配置的端口（默认 8080）。
 * 3. 本项目中的各种常规入口：控制台启动、IDEA 右键启动。
 */
@SpringBootApplication
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}