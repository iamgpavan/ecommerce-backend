package com.ecommerce.productservice.repositories;

import com.ecommerce.productservice.models.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
