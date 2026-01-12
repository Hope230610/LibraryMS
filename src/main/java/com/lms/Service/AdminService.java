package com.lms.Service;

import com.lms.Model.Dto.UserDTO;

public interface AdminService {

    // ==================== 用户管理 ====================

    // 修改用户状态  userDTO 用户信息DTO
    void ModifyStatus(UserDTO userDTO);

    // 批量添加用户  userList 用户信息DTO列表
    void batchAddUser(String userList);

    void deleteUser(String username);


}
