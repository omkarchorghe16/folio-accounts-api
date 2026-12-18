package com.foliopro.accounts.reference;

public record IndustryResponse(Long id, Long sectorId, String sectorName, String name, boolean isActive) {

    static IndustryResponse from(InvestmentIndustry industry) {
        return new IndustryResponse(industry.getId(), industry.getSector().getId(), industry.getSector().getName(),
                industry.getName(), industry.isActive());
    }
}
