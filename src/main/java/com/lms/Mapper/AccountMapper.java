package com.lms.Mapper;

import com.lms.Model.Entity.Users;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AccountMapper {

    // 根据用户名查询用户
    Users findByUsername(@Param("username") String username);

    // 检查用户名是否存在
    boolean existsByUsername(@Param("username") String username);

    // 根据ID查询用户
    Users selectById(@Param("id") Long id);

    // 插入新用户
    void insertUser(Users user);

    // 根据ID更新用户信息
    int updateUser(Users user);

    // 根据ID删除用户
    int deleteById(@Param("id") Long id);
}