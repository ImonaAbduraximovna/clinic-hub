package uz.imona.clinichub.billing;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.clinichub.billing.BillingService.InvoiceView;

@RestController
@RequestMapping("/api/invoices")
@PreAuthorize("hasAnyRole('ADMIN', 'RECEPTION')")
public class BillingController {

    private final BillingService billing;

    public BillingController(BillingService billing) {
        this.billing = billing;
    }

    @GetMapping("/outstanding")
    public List<InvoiceView> outstanding() {
        return billing.outstanding();
    }

    @GetMapping("/{id}")
    public InvoiceView get(@PathVariable Long id) {
        return billing.get(id);
    }

    @PostMapping("/{id}/payments")
    public InvoiceView pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
        return billing.pay(id, request.amount());
    }

    public record PaymentRequest(
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount) {
    }
}
