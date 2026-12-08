package dev.sanadev.financas.income;

import dev.sanadev.financas.common.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incomes")
public class IncomeController {
    private final IncomeService incomeService;

    public IncomeController(IncomeService incomeService) {
        this.incomeService = incomeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncomeResponse create(Authentication authentication, @Valid @RequestBody IncomeRequest request) {
        return incomeService.create(CurrentUser.id(authentication), request);
    }

    @GetMapping
    public List<IncomeResponse> list(Authentication authentication) {
        return incomeService.list(CurrentUser.id(authentication));
    }

    @PatchMapping("/{incomeId}")
    public IncomeResponse update(Authentication authentication, @PathVariable UUID incomeId,
                                 @Valid @RequestBody UpdateIncomeRequest request) {
        return incomeService.update(CurrentUser.id(authentication), incomeId, request);
    }

    @PatchMapping("/{incomeId}/receive")
    public IncomeResponse receive(Authentication authentication, @PathVariable UUID incomeId) {
        return incomeService.receive(CurrentUser.id(authentication), incomeId);
    }

    @PatchMapping("/{incomeId}/reverse")
    public IncomeResponse reverseReceipt(Authentication authentication, @PathVariable UUID incomeId) {
        return incomeService.reverseReceipt(CurrentUser.id(authentication), incomeId);
    }

    @DeleteMapping("/{incomeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable UUID incomeId) {
        incomeService.delete(CurrentUser.id(authentication), incomeId);
    }
}
