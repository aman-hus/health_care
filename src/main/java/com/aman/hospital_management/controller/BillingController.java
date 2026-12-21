package com.aman.hospital_management.controller;

import com.aman.hospital_management.service.BillingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/bills")
@RequiredArgsConstructor
public class BillingController {
    private final BillingService billing;
    public record CreateBill(@NotNull @Positive Long consultationId) {}
    public record Plan(@NotNull Integer installmentCount) {}

    @PostMapping
    public BillingService.BillView create(@Valid @RequestBody CreateBill request) {
        return billing.createBill(request.consultationId());
    }
    @GetMapping
    public List<BillingService.BillView> list() { return billing.list(); }
    @GetMapping("/{id}")
    public BillingService.BillView get(@PathVariable Long id) { return billing.get(id); }
    @PostMapping("/{id}/plan")
    public BillingService.BillView plan(@PathVariable Long id, @Valid @RequestBody Plan request) {
        return billing.plan(id, request.installmentCount());
    }
    @PostMapping("/{id}/installments/{number}/link")
    public BillingService.BillView link(@PathVariable Long id, @PathVariable int number) {
        return billing.createLink(id, number);
    }
    @PostMapping("/{id}/reconcile")
    public BillingService.BillView reconcile(@PathVariable Long id) { return billing.reconcileBill(id); }
}
