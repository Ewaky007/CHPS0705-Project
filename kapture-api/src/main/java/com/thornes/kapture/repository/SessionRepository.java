package com.thornes.kapture.repository;

import com.thornes.kapture.model.SessionJeu;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionRepository extends JpaRepository<SessionJeu, String> {

    List<SessionJeu> findAllByOrderByDebutDesc();

    /** Les sessions des joueurs d'une même partie à deux. */
    List<SessionJeu> findByMatchId(String matchId);
}
