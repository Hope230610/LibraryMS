package com.lms.Controller;

import com.lms.Model.Entity.Users;
import com.lms.Service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "图书模块", description = "图书馆相关操作")
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    UserService userService;

    // 个人信息更新
    @PostMapping("/updateInform")
    public void updateUser(@RequestBody Users user) {
        userService.updateUser(user);
    }

}
