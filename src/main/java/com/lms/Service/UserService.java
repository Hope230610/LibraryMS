package com.lms.Service;

import com.lms.Model.Dto.AccountDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.Users;

public interface UserService {
    // 更新用户信息
    void updateUser(UserDTO user);

    // 重置密码
    void resetPassword(AccountDTO accountDTO);
}
