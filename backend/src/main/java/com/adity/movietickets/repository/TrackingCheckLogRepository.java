package com.adity.movietickets.repository;

import com.adity.movietickets.entity.TrackingCheckLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrackingCheckLogRepository extends JpaRepository<TrackingCheckLog, Long> {

    List<TrackingCheckLog> findByTrackingIdOrderByCheckedAtDesc(Long trackingId);

    void deleteByTrackingId(Long trackingId);
}
