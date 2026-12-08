USE kapture;

ALTER TABLE SIGNALEMENT
    ADD COLUMN classification VARCHAR(30) NULL AFTER statut;

CREATE INDEX idx_evenement_type ON EVENEMENT (type);
CREATE INDEX idx_evenement_partie_horodatage ON EVENEMENT (partie_id, horodatage);
