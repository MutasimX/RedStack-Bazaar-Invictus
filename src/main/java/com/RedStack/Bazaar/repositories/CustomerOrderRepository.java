package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.models.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {
}
