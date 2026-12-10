package com.accountingsystem.users.repository;

import com.accountingsystem.users.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    boolean existsByNumber(String number);
}
