package com.lms.Service;

import com.lms.Model.Dto.FineDTO;
import com.lms.Model.Vo.FineVO;

import java.util.List;

public interface FineService {
    void generateOverdueFines();

    void payFine(Long fineId);

    List<FineVO> getMyFines();

    boolean hasUnpaidFines(Long userId);

    // 管理员减免罚款
    void adminReduceFine(Long fineId, java.math.BigDecimal reduceAmount);

    // 管理员查看罚款统计
    java.util.Map<String, Object> adminFineStats();
}
