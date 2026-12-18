package com.example.backend.controller;

import com.example.backend.model.User;
import com.example.backend.repository.UserRepository;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 用户管理 REST 接口 —— 数据库版 CRUD。
 *
 * <p>和内存版相比：不再自己维护 Map，数据读写全部交给 UserRepository
 * （Spring Data JPA 自动实现），数据真正落到 MySQL 的 t_user 表里。
 *
 * <p>接口一览：
 * <ul>
 *   <li>GET    /api/users         查询所有用户（SELECT）</li>
 *   <li>POST   /api/users         新增用户（INSERT）</li>
 *   <li>DELETE /api/users/{id}    按 id 删除用户（DELETE）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository userRepository;

    /** 构造器注入：Spring 自动把 UserRepository 的实现传进来（推荐写法） */
    public UserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** 查询全部用户 */
    @GetMapping
    public List<User> list() {
        return userRepository.findAll();
    }

    /** 新增用户 */
    @PostMapping
    public User create(@RequestBody User user) {
        // id 由数据库自增生成，忽略前端可能传的 id
        user.setId(null);
        return userRepository.save(user);
    }

    /** 按 id 删除用户，返回是否删除成功 */
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        boolean existed = userRepository.existsById(id);
        if (existed) {
            userRepository.deleteById(id);
        }
        return Collections.singletonMap("deleted", existed);
    }
}