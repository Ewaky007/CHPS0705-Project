package com.thornes.kapture.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

@Converter
public class RoleUtilisateurConverter implements AttributeConverter<RoleUtilisateur, String> {

    @Override
    public String convertToDatabaseColumn(RoleUtilisateur role) {
        return role == null ? null : role.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public RoleUtilisateur convertToEntityAttribute(String role) {
        return role == null ? null : RoleUtilisateur.valueOf(role.toUpperCase(Locale.ROOT));
    }
}
