package com.foliopro.accounts.reference;

public record ProfessionResponse(Long id, String name, int sortOrder, boolean isActive) {

    static ProfessionResponse from(Profession profession) {
        return new ProfessionResponse(profession.getId(), profession.getName(), profession.getSortOrder(),
                profession.isActive());
    }
}
