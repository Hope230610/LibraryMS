package com.lms.Mapper;

import com.lms.Model.Entity.Fine;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface FineMapper {
    void insertFine(Fine fine);

    Fine getFineById(Long id);

    List<Fine> getFineByUserId(Long userId);

    List<Fine> getUnpaidByUserId(Long userId);

    void update(Fine fine);

    void deleteFineByUserId(Long userId);

    List<Fine> getAllFines();
}
