package com.lms.Service.impl;

import com.lms.Exception.BusinessException;
import com.lms.Mapper.AccountMapper;
import com.lms.Mapper.BookReservationMapper;
import com.lms.Mapper.BorrowRecordMapper;
import com.lms.Mapper.FineMapper;
import com.lms.Model.Dto.UserDTO;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Users;
import com.lms.Service.AdminService;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class AdminServiceImpl implements AdminService {

    @Resource
    AccountMapper accountMapper;

    @Resource
    PasswordEncoder passwordEncoder;

    // 修改用户状态( 0: 正常, 1: 禁用 )
    @Override
    public void ModifyStatus(UserDTO userDTO) {
        Users user = accountMapper.findByUsername(userDTO.getUsername());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }
        user.setStatus(userDTO.getStatus());
        user.setUpdateTime(LocalDateTime.now());
        accountMapper.updateUser(user);
    }

    @Resource
    private BorrowRecordMapper borrowRecordMapper;

    @Resource
    private FineMapper fineMapper;

    @Resource
    private BookReservationMapper bookReservationMapper;

    // 批量添加用户
    @Override
    public void batchAddUser(String userList) {
        if (userList == null || userList.isBlank()) {
            return;
        }

        String[] lines = userList.split("\\r?\\n");
        for (String line : lines) {
            if (line.isBlank())
                continue;

            String[] parts = line.trim().split("\\s+");
            if (parts.length < 2) {
                log.warn("跳过无效行: {}", line);
                continue;
            }

            String username = parts[0];
            String name = parts[1];

            if (accountMapper.existsByUsername(username)) {
                log.info("用户名 {} 已存在，跳过。", username);
                continue;
            }

            Users user = new Users();
            user.setUsername(username);
            user.setName(name);
            // 默认密码123456
            user.setPassword(passwordEncoder.encode("123456"));
            user.setRole("USER");
            user.setEmail("");
            user.setPhone("");
            user.setStatus(0);
            user.setCreateTime(LocalDateTime.now());
            user.setUpdateTime(LocalDateTime.now());

            accountMapper.insertUser(user);
        }
    }

    @Override
    @Transactional
    public void deleteUser(String username) {
        Users user = accountMapper.findByUsername(username);
        if (user == null) {
            throw new BusinessException("User not found");
        }
        //String userId = String.valueOf(user.getUserId());

        List<BorrowRecord> borrowRecords = borrowRecordMapper.selectBorrowRecordsByUserId(user.getUserId());
        for (BorrowRecord record : borrowRecords) {
            if (record.getStatus() == 0) {
                throw new BusinessException("User has unreturned books.");
            }
        }

        if (!fineMapper.getUnpaidByUserId(user.getUserId()).isEmpty()) {
            throw new BusinessException("User has unpaid fines.");
        }

        borrowRecordMapper.deleteBorrowRecordsByUserId(user.getUserId());
        fineMapper.deleteFineByUserId(user.getUserId());
        bookReservationMapper.deleteByUserId(user.getUserId());

        accountMapper.deleteUserById(user.getUserId());
    }
}
