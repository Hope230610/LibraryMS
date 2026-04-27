package com.lms.Mapper;

import com.lms.Model.Entity.Users;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AccountMapper {

    // 根据用户名查找用户
    Users findByUsername(@Param("username") String username);

    // 根据用户名或邮箱查找用户
    Users findByUsernameOrEmail(@Param("principal") String principal);

    // 根据邮箱查找用户
    Users findByEmail(@Param("email") String email);

    // 检查用户名是否存在
    boolean existsByUsername(@Param("username") String username);

    // 根据ID查找用户
    Users getUserById(@Param("id") Long id);

    // 插入新用户
    void insertUser(Users user);

    // 根据ID更新用户信息
    void updateUser(Users user);

    void updateEmailVerified(@Param("userId") Long userId, @Param("emailVerified") Byte emailVerified);

    // 根据ID删除用户
    void deleteUserById(Long userId);

    // 根据条件查询用户列表
    java.util.List<Users> selectUsers(@Param("status") Integer status, @Param("keyword") String keyword);

    java.util.List<Users> selectAll();

    java.util.List<Users> selectByRole(@Param("role") String role);

}
