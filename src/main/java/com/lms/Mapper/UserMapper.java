package com.lms.Mapper;

import com.lms.Model.Entity.Users;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper{

    /**
     * 根据用户名查询用户
     */
    Users selectByUsername(@Param("username") String username);
}
