package com.lms.Service.impl;

import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Users;
import com.lms.Service.UserService;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Service
@Slf4j
public class UserServiceImpl implements UserService {

    @Resource
    AccountMapper accountMapper;


    @Override
    public void updateUser(Users user) {
        accountMapper.updateUser(user);
    }
}
