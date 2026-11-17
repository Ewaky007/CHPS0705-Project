package com.thornes.kapture.repository;

import com.thornes.kapture.model.Bug;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BugRepository extends JpaRepository<Bug, String> {

    List<Bug> findByJeuId(String jeuId);

    Optional<Bug> findByJeuIdAndCode(String jeuId, String code);
}
