package com.lms.Service;

import com.lms.Model.Dto.ResetPasswordDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Vo.UserProfileVO;

public interface UserService {
    // 更新用户信息
    void updateUser(UserDTO user);

    // 重置密码（登录后修改）
    void resetPassword(ResetPasswordDTO request);

    // M4: 返回 VO 而非实体
    UserProfileVO getProfile();
}
