package com.example.backend.repository;

import com.example.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 用户数据访问接口。
 *
 * <p>Spring Data JPA 的魔法：只需要继承 JpaRepository<User, Long>，
 * 不用写一行实现代码，Spring 会在启动时自动生成实现类，自带：
 *   findAll()、findById()、save()、deleteById()、count() 等常用方法。
 *
 * <p>两个泛型参数：<实体类型, 主键类型>。
 * 以后想加"按名字查用户"，只要在接口里加一行方法声明即可（如 findByAgeGreaterThan）。
 */
public interface UserRepository extends JpaRepository<User, Long> {
}