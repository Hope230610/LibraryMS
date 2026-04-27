package com.lms.Mapper;

import com.lms.Model.Entity.InventoryLog;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

@Mapper
public interface InventoryLogMapper {
    void insert(InventoryLog log);
    List<InventoryLog> selectByBookId(Long bookId);
}
