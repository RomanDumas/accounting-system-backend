package com.accountingsystem.users.service;

import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.users.domain.User;
import com.accountingsystem.users.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Spring Security bridge: authenticates {@link Employee} accounts.
 * ADMIN receives both ROLE_ADMIN and ROLE_CASHIER because the administrator inherits all cashier rights.
 */
@Service
@RequiredArgsConstructor
public class EmployeeUserDetailsService implements UserDetailsService {

    private final EmployeeRepository employeeRepository;

    @Override
    public UserDetails loadUserByUsername(String username) {
        Employee employee = employeeRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Unknown employee: " + username));
        List<GrantedAuthority> authorities = employee.getRole() == EmployeeRole.ADMIN
                ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_CASHIER"))
                : List.of(new SimpleGrantedAuthority("ROLE_CASHIER"));
        return org.springframework.security.core.userdetails.User
                .withUsername(employee.getUsername())
                .password(employee.getPasswordHash())
                .authorities(authorities)
                .build();
    }
}
