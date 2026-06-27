package com.adity.movietickets.repository;

import com.adity.movietickets.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
}
