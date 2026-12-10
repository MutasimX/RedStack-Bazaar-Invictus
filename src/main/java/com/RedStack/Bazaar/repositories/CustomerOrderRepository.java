package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.models.CustomerOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

    List<CustomerOrder> findAllByOrderByPlacedAtDesc();

    List<CustomerOrder> findByCustomer_IdOrderByPlacedAtDesc(UUID customerId);

    @Query("""
            select o from CustomerOrder o
            where exists (
                select i.id from OrderItem i
                where i.order = o and i.product.vendor.owner.id = :ownerId
            )
            order by o.placedAt desc
            """)
    List<CustomerOrder> findForVendor(@Param("ownerId") UUID ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :orderId")
    Optional<CustomerOrder> findForStatusUpdate(@Param("orderId") UUID orderId);

    // Orders that have at least one line for this product (used when the product is deleted)
    @Query("select distinct o from CustomerOrder o join o.items i where i.product.id = :productId")
    List<CustomerOrder> findContainingProduct(@Param("productId") UUID productId);
}