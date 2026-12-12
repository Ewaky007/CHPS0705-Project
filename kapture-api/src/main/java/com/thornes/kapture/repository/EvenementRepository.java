package com.thornes.kapture.repository;

import com.thornes.kapture.model.Evenement;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EvenementRepository extends JpaRepository<Evenement, String> {

    /** Nombre d'événements par session : chaque ligne = [sessionId (String), nombre (Long)]. */
    @Query("select p.sessionId, count(e) from Evenement e, Partie p "
            + "where e.partieId = p.id group by p.sessionId")
    List<Object[]> compterParSession();

    List<Evenement> findByTypeIn(Collection<String> types);

    List<Evenement> findByPartieIdInAndTypeIn(Collection<String> partieIds, Collection<String> types);

    List<Evenement> findByPartieIdInAndTypeInAndHorodatageBetween(Collection<String> partieIds,
                                                                 Collection<String> types,
                                                                 LocalDateTime debut, LocalDateTime fin);
}
