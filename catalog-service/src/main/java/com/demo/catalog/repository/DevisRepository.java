package com.demo.catalog.repository;

import com.demo.catalog.entity.Devis;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DevisRepository extends JpaRepository<Devis, String> {
}
