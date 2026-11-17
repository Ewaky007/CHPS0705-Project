package com.thornes.kapture.repository;

import com.thornes.kapture.model.Evenement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvenementRepository extends JpaRepository<Evenement, String> {

    /** Nombre d'événements par session : chaque ligne = [sessionId (String), nombre (Long)]. */
    @Query("select p.sessionId, count(e) from Evenement e, Partie p "
            + "where e.partieId = p.id group by p.sessionId")
    List<Object[]> compterParSession();
}
