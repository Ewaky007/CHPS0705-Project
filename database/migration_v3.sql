-- Unifie les comptes administrateur et joueur dans la table users.
-- Sélectionner la base existante contenant JOUEUR avant d'exécuter ce script.

CREATE TABLE IF NOT EXISTS users (
    username VARCHAR(100) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    `role` VARCHAR(10) NOT NULL DEFAULT 'user',
    player_id VARCHAR(20) NULL UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_users_role CHECK (`role` IN ('admin', 'user')),
    CONSTRAINT fk_users_player FOREIGN KEY (player_id) REFERENCES JOUEUR(id)
);

SET @admin_table_exists = (
    SELECT COUNT(*) FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'ADMINISTRATEUR'
);
SET @copy_admins_sql = IF(
    @admin_table_exists > 0,
    'INSERT IGNORE INTO users (username, password_hash, `role`)
     SELECT nom_utilisateur, mot_de_passe_hash, ''admin'' FROM ADMINISTRATEUR',
    'SELECT 1'
);
PREPARE copy_admins FROM @copy_admins_sql;
EXECUTE copy_admins;
DEALLOCATE PREPARE copy_admins;

SET @player_password_column_exists = (
    SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'JOUEUR'
      AND column_name = 'mot_de_passe_hash'
);
SET @copy_players_sql = IF(
    @player_password_column_exists > 0,
    'INSERT IGNORE INTO users (username, password_hash, `role`, player_id)
     SELECT id, mot_de_passe_hash, ''user'', id
     FROM JOUEUR WHERE mot_de_passe_hash IS NOT NULL',
    'SELECT 1'
);
PREPARE copy_players FROM @copy_players_sql;
EXECUTE copy_players;
DEALLOCATE PREPARE copy_players;
