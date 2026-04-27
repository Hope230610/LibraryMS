package com.lms.Service;

import com.lms.Model.Dto.UserDTO;

import java.util.Map;

public interface AdminService {

    // ==================== 用户管理 ====================

    // 修改用户状态  userDTO 用户信息DTO
    void ModifyStatus(UserDTO userDTO);

    // 批量添加用户  userList 用户信息DTO列表  return 成功数量和失败列表
    Map<String, Object> batchAddUser(String userList);

    void deleteUser(String username, Long currentUserId);


}
