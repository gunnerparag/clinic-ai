package com.example.clinicai.repo;

import com.example.clinicai.domain.KnowledgeSource;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeSourceRepository extends JpaRepository<KnowledgeSource, Long> {
    Optional<KnowledgeSource> findByContentHash(String contentHash);
}
