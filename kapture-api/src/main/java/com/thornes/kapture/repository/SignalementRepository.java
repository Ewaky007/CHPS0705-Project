package com.thornes.kapture.repository;

import com.thornes.kapture.model.Signalement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SignalementRepository extends JpaRepository<Signalement, String> {

    List<Signalement> findAllByOrderBySignaleLeDesc();
}
