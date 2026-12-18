package com.example.backend.mapper;

import com.example.backend.model.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户数据访问（MyBatis 版）。
 *
 * <p>和 JPA 的 UserRepository 对比：
 * <ul>
 *   <li>JPA：只要继承 JpaRepository 接口，方法都不用声明，SQL 由框架自动生成</li>
 *   <li>MyBatis：SQL 全部由我们自己写——方法写在接口里，SQL 写在
 *       resources/mapper/UserMapper.xml 里（或直接写在注解里），MyBatis 负责把
 *       方法调用和 SQL 对应起来，并把查询结果映射成 User 对象</li>
 * </ul>
 *
 * <p>@Mapper 注解：让 MyBatis 扫描到这个接口，并在启动时生成代理实现类（和 JPA 一样，没有手写实现类）。
 * <p>@Param：SQL 里用 #{id} 取参数；单参数可以省，多参数和可读性考虑建议都加。
 */
@Mapper
public interface UserMapper {

    // ===== 以下方法对应的 SQL 在 resources/mapper/UserMapper.xml 里 =====

    /** 查询全部用户：SELECT ... FROM t_user */
    List<User> findAll();

    /** 按主键查询：找不到时返回 null */
    User findById(@Param("id") Long id);

    /** 新增用户：INSERT 后数据库自增的 id 会回填到入参 user.id 上 */
    int insert(User user);

    /** 按主键更新：返回受影响的行数（0 表示 id 不存在） */
    int update(User user);

    /** 按主键删除：返回受影响的行数 */
    int deleteById(@Param("id") Long id);

    /** 统计年龄大于指定值的用户数（XML 里演示了带条件的 SELECT） */
    int countOlderThan(@Param("age") int age);

    // ===== 以下方法直接演示「注解里写 SQL」：不用 XML，@Select 里就是完整 SQL =====

    /** 按名字模糊查询：CONCAT 拼出 %关键字%，#{} 是预编译占位符，能防 SQL 注入 */
    @Select("SELECT id, name, age FROM t_user WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY id")
    List<User> searchByName(@Param("keyword") String keyword);

    /** 统计用户总数 */
    @Select("SELECT COUNT(*) FROM t_user")
    int count();
}
