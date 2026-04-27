package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Model.Dto.ResetPasswordDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Vo.UserProfileVO;
import com.lms.Service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "用户个人信息模块", description = "用户个人信息相关操作")
@Slf4j
@RestController
public class UserController {

    @Resource
    private UserService userService;

    @Operation(summary = "更新个人信息")
    @PostMapping("/updateInform")
    public Result<?> updateUser(@RequestBody @Validated UserDTO user) {
        userService.updateUser(user);
        return Result.success("个人信息更新成功");
    }

    @Operation(summary = "修改密码（登录后修改）")
    @PostMapping("/resetPassword")
    public Result<?> resetPassword(@RequestBody @Validated ResetPasswordDTO request) {
        userService.resetPassword(request);
        return Result.success("密码修改成功");
    }

    @Operation(summary = "查询个人信息")
    @GetMapping("/user/profile")
    public Result<UserProfileVO> getProfile() {
        UserProfileVO profile = userService.getProfile();
        return Result.success(profile);
    }
}