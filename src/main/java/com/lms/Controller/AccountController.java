package com.lms.Controller;

import com.lms.Common.Result;
import com.lms.Model.Dto.AccountDTO;
import com.lms.Service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/account")
@Validated
@Tag(name = "账户模块", description = "账户相关操作")
public class AccountController {

    @Resource
    AccountService accountService;

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(
            @Validated @RequestBody AccountDTO loginDto) {
        Map<String, Object> loginResult = accountService.login(loginDto);

        return Result.success(loginResult);
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<?> register(@RequestBody @Validated AccountDTO request) {
        log.info("create:{}", request);
        accountService.register(request);
        return Result.success();
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<?> logout(HttpServletRequest request) {

        accountService.logout(request);

        return Result.success();
    }

    // @PostMapping("/login")
    // public Result<String> login(@RequestBody LoginRequest request) {
    // String token = userService.login(
    // request.getUsername(),
    // request.getPassword());
    // return Result.success(token);
    // }
}
