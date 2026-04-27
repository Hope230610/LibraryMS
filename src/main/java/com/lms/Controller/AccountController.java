package com.lms.Controller;

import com.lms.Common.PageResult;
import com.lms.Common.Result;
import com.lms.Constant.PermissionConstants;
import com.lms.Model.Dto.LoginDTO;
import com.lms.Model.Dto.RegisterDTO;
import com.lms.Model.Dto.ResetPasswordDTO;
import com.lms.Service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/account")
@RequiredArgsConstructor
@Validated
@Tag(name = "账户模块", description = "账户相关操作")
public class AccountController {

    @Resource
    AccountService accountService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(
            @Validated @RequestBody LoginDTO loginDto) {
        Map<String, Object> loginResult = accountService.login(loginDto);

        return Result.success(loginResult);
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<?> register(@RequestBody @Validated RegisterDTO request) {
        log.info("register request: username={}, hasEmail={}",
                request.getUsername(),
                request.getEmail() != null && !request.getEmail().isEmpty());
        accountService.register(request);
        return Result.success();
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<?> logout(HttpServletRequest request) {

        accountService.logout(request);

        return Result.success();
    }

    @Operation(summary = "验证邮箱")
    @GetMapping("/verify-email")
    public Result<?> verifyEmail(@RequestParam String token) {
        accountService.verifyEmail(token);
        return Result.success("邮箱验证成功");
    }

    @Operation(summary = "找回密码（发送邮件）")
    @PostMapping("/forgot-password")
    public Result<?> forgotPassword(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        if (email == null || email.isEmpty()) {
            return Result.error("邮箱不能为空");
        }
        accountService.forgotPassword(email);
        return Result.success("如果邮箱存在，重置链接已发送");
    }

    @Operation(summary = "重置密码（验证Token并设置新密码）")
    @PostMapping("/reset-password-verify")
    public Result<?> resetPasswordVerify(@RequestBody ResetPasswordDTO request) {
        accountService.resetPasswordVerify(request.getToken(), request.getNewPassword());
        return Result.success("密码重置成功");
    }

    @Operation(summary = "重置密码（登录后修改）")
    @PostMapping("/reset-password")
    public Result<?> resetPassword(@RequestBody ResetPasswordDTO request) {
        // L3: 统一使用 UserContextUtil
        Long userId = com.lms.Utils.UserContextUtil.getCurrentUserId();

        accountService.resetPassword(userId, request.getOldPassword(), request.getNewPassword());
        return Result.success("密码修改成功");
    }

    @Operation(summary = "管理员：用户列表（分页查询）")
    @GetMapping("/admin/user-list")
    @PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
    public Result<PageResult> getUserList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String keyword) {
        PageResult result = accountService.getUserList(page, size, status, keyword);
        return Result.success(result);
    }
}
