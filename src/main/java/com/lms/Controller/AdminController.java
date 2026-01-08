package com.lms.Controller;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Model.Entity.Users;
import com.lms.Service.BorrowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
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

    @Resource
    BorrowService borrowService;

    @Resource
    private AccountMapper accountMapper;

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
    @DeleteMapping("/deleteUser")
    @Operation(summary = "删除用户")
    public Result DeleteUser(@RequestBody UserDTO userDTO){

        if(!accountMapper.existsByUsername(userDTO.getUsername())){
            return Result.error("用户不存在");
        }

        Users user = accountMapper.findByUsername(userDTO.getUsername());

        // 检查用户是否有未还书籍
        if (!borrowService.listUserRecords(user.getUserId()).isEmpty()) {
            return Result.error("用户有未还书籍，不能删除");
        }

        // 检查用户是否有未还罚款
        if (borrowService.hasUnpaidFines(userDTO.getUsername())) {
            return Result.error("用户有未还罚款，不能删除");
        }



        return Result.success();
    }

}
