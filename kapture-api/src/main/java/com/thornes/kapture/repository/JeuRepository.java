package com.thornes.kapture.repository;

import com.thornes.kapture.model.Jeu;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JeuRepository extends JpaRepository<Jeu, String> {
}
