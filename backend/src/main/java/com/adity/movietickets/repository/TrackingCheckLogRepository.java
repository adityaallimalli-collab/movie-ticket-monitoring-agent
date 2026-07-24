package com.adity.movietickets.repository;

import com.adity.movietickets.entity.TrackingCheckLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackingCheckLogRepository extends JpaRepository<TrackingCheckLog, Long> {

    List<TrackingCheckLog> findByTrackingIdOrderByCheckedAtDesc(Long trackingId);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    void deleteByTrackingId(Long trackingId);
}
