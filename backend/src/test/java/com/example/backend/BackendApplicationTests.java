package com.example.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 最基础的"上下文启动测试"：
 * 如果 Spring 容器能顺利启动（所有 Bean 装配成功），测试即通过。
 * 这也是「编译 -> 测试 -> 打包」流水线里中间一环的体现。
 */
@SpringBootTest
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}