package com.lms.Service;

import com.lms.Model.Dto.AccountDTO;
import com.lms.Model.Entity.Users;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

public interface AccountService {

    Map<String, Object> login(AccountDTO loginDto);

    void register(AccountDTO request);

    Users findByUsername(String username);

    void logout(HttpServletRequest request);

}
