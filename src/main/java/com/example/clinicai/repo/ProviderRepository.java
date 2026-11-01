package com.example.clinicai.repo;

import com.example.clinicai.domain.Provider;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderRepository extends JpaRepository<Provider, Long> {}
