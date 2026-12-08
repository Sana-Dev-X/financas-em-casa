package dev.sanadev.financas.bill;

import dev.sanadev.financas.common.CurrentUser;
import dev.sanadev.financas.installment.InstallmentResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class BillController {
    private final BillService billService;

    public BillController(BillService billService) {
        this.billService = billService;
    }

    @PostMapping("/bills")
    @ResponseStatus(HttpStatus.CREATED)
    public BillResponse create(Authentication authentication, @Valid @RequestBody CreateBillRequest request) {
        return billService.create(CurrentUser.id(authentication), request);
    }

    @GetMapping("/bills")
    public List<BillResponse> list(Authentication authentication,
                                   @RequestParam(defaultValue = "ACTIVE") BillVisibility visibility) {
        return billService.list(CurrentUser.id(authentication), visibility);
    }

    @GetMapping("/bills/shared/incoming")
    public List<BillResponse> incoming(Authentication authentication) {
        return billService.incoming(CurrentUser.id(authentication));
    }

    @GetMapping("/bills/shared/outgoing")
    public List<BillResponse> outgoing(Authentication authentication) {
        return billService.outgoing(CurrentUser.id(authentication));
    }

    @GetMapping("/bills/{billId}")
    public BillResponse get(Authentication authentication, @PathVariable UUID billId) {
        return billService.get(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/bills/{billId}")
    public BillResponse update(Authentication authentication, @PathVariable UUID billId,
                               @Valid @RequestBody UpdateBillRequest request) {
        return billService.update(CurrentUser.id(authentication), billId, request);
    }

    @PatchMapping("/bills/{billId}/approve")
    public BillResponse approve(Authentication authentication, @PathVariable UUID billId) {
        return billService.approve(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/bills/{billId}/reject")
    public BillResponse reject(Authentication authentication, @PathVariable UUID billId) {
        return billService.reject(CurrentUser.id(authentication), billId);
    }

    @PostMapping("/bills/{billId}/transfer")
    public BillResponse transfer(Authentication authentication, @PathVariable UUID billId,
                                 @Valid @RequestBody TransferBillRequest request) {
        return billService.requestTransfer(CurrentUser.id(authentication), billId, request);
    }

    @PatchMapping("/bills/{billId}/transfer/approve")
    public BillResponse approveTransfer(Authentication authentication, @PathVariable UUID billId) {
        return billService.approveTransfer(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/bills/{billId}/transfer/reject")
    public BillResponse rejectTransfer(Authentication authentication, @PathVariable UUID billId) {
        return billService.rejectTransfer(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/bills/{billId}/archive")
    public BillResponse archive(Authentication authentication, @PathVariable UUID billId) {
        return billService.archive(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/bills/{billId}/unarchive")
    public BillResponse unarchive(Authentication authentication, @PathVariable UUID billId) {
        return billService.unarchive(CurrentUser.id(authentication), billId);
    }

    @DeleteMapping("/bills/{billId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Authentication authentication, @PathVariable UUID billId) {
        billService.delete(CurrentUser.id(authentication), billId);
    }

    @PatchMapping("/installments/{installmentId}/pay")
    public InstallmentResponse pay(Authentication authentication, @PathVariable UUID installmentId) {
        return billService.pay(CurrentUser.id(authentication), installmentId);
    }

    @PatchMapping("/installments/{installmentId}/reverse")
    public InstallmentResponse reversePayment(Authentication authentication, @PathVariable UUID installmentId) {
        return billService.reversePayment(CurrentUser.id(authentication), installmentId);
    }
}
