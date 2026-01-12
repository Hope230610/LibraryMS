package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Model.Dto.AccountDTO;
import com.lms.Model.Dto.UserDTO;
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
@Tag(name = "用户模块", description = "用户相关操作")
@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Resource
    UserService userService;

    // 个人信息更新
    @PostMapping("/updateInform")
    public Result<?> updateUser(@RequestBody UserDTO user) {
        userService.updateUser(user);
        return Result.success();
    }

    // 修改密码
    @PostMapping("/resetPassword")
    public Result<?> resetPassword(@RequestBody AccountDTO accountDTO) {
        userService.resetPassword(accountDTO);
        return Result.success();
    }
}