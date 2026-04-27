# LibraryMS API接口文档

## 项目概述

这是一个图书馆管理系统（LMS）的后端API接口文档，基于Spring Boot 3.0开发。

## 基础信息

- **基础URL**: `http://localhost:8080`
- **响应格式**:
  ```json
  {
    "code": 1,  // 1表示成功，其他值表示错误
    "msg": "success",  // 响应消息
    "data": {...}  // 响应数据
  }
  ```
- **认证方式**: JWT Token，放在请求头 `Authorization: Bearer {token}`

---

## API接口分类

### 1. 账户模块 (/account)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/account/login` | POST | 登录 | 用户登录，返回JWT Token | 无 |
| `/account/register` | POST | 注册 | 用户注册 | 无 |
| `/account/logout` | POST | 退出登录 | 用户退出登录 | 需认证 |
| `/account/verify-email` | GET | 验证邮箱 | 验证用户邮箱 | 无 |
| `/account/forgot-password` | POST | 找回密码 | 发送密码重置邮件 | 无 |
| `/account/reset-password-verify` | POST | 重置密码(验证Token) | 验证重置密码Token并设置新密码 | 无 |
| `/account/reset-password` | POST | 重置密码(登录后) | 登录后修改密码 | 需认证 |
| `/account/admin/user-list` | GET | 用户列表 | 管理员分页查询用户列表 | 管理员 |

### 2. 管理员模块 (/admin)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/admin/modifyStatus` | POST | 修改用户状态 | 管理员修改用户状态 | 管理员 |
| `/admin/batchAddUser` | POST | 批量添加用户 | 管理员批量添加用户 | 管理员 |
| `/admin/deleteUser/{username}` | DELETE | 删除用户 | 管理员删除用户 | 管理员 |

### 3. 图书模块 (/books)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/books/queryBook` | GET | 查询图书 | 根据关键词查询图书 | 用户/管理员 |
| `/books/detailBook/{id}` | GET | 查询图书详情 | 根据图书ID查询图书详情 | 用户/管理员 |
| `/books/addBook` | POST | 新增图书 | 管理员新增图书 | 管理员 |
| `/books/modifyBooks/{id}` | PUT | 修改图书 | 管理员修改图书信息 | 管理员 |
| `/books/deleteBook/{id}` | DELETE | 删除图书 | 管理员删除图书 | 管理员 |
| `/books/batchBook` | POST | 批量导入图书 | 管理员批量导入图书 | 管理员 |
| `/books/import` | POST | 批量导入图书(CSV) | 管理员从CSV文件导入图书 | 管理员 |
| `/books/detailBook/{id}/copies` | GET | 查询图书副本列表 | 查询指定图书的副本列表 | 用户/管理员 |
| `/books/advancedQueryBook` | GET | 图书列表高级查询 | 支持多条件分页查询 | 用户/管理员 |
| `/books/collectBooks/{bookId}` | POST | 收藏图书 | 用户收藏图书 | 用户/管理员 |
| `/books/removeCollect/{bookId}` | DELETE | 取消收藏 | 用户取消收藏图书 | 用户/管理员 |
| `/books/collections` | GET | 展示我的收藏 | 查询当前用户收藏的图书 | 用户/管理员 |

### 4. 借阅归还模块 (/borrow)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/borrow/adminApprove` | POST | 管理员审核通过借阅 | 管理员直接审核通过借阅 | 管理员 |
| `/borrow/applyBorrow` | POST | 用户提交借阅申请 | 用户提交借阅申请 | 用户/管理员 |
| `/borrow/adminPendingBorrow` | GET | 待审核借阅申请 | 管理员查看待审核借阅申请 | 管理员 |
| `/borrow/adminApproveApply/{recordId}` | POST | 审批通过借阅申请 | 管理员审批通过借阅申请 | 管理员 |
| `/borrow/adminRejectApply/{recordId}` | POST | 拒绝借阅申请 | 管理员拒绝借阅申请 | 管理员 |
| `/borrow/adminConfirmReturn/{recordId}` | POST | 确认归还入库 | 管理员确认图书归还入库 | 管理员 |
| `/borrow/adminRenew/{recordId}` | POST | 审批续借 | 管理员审批用户续借 | 管理员 |
| `/borrow/userApplyRenew/{recordId}` | POST | 用户提交续借申请 | 用户提交续借申请 | 用户/管理员 |
| `/borrow/adminPendingRenew` | GET | 待审核续借申请 | 管理员查看待审核续借申请 | 管理员 |
| `/borrow/adminApproveRenew/{recordId}` | POST | 审批通过续借申请 | 管理员审批通过续借申请 | 管理员 |
| `/borrow/adminRejectRenew/{recordId}` | POST | 拒绝续借申请 | 管理员拒绝续借申请 | 管理员 |
| `/borrow/userRequestReturn/{recordId}` | POST | 用户申请归还 | 用户申请归还图书 | 用户/管理员 |
| `/borrow/myBorrowRecords` | GET | 查看我的借阅记录 | 查询当前用户的借阅记录 | 用户/管理员 |
| `/borrow/adminPending` | GET | 待审核申请列表 | 管理员查看待审核申请(区分借阅/续借) | 管理员 |
| `/borrow/adminComputeFine/{recordId}` | GET | 计算单条逾期罚款(查询版) | 计算单条逾期罚款(查询版) | 管理员 |
| `/borrow/adminConfirmReturn/{recordId}` | PATCH | 确认归还(含损坏登记) | 管理员确认归还(含损坏登记) | 管理员 |
| `/borrow/checkMyFines` | GET | 查看我的罚款明细 | 查询当前用户的罚款明细 | 用户/管理员 |
| `/borrow/adminComputeFine/{recordId}` | POST | 计算单条逾期罚款 | 管理员计算单条逾期罚款 | 管理员 |
| `/borrow/adminComputeOverdueFines` | POST | 批量计算逾期罚款 | 管理员批量计算逾期罚款 | 管理员 |

