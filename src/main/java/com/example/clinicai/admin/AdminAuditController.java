package com.example.clinicai.admin;

import com.example.clinicai.domain.AuditLog;
import com.example.clinicai.repo.AuditLogRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/audit")
public class AdminAuditController {
    private final AuditLogRepository repo;

    public AdminAuditController(AuditLogRepository repo) { this.repo = repo; }

    @GetMapping
    public List<AuditLog> latest() { return repo.findTop100ByOrderByTsDesc(); }
}
