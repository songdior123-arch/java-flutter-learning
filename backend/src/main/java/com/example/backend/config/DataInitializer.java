package com.example.backend.config;

import com.example.backend.model.User;
import com.example.backend.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 启动时初始化演示数据：仅当表里一条数据都没有时才插入两条。
 * 这样第一次启动能看到内容，之后重启也不会重复插入（因为 count 不为 0）。
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;

    public DataInitializer(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() == 0) {
            userRepository.save(new User(null, "阿伟", 28));
            userRepository.save(new User(null, "小美", 25));
            System.out.println(">>> 首次启动：已向 t_user 表插入两条演示数据");
        }
    }
}