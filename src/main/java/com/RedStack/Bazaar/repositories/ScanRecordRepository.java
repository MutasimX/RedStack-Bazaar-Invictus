package com.RedStack.Bazaar.repositories;

import com.RedStack.Bazaar.models.ScanRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ScanRecordRepository extends JpaRepository<ScanRecord, UUID> {

    // Used when a product is deleted: its stock scans go with it
    @Modifying
    @Query("delete from ScanRecord s where s.product.id = :productId")
    int deleteByProductId(@Param("productId") UUID productId);
}
