package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.dto.CategoryRevenueResponse;
import com.RedStack.Bazaar.dto.TopProductResponse;
import com.RedStack.Bazaar.dto.VendorRevenueResponse;
import com.RedStack.Bazaar.enums.OrderStatus;
import com.RedStack.Bazaar.models.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OrderItemRepository extends JpaRepository<OrderItem, UUID> {

    // Most sold products. Ties are sorted by name, so the order never changes between calls.
    @Query("""
            select new com.RedStack.Bazaar.dto.TopProductResponse(p.id, p.name, sum(i.quantity))
            from OrderItem i join i.product p join i.order o
            where o.status <> :cancelled
            group by p.id, p.name
            order by sum(i.quantity) desc, p.name
            """)
    List<TopProductResponse> findTopSellingProducts(@Param("cancelled") OrderStatus cancelled,
                                                    Pageable pageable);

    // Revenue = quantity x price at the time of purchase (unitPrice), before fees and VAT
    @Query("""
            select new com.RedStack.Bazaar.dto.VendorRevenueResponse(v.id, v.shopName, sum(i.quantity * i.unitPrice))
            from OrderItem i join i.product p join p.vendor v join i.order o
            where o.status <> :cancelled
            group by v.id, v.shopName
            order by sum(i.quantity * i.unitPrice) desc, v.shopName
            """)
    List<VendorRevenueResponse> findRevenueByVendor(@Param("cancelled") OrderStatus cancelled);

    @Query("""
            select new com.RedStack.Bazaar.dto.CategoryRevenueResponse(p.category, sum(i.quantity * i.unitPrice))
            from OrderItem i join i.product p join i.order o
            where o.status <> :cancelled
            group by p.category
            order by sum(i.quantity * i.unitPrice) desc, p.category
            """)
    List<CategoryRevenueResponse> findRevenueByCategory(@Param("cancelled") OrderStatus cancelled);

    // True if the product appears in any order (used to block deleting a sold product)
    boolean existsByProduct_Id(UUID productId);
}
