-- Kapture - parties à deux joueurs et classement des signalements.
-- À appliquer une fois sur une base existante (l'API ajoute aussi ces colonnes seule au démarrage) :
--   docker exec -i kapture_db mysql -uroot -pkapture kapture < database/migration_v5.sql

-- SESSION : relie les sessions des deux adversaires d'une même partie
ALTER TABLE SESSION
    ADD COLUMN match_id VARCHAR(20) NULL,
    ADD COLUMN couleur VARCHAR(10) NULL,
    ADD INDEX idx_session_match (match_id);

-- SIGNALEMENT : classement par un administrateur
ALTER TABLE SIGNALEMENT
    ADD COLUMN qualification VARCHAR(30) NULL,
    ADD COLUMN note_admin TEXT NULL,
    ADD COLUMN qualifie_par VARCHAR(100) NULL,
    ADD COLUMN qualifie_le TIMESTAMP NULL;