### 5. 智能对话模块 (/chat)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/chat/send` | POST | 发送消息 | 用户发送自然语言请求，AI Agent处理并返回结果 | 需认证 |
| `/chat/history` | GET | 获取会话历史 | 获取会话历史 | 需认证 |
| `/chat/session` | POST | 新建会话 | 新建对话会话 | 需认证 |

### 6. 图书分类管理 (/categories)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/categories/getAllCategories` | GET | 查询所有分类 | 获取所有图书分类 | 用户/管理员 |
| `/categories/addCategory` | POST | 增加新分类 | 管理员增加图书分类 | 管理员 |
| `/categories/modifyCategory` | PUT | 修改分类信息 | 管理员修改图书分类信息 | 管理员 |
| `/categories/deleteCategory/{id}` | DELETE | 删除分类 | 管理员删除图书分类 | 管理员 |

### 7. 评论模块 (/comments)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/comments/addComment/{bookId}` | POST | 添加评论 | 用户添加评论 | 用户/管理员 |
| `/comments/deleteComment/{commentId}` | DELETE | 删除评论 | 用户删除自己的评论 | 用户/管理员 |
| `/comments/getCommentsByBook/{bookId}` | GET | 查看图书评论列表 | 查询图书评论列表 | 用户/管理员 |
| `/comments/getMyComments` | GET | 查看我的评论列表 | 查询当前用户的评论 | 用户/管理员 |
| `/comments/likeComment/{commentId}` | POST | 评论点赞/取消点赞 | 用户对评论点赞或取消点赞 | 用户/管理员 |
| `/comments/reportComment/{commentId}` | POST | 评论举报 | 用户举报评论 | 用户/管理员 |
| `/comments/adminReviewComment/{commentId}` | POST | 管理员审核评论 | 管理员审核评论 | 管理员 |

### 8. 罚款模块 (/fines)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/fines/payFine/{fineId}` | POST | 用户缴纳罚款 | 用户缴纳罚款 | 用户/管理员 |
| `/fines/getFineRecords` | GET | 查询罚款记录 | 查询当前用户的罚款记录 | 用户/管理员 |
| `/fines/adminReduceFine/{fineId}` | POST | 管理员减免罚款 | 管理员减免罚款 | 管理员 |
| `/fines/adminFineStats` | GET | 管理员查看罚款统计 | 管理员查看罚款统计 | 管理员 |

### 9. 消息模块 (/messages)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/messages/sendSystemMessage` | POST | 发送系统消息 | 管理员发送系统消息 | 管理员 |
| `/messages/getSystemMessages` | GET | 查询系统消息列表 | 查询系统消息列表 | 用户/管理员 |
| `/messages/markAsRead/{messageId}` | POST | 标记消息为已读 | 标记消息为已读 | 用户/管理员 |
| `/messages/deleteMessage/{messageId}` | DELETE | 删除消息 | 删除消息 | 用户/管理员 |
| `/messages/getUnreadCount` | GET | 查询未读消息数量 | 查询未读消息数量 | 用户/管理员 |

### 10. 通知模块 (/notifications)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/notifications/sendNotification` | POST | 发送通知 | 管理员发送通知 | 管理员 |
| `/notifications/getNotifications` | GET | 查询通知列表 | 查询通知列表 | 用户/管理员 |
| `/notifications/markAsRead/{notificationId}` | POST | 标记通知为已读 | 标记通知为已读 | 用户/管理员 |
| `/notifications/deleteNotification/{notificationId}` | DELETE | 删除通知 | 删除通知 | 用户/管理员 |
| `/notifications/getUnreadCount` | GET | 查询未读通知数量 | 查询未读通知数量 | 用户/管理员 |

### 11. 库存管理 (/inventory)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/inventory/bookInbound` | POST | 图书入库 | 管理员登记图书入库 | 管理员 |
| `/inventory/bookScrap` | POST | 图书报废 | 管理员登记图书报废 | 管理员 |
| `/inventory/lowStockBooks` | GET | 采购预警 | 查询库存低于阈值的图书 | 管理员 |
| `/inventory/bookInventoryLogs/{bookId}` | GET | 查看库存日志 | 查询图书库存日志 | 管理员 |
| `/inventory/auditAllStock` | GET | 库存盘点 | 盘点全部库存 | 管理员 |

