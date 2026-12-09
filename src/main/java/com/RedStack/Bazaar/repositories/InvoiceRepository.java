package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.models.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    Optional<Invoice> findByOrder_Id(UUID orderId);

    // Numbers are zero-padded (INV-2026-000004), so the highest text is also the highest number
    @Query("select max(i.invoiceNumber) from Invoice i")
    Optional<String> findHighestInvoiceNumber();
}
