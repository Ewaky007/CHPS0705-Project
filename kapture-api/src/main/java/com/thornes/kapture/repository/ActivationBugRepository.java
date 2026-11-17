package com.thornes.kapture.repository;

import com.thornes.kapture.model.ActivationBug;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivationBugRepository extends JpaRepository<ActivationBug, String> {

    List<ActivationBug> findBySessionId(String sessionId);

    /** Activations encore en cours sur une session. */
    List<ActivationBug> findBySessionIdAndDesactiveLeIsNull(String sessionId);
}
