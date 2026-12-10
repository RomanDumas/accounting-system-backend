package com.accountingsystem;

import com.accountingsystem.core.service.AccountingSystem;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the AccountingSystem modular monolith application.
 */
@SpringBootApplication
@EnableScheduling
public class AccountingSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountingSystemApplication.class, args);
    }
}
