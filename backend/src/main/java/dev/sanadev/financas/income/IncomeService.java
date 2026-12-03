package dev.sanadev.financas.income;

import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncomeService {
    private final IncomeRepository incomeRepository;
    private final UserService userService;

    public IncomeService(IncomeRepository incomeRepository, UserService userService) {
        this.incomeRepository = incomeRepository;
        this.userService = userService;
    }

    @Transactional
    public IncomeResponse create(UUID ownerId, IncomeRequest request) {
        User owner = userService.getEntity(ownerId);
        Income income = new Income(owner, request.description().trim(), request.type(), request.amount(),
            request.receiptDate(), request.recurrence());
        return IncomeResponse.from(incomeRepository.save(income));
    }

    @Transactional(readOnly = true)
    public List<IncomeResponse> list(UUID ownerId) {
        return incomeRepository.findByOwnerIdOrderByReceiptDateDescCreatedAtDesc(ownerId).stream()
            .map(IncomeResponse::from).toList();
    }

    @Transactional
    public IncomeResponse update(UUID ownerId, UUID incomeId, IncomeRequest request) {
        Income income = findPendingOwned(ownerId, incomeId);
        income.update(request.description().trim(), request.type(), request.amount(), request.receiptDate(), request.recurrence());
        return IncomeResponse.from(income);
    }

    @Transactional
    public IncomeResponse receive(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (income.isReceived()) return IncomeResponse.from(income);
        income.markReceived();
        if (income.getRecurrence() == IncomeRecurrence.MONTHLY) {
            Income next = new Income(income.getOwner(), income.getDescription(), income.getType(), income.getAmount(),
                income.getReceiptDate().plusMonths(1), income.getRecurrence());
            incomeRepository.save(next);
        }
        return IncomeResponse.from(income);
    }

    @Transactional
    public void delete(UUID ownerId, UUID incomeId) {
        incomeRepository.delete(findPendingOwned(ownerId, incomeId));
    }

    private Income findOwned(UUID ownerId, UUID incomeId) {
        return incomeRepository.findByIdAndOwnerId(incomeId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Receita não encontrada."));
    }

    private Income findPendingOwned(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (income.isReceived()) {
            throw new ApiException(HttpStatus.CONFLICT, "Uma receita já recebida faz parte do histórico e não pode ser alterada.");
        }
        return income;
    }
}
