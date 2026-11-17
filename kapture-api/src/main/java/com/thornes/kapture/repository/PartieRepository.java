package com.thornes.kapture.repository;

import com.thornes.kapture.model.Partie;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PartieRepository extends JpaRepository<Partie, String> {

    List<Partie> findBySessionIdOrderByDebutDesc(String sessionId);
}
