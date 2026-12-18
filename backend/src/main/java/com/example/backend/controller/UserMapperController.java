package com.example.backend.controller;

import com.example.backend.mapper.UserMapper;
import com.example.backend.model.User;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 用户管理 REST 接口 —— MyBatis 版 CRUD。
 *
 * <p>和 JPA 版 UserController（/api/users）功能一模一样，只是数据访问换成了
 * UserMapper：所有 SQL 都是我们自己在 UserMapper.xml / @Select 里写的。
 * 两套接口并存，可以分别调用对比：
 * <ul>
 *   <li>GET    /api/mybatis/users                 查询所有用户</li>
 *   <li>GET    /api/mybatis/users/{id}            按 id 查询</li>
 *   <li>POST   /api/mybatis/users                 新增用户</li>
 *   <li>PUT    /api/mybatis/users/{id}            按 id 更新</li>
 *   <li>DELETE /api/mybatis/users/{id}            按 id 删除</li>
 *   <li>GET    /api/mybatis/users/search?keyword=xx   按名字模糊查询（注解 SQL）</li>
 *   <li>GET    /api/mybatis/users/older?age=25    统计年龄大于 age 的用户数（XML SQL）</li>
 *   <li>GET    /api/mybatis/users/count           统计总数（注解 SQL）</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/mybatis/users")
public class UserMapperController {

    private final UserMapper userMapper;

    /** 构造器注入：Spring 自动把 MyBatis 生成的 UserMapper 代理实现传进来 */
    public UserMapperController(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    /** 查询全部用户 */
    @GetMapping
    public List<User> list() {
        return userMapper.findAll();
    }

    /** 按 id 查询；没有这个用户时返回空响应（200 无 body），简单演示不做 404 处理 */
    @GetMapping("/{id}")
    public User get(@PathVariable Long id) {
        return userMapper.findById(id);
    }

    /** 新增用户：id 由数据库自增生成，insert 后回填到 user.id 上 */
    @PostMapping
    public User create(@RequestBody User user) {
        user.setId(null);
        userMapper.insert(user);
        return user;
    }

    /** 按 id 更新用户：返回是否更新成功（id 不存在则 updated=false） */
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody User user) {
        user.setId(id);
        boolean updated = userMapper.update(user) > 0;
        return Collections.singletonMap("updated", updated);
    }

    /** 按 id 删除用户：返回是否删除成功 */
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        boolean deleted = userMapper.deleteById(id) > 0;
        return Collections.singletonMap("deleted", deleted);
    }

    /** 按名字模糊查询 */
    @GetMapping("/search")
    public List<User> search(@RequestParam String keyword) {
        return userMapper.searchByName(keyword);
    }

    /** 统计年龄大于 age 的用户数 */
    @GetMapping("/older")
    public Map<String, Object> older(@RequestParam int age) {
        return Collections.singletonMap("count", userMapper.countOlderThan(age));
    }

    /** 统计用户总数 */
    @GetMapping("/count")
    public Map<String, Object> count() {
        return Collections.singletonMap("count", userMapper.count());
    }
}
