package com.adity.movietickets.repository;

import com.adity.movietickets.entity.NotificationLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    List<NotificationLog> findByTrackingIdOrderBySentAtDesc(Long trackingId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    void deleteByTrackingId(Long trackingId);
}
