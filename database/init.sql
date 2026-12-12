-- =====================================================================
-- Kapture - schéma de la base de données (MySQL 8)
-- Exécuté automatiquement au premier démarrage du conteneur MySQL.
--
-- Les tables historiques sont en MAJUSCULES. La table de comptes `users`
-- reste en minuscules ; sous Linux, MySQL distingue la casse.
--
-- Base déjà créée avec l'ancien schéma ? Ne pas relancer ce fichier :
-- utiliser migration_v2.sql, migration_v3.sql puis migration_v4.sql.
--
-- Les données de référence (jeu, joueurs de test, bugs expérimentaux)
-- sont insérées par l'API au démarrage si la base est vide.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS kapture CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE kapture;

CREATE TABLE IF NOT EXISTS JOUEUR (
    id VARCHAR(20) PRIMARY KEY,
    pseudonyme VARCHAR(50) NOT NULL,
    nom VARCHAR(50) NULL,
    prenom VARCHAR(50) NULL,
    age INT NULL,
    email VARCHAR(100) NULL,
    iban VARCHAR(34) NULL,
    cree_le TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS users (
    username VARCHAR(100) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    `role` VARCHAR(10) NOT NULL DEFAULT 'user',
    player_id VARCHAR(20) NULL UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_users_role CHECK (`role` IN ('admin', 'user')),
    CONSTRAINT fk_users_player FOREIGN KEY (player_id) REFERENCES JOUEUR(id)
);

CREATE TABLE IF NOT EXISTS JEU (
    id VARCHAR(20) PRIMARY KEY,
    nom VARCHAR(100) NOT NULL
);

-- Un bug = un scénario expérimental pilotable depuis l'interface admin.
-- "code" est l'identifiant que le jeu reçoit et sait appliquer.
CREATE TABLE IF NOT EXISTS BUG (
    id VARCHAR(20) PRIMARY KEY,
    jeu_id VARCHAR(20) NOT NULL,
    code VARCHAR(40) NOT NULL,
    nom VARCHAR(100) NOT NULL,
    description TEXT,
    type VARCHAR(20) NOT NULL,
    gravite VARCHAR(20) NOT NULL DEFAULT 'Modérée',
    avantageux BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE KEY uk_bug_jeu_code (jeu_id, code),
    FOREIGN KEY (jeu_id) REFERENCES JEU(id)
);

CREATE TABLE IF NOT EXISTS EXPERIENCE (
    id VARCHAR(20) PRIMARY KEY,
    nom VARCHAR(100) NOT NULL,
    type_recompense VARCHAR(50),
    mode_jeu VARCHAR(20)
);

CREATE TABLE IF NOT EXISTS SESSION (
    id VARCHAR(20) PRIMARY KEY,
    joueur_id VARCHAR(20) NOT NULL,
    jeu_id VARCHAR(20) NOT NULL,
    experience_id VARCHAR(20),
    debut TIMESTAMP NOT NULL,
    fin TIMESTAMP NULL,
    match_id VARCHAR(20) NULL,   -- commun aux deux sessions d'une partie à deux joueurs
    couleur VARCHAR(10) NULL,    -- BLANC ou NOIR
    FOREIGN KEY (joueur_id) REFERENCES JOUEUR(id),
    FOREIGN KEY (jeu_id) REFERENCES JEU(id),
    FOREIGN KEY (experience_id) REFERENCES EXPERIENCE(id),
    INDEX idx_session_match (match_id)
);

CREATE TABLE IF NOT EXISTS PARTIE (
    id VARCHAR(20) PRIMARY KEY,
    session_id VARCHAR(20) NOT NULL,
    resultat VARCHAR(10),
    debut TIMESTAMP NOT NULL,
    fin TIMESTAMP NULL,
    FOREIGN KEY (session_id) REFERENCES SESSION(id)
);

CREATE TABLE IF NOT EXISTS EVENEMENT (
    id VARCHAR(20) PRIMARY KEY,
    partie_id VARCHAR(20) NOT NULL,
    bug_id VARCHAR(20),
    type VARCHAR(30) NOT NULL,
    horodatage TIMESTAMP NOT NULL,
    etat_jeu TEXT,
    FOREIGN KEY (partie_id) REFERENCES PARTIE(id),
    FOREIGN KEY (bug_id) REFERENCES BUG(id),
    INDEX idx_evenement_type (type),
    INDEX idx_evenement_partie_horodatage (partie_id, horodatage)
);

CREATE TABLE IF NOT EXISTS SIGNALEMENT (
    id VARCHAR(20) PRIMARY KEY,
    joueur_id VARCHAR(20) NOT NULL,
    session_id VARCHAR(20) NOT NULL,
    bug_id VARCHAR(20),
    categorie VARCHAR(50),
    description TEXT,
    statut VARCHAR(20) NOT NULL DEFAULT 'A_QUALIFIER',
    classification VARCHAR(30),
    qualification VARCHAR(30),   -- classement par un administrateur
    note_admin TEXT,
    qualifie_par VARCHAR(100),
    qualifie_le TIMESTAMP NULL,
    signale_le TIMESTAMP NOT NULL,
    evenements_avant TEXT,
    FOREIGN KEY (joueur_id) REFERENCES JOUEUR(id),
    FOREIGN KEY (session_id) REFERENCES SESSION(id),
    FOREIGN KEY (bug_id) REFERENCES BUG(id)
);

-- Activation d'un bug sur une session par un administrateur.
-- desactive_le NULL = le bug est actif en ce moment sur cette session.
-- Cette table sert aussi de journal des commandes administrateur.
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

CREATE TABLE IF NOT EXISTS RECOMPENSE (
    id VARCHAR(20) PRIMARY KEY,
    joueur_id VARCHAR(20) NOT NULL,
    experience_id VARCHAR(20),
    type VARCHAR(30),
    montant DECIMAL(10,2),
    attribuee_le TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (joueur_id) REFERENCES JOUEUR(id),
    FOREIGN KEY (experience_id) REFERENCES EXPERIENCE(id)
);

CREATE TABLE IF NOT EXISTS CLASSEMENT (
    id VARCHAR(20) PRIMARY KEY,
    joueur_id VARCHAR(20) NOT NULL,
    semaine DATE NOT NULL,
    score INT DEFAULT 0,
    jeux_joues INT DEFAULT 0,
    parties_jouees INT DEFAULT 0,
    FOREIGN KEY (joueur_id) REFERENCES JOUEUR(id)
);
