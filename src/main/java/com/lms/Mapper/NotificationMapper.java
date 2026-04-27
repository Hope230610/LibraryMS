package com.lms.Mapper;

import com.lms.Model.Entity.Notification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface NotificationMapper {
    int insert(Notification notification);

    int batchInsert(@Param("list") List<Notification> list);

    Notification selectById(@Param("notificationId") Long notificationId);

    List<Notification> selectByReceiverId(@Param("receiverId") Long receiverId);

    int markAsRead(@Param("notificationId") Long notificationId, @Param("receiverId") Long receiverId);

    int deleteById(@Param("notificationId") Long notificationId, @Param("receiverId") Long receiverId);

    int deleteAnyById(@Param("notificationId") Long notificationId);

    Long countUnread(@Param("receiverId") Long receiverId);
}
