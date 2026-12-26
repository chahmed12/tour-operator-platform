package com.demo.catalog.repository;

import com.demo.catalog.entity.Sejour;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SejourRepository extends JpaRepository<Sejour, Long>, JpaSpecificationExecutor<Sejour> {
}
