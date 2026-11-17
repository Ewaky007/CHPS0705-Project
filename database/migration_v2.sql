-- =====================================================================
-- Kapture - mise à niveau d'une base créée avec le schéma d'origine
-- (init.sql de la branche feature/database-sdk).
--
-- Ne supprime rien et ne modifie aucune donnée existante : ajoute seulement
-- les colonnes et la table dont l'API a besoin pour piloter les bugs.
--
--   sudo mysql < database/migration_v2.sql
--
-- À exécuter UNE seule fois (MySQL 8 refuse d'ajouter deux fois la même colonne).
-- =====================================================================
USE kapture;

-- BUG : identifiant technique appliqué par le jeu, nom, description et gravité
ALTER TABLE BUG
    ADD COLUMN code VARCHAR(40) NULL AFTER jeu_id,
    ADD COLUMN nom VARCHAR(100) NULL AFTER code,
    ADD COLUMN description TEXT NULL AFTER nom,
    ADD COLUMN gravite VARCHAR(20) NOT NULL DEFAULT 'Modérée' AFTER type;

-- Les bugs déjà présents reçoivent leur identifiant comme code et comme nom
UPDATE BUG SET code = id WHERE code IS NULL;
UPDATE BUG SET nom = id WHERE nom IS NULL;

ALTER TABLE BUG
    MODIFY code VARCHAR(40) NOT NULL,
    MODIFY nom VARCHAR(100) NOT NULL,
    ADD UNIQUE KEY uk_bug_jeu_code (jeu_id, code);

-- SIGNALEMENT : catégorie choisie par le joueur et statut de traitement
ALTER TABLE SIGNALEMENT
    ADD COLUMN categorie VARCHAR(50) NULL AFTER bug_id,
    ADD COLUMN statut VARCHAR(20) NOT NULL DEFAULT 'A_QUALIFIER' AFTER description;

-- ACTIVATION_BUG : activations d'un bug sur une session par un administrateur
CREATE TABLE IF NOT EXISTS ACTIVATION_BUG (
    id VARCHAR(20) PRIMARY KEY,
    bug_id VARCHAR(20) NOT NULL,
    session_id VARCHAR(20) NOT NULL,
    admin VARCHAR(100),
    active_le TIMESTAMP NOT NULL,
    desactive_le TIMESTAMP NULL,
    FOREIGN KEY (bug_id) REFERENCES BUG(id),
    FOREIGN KEY (session_id) REFERENCES SESSION(id)
);
