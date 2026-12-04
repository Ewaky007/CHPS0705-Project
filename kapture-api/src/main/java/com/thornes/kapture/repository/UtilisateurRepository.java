package com.thornes.kapture.repository;

import com.thornes.kapture.model.RoleUtilisateur;
import com.thornes.kapture.model.Utilisateur;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, String> {
    long countByRole(RoleUtilisateur role);
    List<Utilisateur> findAllByRoleAndPlayerIdIsNull(RoleUtilisateur role);
}
