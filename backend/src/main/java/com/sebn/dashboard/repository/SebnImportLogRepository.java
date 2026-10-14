package com.sebn.dashboard.repository;

import com.sebn.dashboard.entity.SebnImportLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SebnImportLogRepository extends JpaRepository<SebnImportLog, Long> {
}
