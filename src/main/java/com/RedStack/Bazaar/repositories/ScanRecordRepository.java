package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.models.ScanRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ScanRecordRepository extends JpaRepository<ScanRecord, UUID> {

    boolean existsByProduct_Id(UUID productId);
}
