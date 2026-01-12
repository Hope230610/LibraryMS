package com.lms.Service.impl;

import com.lms.Mapper.AccountMapper;
import com.lms.Model.Dto.AccountDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.Users;
import com.lms.Service.UserService;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Resource
    AccountMapper accountMapper;

    @Resource
    private PasswordEncoder passwordEncoder;

    @Override
    public void updateUser(UserDTO user) {

        Users users = accountMapper.findByUsername(user.getUsername());
        users.setRole(user.getRole());
        users.setName(user.getName());
        users.setPhone(user.getPhone());
        users.setEmail(user.getEmail());
        accountMapper.updateUser(users);
    }

    @Override
    public void resetPassword(AccountDTO accountDTO) {

        Users users = accountMapper.findByUsername(accountDTO.getUsername());
        String encodedPassword = passwordEncoder.encode(accountDTO.getPassword());
        users.setPassword(encodedPassword);

        accountMapper.updateUser(users);
    }
}
