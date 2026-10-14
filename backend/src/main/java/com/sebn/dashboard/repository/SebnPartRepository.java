package com.sebn.dashboard.repository;

import com.sebn.dashboard.entity.SebnPart;
import java.util.Collection;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SebnPartRepository extends JpaRepository<SebnPart, String> {

    boolean existsByPartNumber(String partNumber);

    @Query("select p.partNumber from SebnPart p where p.partNumber in :partNumbers")
    Set<String> findExistingPartNumbers(@Param("partNumbers") Collection<String> partNumbers);
}
