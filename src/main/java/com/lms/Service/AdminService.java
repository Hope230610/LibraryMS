package com.lms.Service;

import com.lms.Model.Dto.UserDTO;

public interface AdminService {

    void ModifyStatus(UserDTO userDTO);

    void batchAddUser(String userList);


}
