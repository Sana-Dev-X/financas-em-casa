package dev.sanadev.financas.dashboard;

import dev.sanadev.financas.installment.Installment;
import dev.sanadev.financas.installment.InstallmentRepository;
import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserRepository;
import dev.sanadev.financas.user.UserService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {
    private final InstallmentRepository installmentRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public DashboardService(InstallmentRepository installmentRepository, UserRepository userRepository, UserService userService) {
        this.installmentRepository = installmentRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public DashboardResponse forUser(UUID userId) {
        userService.getEntity(userId);
        List<Installment> installments = installmentRepository.findByBillOwnerIdOrderByDueDateAscNumberAsc(userId)
            .stream().filter(item -> item.getBill().isApproved()).toList();
        return summary(installments);
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse adminOverview() {
        List<User> users = userRepository.findAll();
        List<Installment> installments = installmentRepository.findAllDetailed().stream()
            .filter(item -> item.getBill().isApproved()).toList();
        Map<UUID, List<Installment>> byUser = installments.stream()
            .collect(Collectors.groupingBy(item -> item.getBill().getOwner().getId()));
        List<UserSummaryResponse> summaries = users.stream()
            .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
            .map(user -> {
                List<Installment> userInstallments = byUser.getOrDefault(user.getId(), List.of());
                return new UserSummaryResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                    pending(userInstallments), overdue(userInstallments), userInstallments.stream()
                        .filter(item -> item.getStatus() == InstallmentStatus.PENDING).count());
            }).toList();
        return new AdminDashboardResponse(users.size(), pending(installments), overdue(installments),
            paidThisMonth(installments), summaries);
    }

    private DashboardResponse summary(List<Installment> installments) {
        List<InstallmentResponse> upcoming = installments.stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PENDING)
            .sorted(Comparator.comparing(Installment::getDueDate).thenComparingInt(Installment::getNumber))
            .limit(8).map(InstallmentResponse::from).toList();
        long pendingCount = installments.stream().filter(item -> item.getStatus() == InstallmentStatus.PENDING).count();
        long overdueCount = installments.stream().filter(this::isOverdue).count();
        return new DashboardResponse(pending(installments), pendingThisMonth(installments), overdue(installments),
            paidThisMonth(installments), pendingCount, overdueCount, upcoming);
    }

    private BigDecimal pending(List<Installment> installments) {
        return installments.stream().filter(item -> item.getStatus() == InstallmentStatus.PENDING)
            .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal pendingThisMonth(List<Installment> installments) {
        YearMonth currentMonth = YearMonth.now();
        return installments.stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PENDING
                && YearMonth.from(item.getDueDate()).equals(currentMonth))
            .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal overdue(List<Installment> installments) {
        return installments.stream().filter(this::isOverdue)
            .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal paidThisMonth(List<Installment> installments) {
        YearMonth currentMonth = YearMonth.now();
        return installments.stream()
            .filter(item -> item.getPaidAt() != null && YearMonth.from(item.getPaidAt().atZone(ZoneId.systemDefault())).equals(currentMonth))
            .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isOverdue(Installment installment) {
        return installment.getStatus() == InstallmentStatus.PENDING && installment.getDueDate().isBefore(LocalDate.now());
    }
}
