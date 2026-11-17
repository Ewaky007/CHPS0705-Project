package com.thornes.kapture.repository;

import com.thornes.kapture.model.Joueur;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JoueurRepository extends JpaRepository<Joueur, String> {
}
