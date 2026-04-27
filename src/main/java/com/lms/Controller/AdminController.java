package com.lms.Controller;

import com.lms.Exception.BusinessException;
import com.lms.Model.Entity.Users;
import com.lms.Service.BorrowService;
import com.lms.Constant.PermissionConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.lms.Common.Result;

import com.lms.Model.Dto.BatchImportUserDTO;
import com.lms.Model.Dto.UserDTO;
import com.lms.Service.AccountService;
import com.lms.Service.AdminService;
import com.lms.Utils.ThreadLocalUtil;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/admin")
@Validated
@Tag(name = "管理员模块", description = "管理员相关操作")
@Slf4j
@PreAuthorize("hasRole('" + PermissionConstants.ADMIN + "')")
public class AdminController {

    @Resource
    AccountService accountService;

    @Resource
    AdminService adminService;

    @Resource
    BorrowService borrowService;

    // public Result addAdmin(@RequestBody @Validated AccountDTO request) {
    // log.info("create:{}", request);
    // adminService.addAdmin(request);
    // return Result.success();
    // }
    @Operation(summary = "修改用户状态" )
    @PostMapping("/modifyStatus")
    public Result modifyStatus(@RequestBody @Validated UserDTO request) {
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
        java.util.Map<String, Object> result = adminService.batchAddUser(request.getUserList());
        return Result.success(result);
    }

    // 删除用户
    @DeleteMapping("/deleteUser/{username}")
    @Operation(summary = "删除用户")
    public Result deleteUser(@PathVariable String username){
        // L3: 统一使用 UserContextUtil
        Long currentUserId = com.lms.Utils.UserContextUtil.getCurrentUserId();
        adminService.deleteUser(username, currentUserId);
        return Result.success();
    }

}
