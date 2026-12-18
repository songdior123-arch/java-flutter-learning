package com.example.backend.model;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * 用户实体 —— JPA 会把本类映射成数据库里的一张表。
 *
 * <p>注解说明：
 * <ul>
 *   <li>@Entity      ：声明这是一个实体类，可被 JPA 管理</li>
 *   <li>@Table       ：指定表名（这里叫 t_user，避开 user 这个易冲突的名字）</li>
 *   <li>@Id          ：主键</li>
 *   <li>@GeneratedValue(IDENTITY)：主键自增，交给数据库 AUTO_INCREMENT 生成</li>
 *   <li>@Column      ：字段约束，nullable=false 对应 NOT NULL</li>
 * </ul>
 */
@Entity
@Table(name = "t_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column
    private Integer age;

    public User() {
    }

    public User(Long id, String name, Integer age) {
        this.id = id;
        this.name = name;
        this.age = age;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }
}