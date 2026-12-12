-- Autorise les comptes utilisateurs à disposer d'un profil de jeu sans
-- inventer d'informations personnelles (nom, âge, e-mail ou IBAN).
-- Sélectionner la base Kapture existante avant d'exécuter ce script.

ALTER TABLE JOUEUR
    MODIFY COLUMN nom VARCHAR(50) NULL,
    MODIFY COLUMN prenom VARCHAR(50) NULL,
    MODIFY COLUMN age INT NULL,
    MODIFY COLUMN email VARCHAR(100) NULL,
    MODIFY COLUMN iban VARCHAR(34) NULL;