### 12. 采购建议 (/purchase)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/purchase/suggestions` | GET | 查询采购建议 | 查询采购建议 | 管理员 |
| `/purchase/suggestions/export` | GET | 导出采购建议Excel | 导出采购建议为Excel | 管理员 |
| `/purchase/suggestions/exportCsv` | GET | 导出采购建议CSV | 导出采购建议为CSV | 管理员 |

### 13. 预约模块 (/reserve)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/reserve/applyReserve/{bookId}` | POST | 用户提交预约申请 | 用户预约图书 | 用户/管理员 |
| `/reserve/cancelReservation/{reservationId}` | DELETE | 取消预约 | 用户取消预约 | 用户/管理员 |
| `/reserve/myReservations` | GET | 查看我的预约 | 查询当前用户的预约 | 用户/管理员 |
| `/reserve/adminQueue/{bookId}` | GET | 管理员查看预约队列 | 管理员查看图书预约队列 | 管理员 |
| `/reserve/autoNotify/{bookId}` | POST | 自动通知预约用户 | 自动通知预约用户 | 管理员 |
| `/reserve/adminComplete/{recordId}` | POST | 管理员完成预约处理 | 管理员完成预约处理 | 管理员 |

### 14. 数据统计模块 (/stats)

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/stats/borrowStats` | GET | 借阅统计(最近30天) | 查询最近30天借阅统计 | 管理员 |
| `/stats/popularBooks` | GET | 热门图书排行 | 查询热门图书排行 | 管理员 |
| `/stats/overdueAnalysis` | GET | 逾期分析 | 查询逾期分析数据 | 管理员 |
| `/stats/exportBorrowStatsCsv` | GET | 导出借阅统计CSV | 导出借阅统计为CSV | 管理员 |
| `/stats/exportPopularBooksCsv` | GET | 导出热门图书CSV | 导出热门图书为CSV | 管理员 |
| `/stats/exportBorrowStatsExcel` | GET | 导出借阅统计Excel | 导出借阅统计为Excel | 管理员 |
| `/stats/exportBorrowStatsPdf` | GET | 导出借阅统计PDF | 导出借阅统计为PDF | 管理员 |
| `/stats/exportPopularBooksExcel` | GET | 导出热门图书Excel | 导出热门图书为Excel | 管理员 |
| `/stats/exportPopularBooksPdf` | GET | 导出热门图书PDF | 导出热门图书为PDF | 管理员 |
| `/stats/borrowStatsReport` | GET | 借阅统计+文字总结 | 借阅统计+文字总结 | 管理员 |
| `/stats/popularBooksReport` | GET | 热门图书+文字总结 | 热门图书+文字总结 | 管理员 |
| `/stats/overdueAnalysisReport` | GET | 逾期分析+文字总结 | 逾期分析+文字总结 | 管理员 |
| `/stats/bookBorrowStats` | GET | 查询图书借阅统计 | 查询图书借阅统计 | 管理员 |
| `/stats/userBorrowStats` | GET | 查询用户借阅统计 | 查询用户借阅统计 | 管理员 |
| `/stats/fineStats` | GET | 查询罚款统计 | 查询罚款统计 | 管理员 |
| `/stats/commentStats` | GET | 查询评论统计 | 查询评论统计 | 管理员 |
| `/stats/reserveStats` | GET | 查询预约统计 | 查询预约统计 | 管理员 |
| `/stats/userActivityStats` | GET | 查询用户活跃度统计 | 查询用户活跃度统计 | 管理员 |

### 15. 用户个人信息模块

| 接口地址 | 请求方式 | 接口名称 | 功能描述 | 权限要求 |
|---------|---------|---------|---------|---------|
| `/updateInform` | POST | 更新个人信息 | 更新个人信息 | 需认证 |
| `/resetPassword` | POST | 修改密码(登录后) | 登录后修改密码 | 需认证 |
| `/user/profile` | GET | 查询个人信息 | 查询个人信息 | 需认证 |

---

## 数据类型定义

### 常用请求参数

#### 登录 (LoginDTO)
```json
{
  "username": "string",
  "password": "string"
}
```

#### 注册 (RegisterDTO)
```json
{
  "username": "string",
  "password": "string",
  "email": "string",
  "name": "string"
}
```

#### 重置密码 (ResetPasswordDTO)
```json
{
  "token": "string",
  "newPassword": "string",
  "oldPassword": "string"  // 可选，登录后修改时需要
}
```

---

## 权限说明

- **无**: 无需认证
- **需认证**: 需要在请求头中添加 `Authorization: Bearer {token}`
- **用户**: 需要用户角色 (ROLE_USER)
- **管理员**: 需要管理员角色 (ROLE_ADMIN)

---

## 错误码说明

- `code: 1`: 成功
- `code: 0`: 失败
- `code: -1`: 未登录
- `code: -2`: 权限不足
- `code: -3`: 参数错误
- `code: -4`: 业务逻辑错误

---

## 开发环境

```bash
# 启动后端
cd LibraryMS
mvn spring-boot:run

# API文档地址
http://localhost:8080/doc.html  # Knife4j/Swagger
```