package com.accountingsystem.users.service;

import com.accountingsystem.users.ILoyaltyService;
import com.accountingsystem.users.IUserAccess;
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.users.repository.ClientRepository;
import com.accountingsystem.users.repository.EmployeeRepository;
import com.accountingsystem.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * UserAndLoyaltyModule implementation of {@link IUserAccess} and {@link ILoyaltyService}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class UserAndLoyaltyService implements IUserAccess, ILoyaltyService {

    /** One loyalty point per each full 10 UAH of a completed purchase. */
    private static final BigDecimal POINT_RATE = BigDecimal.TEN;
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?\\d{10,13}$");
    private static final String LOYALTY_PREFIX = "29";

    private final EmployeeRepository employeeRepository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;

    // ---------- IUserAccess ----------

    @Override
    public Optional<Employee> findEmployeeById(Long id) {
        return id == null ? Optional.empty() : employeeRepository.findById(id);
    }

    @Override
    public Optional<Employee> findEmployeeByUsername(String username) {
        return username == null ? Optional.empty() : employeeRepository.findByUsername(username);
    }

    @Override
    public Optional<Employee> findEmployeeByBadgeBarcode(String badgeBarcode) {
        if (badgeBarcode == null || badgeBarcode.isBlank()) {
            return Optional.empty();
        }
        return employeeRepository.findByBadgeBarcode(badgeBarcode.trim());
    }

    @Override
    public List<Employee> findAllEmployees() {
        return employeeRepository.findAll(Sort.by("name"));
    }

    @Override
    public boolean hasRole(Employee employee, EmployeeRole requiredRole) {
        if (employee == null || requiredRole == null) {
            return false;
        }
        // ADMIN inherits every CASHIER permission.
        return employee.getRole() == EmployeeRole.ADMIN || employee.getRole() == requiredRole;
    }

    // ---------- ILoyaltyService ----------

    @Override
    public Optional<Client> findClientByLoyalty(String phoneOrBarcode) {
        if (phoneOrBarcode == null || phoneOrBarcode.isBlank()) {
            return Optional.empty();
        }
        String normalized = normalizePhone(phoneOrBarcode);
        return clientRepository.findByNumberOrLoyaltyCardBarcode(normalized)
                .or(() -> clientRepository.findByNumberOrLoyaltyCardBarcode(phoneOrBarcode.trim()));
    }

    @Override
    public Client registerClient(String name, String phone) {
        String normalized = normalizePhone(phone);
        if (!PHONE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Некоректний номер телефону: " + phone);
        }
        if (userRepository.existsByNumber(normalized)) {
            throw new IllegalStateException("Користувач із номером " + normalized + " вже зареєстрований");
        }
        Client client = new Client();
        client.setName(name == null || name.isBlank()
                ? "Клієнт " + normalized.substring(Math.max(0, normalized.length() - 4))
                : name.trim());
        client.setNumber(normalized);
        client.setPoints(0);
        client.setLoyaltyCardBarcode(generateLoyaltyBarcode());
        Client saved = clientRepository.save(client);
        log.info("Registered loyalty client {} ({})", saved.getName(), saved.getLoyaltyCardBarcode());
        return saved;
    }

    @Override
    public void accruePoints(Client client, BigDecimal purchaseTotal) {
        if (client == null || purchaseTotal == null || purchaseTotal.signum() <= 0) {
            return;
        }
        int earned = purchaseTotal.divide(POINT_RATE, 0, RoundingMode.DOWN).intValue();
        if (earned > 0) {
            client.setPoints(client.getPoints() + earned);
            clientRepository.save(client);
        }
    }

    @Override
    public List<Client> findAllClients() {
        return clientRepository.findAll(Sort.by("name"));
    }

    private String normalizePhone(String value) {
        return value == null ? "" : value.replaceAll("[\\s()\\-]", "").trim();
    }

    private String generateLoyaltyBarcode() {
        String candidate;
        do {
            long suffix = System.nanoTime() % 100_000_000_000L;
            candidate = LOYALTY_PREFIX + String.format("%011d", Math.abs(suffix));
        } while (clientRepository.findByLoyaltyCardBarcode(candidate).isPresent());
        return candidate;
    }
}
