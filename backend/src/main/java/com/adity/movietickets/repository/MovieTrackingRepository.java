package com.adity.movietickets.repository;

import com.adity.movietickets.entity.MovieTracking;
import com.adity.movietickets.enums.TrackingStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieTrackingRepository extends JpaRepository<MovieTracking, Long> {

    List<MovieTracking> findByStatus(TrackingStatus status);
}
