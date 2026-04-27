package com.lms.Mapper;

import com.lms.Model.Entity.Message;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MessageMapper {
    int insert(Message message);

    int batchInsert(@Param("list") List<Message> list);

    Message selectById(@Param("messageId") Long messageId);

    List<Message> selectByReceiverId(@Param("receiverId") Long receiverId);

    int markAsRead(@Param("messageId") Long messageId, @Param("receiverId") Long receiverId);

    int deleteById(@Param("messageId") Long messageId, @Param("receiverId") Long receiverId);

    int deleteAnyById(@Param("messageId") Long messageId);

    Long countUnread(@Param("receiverId") Long receiverId);
}
