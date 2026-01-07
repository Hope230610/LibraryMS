package com.lms.Controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.lms.Common.Result;

import com.lms.Model.Dto.BatchImportUserDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Service.AccountService;
import com.lms.Service.AdminService;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin")
@Validated
@Tag(name = "管理员模块", description = "管理员相关操作")
@Slf4j
public class AdminController {

    @Resource
    AccountService accountService;

    @Resource
    AdminService adminService;

    // public Result addAdmin(@RequestBody @Validated AccountDTO request) {
    // log.info("create:{}", request);
    // adminService.addAdmin(request);
    // return Result.success();
    // }
    @Operation(summary = "修改用户状态" )
    @PostMapping("/modifyStatus")
    public Result ModifyStatus(@RequestBody @Validated UserDTO request) {
        log.info("ModifyUser:{}", request);
        adminService.ModifyStatus(request);
        return Result.success();
    }

    // 批量添加用户
    // 以每行以username name格式给出数据（后续可以考虑以表格形式给出数据）
    @Operation(summary = "批量添加用户")
    @PostMapping(value = "/batchAddUser", produces = "application/json", consumes = "application/json")
    public Result batchAddUser(@RequestBody BatchImportUserDTO request) {
        log.info("batchAddUser length:{}", request.getUserList().length());
        adminService.batchAddUser(request.getUserList());
        return Result.success();
    }

    // 删除用户
    // 先查看是否有借书，再查看是否有罚款
    @DeleteMapping
    @Operation(summary = "删除用户")
    public Result DeleteUser(@RequestBody UserDTO userDTO){




        return Result.success();
    }

}
