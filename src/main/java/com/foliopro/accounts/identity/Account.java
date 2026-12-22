package com.foliopro.accounts.identity;

import com.foliopro.accounts.reference.InvestmentIndustry;
import com.foliopro.accounts.reference.Profession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

/** One person's account: who they are, what they invest for, and how they sign in. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 60)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 60)
    private String lastName;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    /** The address the account had when it was deleted; {@code email} then holds a placeholder so the address is free again. */
    @Column(name = "email_before_deletion", length = 254)
    private String emailBeforeDeletion;

    /** SHA-256 hash of the recovery code; null until the person has one (accounts older than the code). */
    @Column(name = "recovery_code_hash", length = 64)
    private String recoveryCodeHash;

    @Column(name = "recovery_code_created_at")
    private Instant recoveryCodeCreatedAt;

    /** Set when an admin gave a temporary password; cleared when the person chooses their own. */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "country_code", nullable = false, length = 5)
    private String countryCode;

    @Column(name = "state_code", length = 10)
    private String stateCode;

    @Column(length = 80)
    private String city;

    @Column(length = 200)
    private String address;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profession_id")
    private Profession profession;

    @Column(name = "annual_income", precision = 15, scale = 2)
    private BigDecimal annualIncome;

    @Column(name = "risk_tolerance")
    private Integer riskTolerance;

    @Column(name = "risk_capacity")
    private Integer riskCapacity;

    @Column(name = "retirement_target_amount", precision = 15, scale = 2)
    private BigDecimal retirementTargetAmount;

    @Column(name = "retirement_target_year")
    private Integer retirementTargetYear;

    @Column(name = "current_year_target", precision = 15, scale = 2)
    private BigDecimal currentYearTarget;

    @Column(length = 80)
    private String username;

    @Column(nullable = false, length = 10)
    private String role = "USER";

    @Column(nullable = false, length = 12)
    private String status = "ACTIVE";

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "account_investment_focus",
            joinColumns = @JoinColumn(name = "account_id"),
            inverseJoinColumns = @JoinColumn(name = "industry_id"))
    private Set<InvestmentIndustry> investmentFocus = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Account() {
    }

    public Account(String firstName, String lastName, String email, String passwordHash, LocalDate dateOfBirth,
            String countryCode, Instant now) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.dateOfBirth = dateOfBirth;
        this.countryCode = countryCode;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public void touch(Instant now) {
        this.updatedAt = now;
    }

    /** The sign in name of an admin; null for people who sign in with their email. */
    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email, Instant now) {
        this.email = email;
        this.updatedAt = now;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.mustChangePassword = false;
        this.updatedAt = now;
    }

    /** An admin's temporary password: the person must change it at the next sign in. */
    public void setTemporaryPasswordHash(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.mustChangePassword = true;
        this.updatedAt = now;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public String getRecoveryCodeHash() {
        return recoveryCodeHash;
    }

    public boolean hasRecoveryCode() {
        return recoveryCodeHash != null;
    }

    public Instant getRecoveryCodeCreatedAt() {
        return recoveryCodeCreatedAt;
    }

    /** Replaces the recovery code with the one whose hash this is; the old code stops working. */
    public void setRecoveryCodeHash(String hash, Instant now) {
        this.recoveryCodeHash = hash;
        this.recoveryCodeCreatedAt = now;
        this.updatedAt = now;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode;
    }

    public String getStateCode() {
        return stateCode;
    }

    public void setStateCode(String stateCode) {
        this.stateCode = stateCode;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Profession getProfession() {
        return profession;
    }

    public void setProfession(Profession profession) {
        this.profession = profession;
    }

    public BigDecimal getAnnualIncome() {
        return annualIncome;
    }

    public void setAnnualIncome(BigDecimal annualIncome) {
        this.annualIncome = annualIncome;
    }

    public Integer getRiskTolerance() {
        return riskTolerance;
    }

    public void setRiskTolerance(Integer riskTolerance) {
        this.riskTolerance = riskTolerance;
    }

    public Integer getRiskCapacity() {
        return riskCapacity;
    }

    public void setRiskCapacity(Integer riskCapacity) {
        this.riskCapacity = riskCapacity;
    }

    public BigDecimal getRetirementTargetAmount() {
        return retirementTargetAmount;
    }

    public void setRetirementTargetAmount(BigDecimal retirementTargetAmount) {
        this.retirementTargetAmount = retirementTargetAmount;
    }

    public Integer getRetirementTargetYear() {
        return retirementTargetYear;
    }

    public void setRetirementTargetYear(Integer retirementTargetYear) {
        this.retirementTargetYear = retirementTargetYear;
    }

    public BigDecimal getCurrentYearTarget() {
        return currentYearTarget;
    }

    public void setCurrentYearTarget(BigDecimal currentYearTarget) {
        this.currentYearTarget = currentYearTarget;
    }

    public String getStatus() {
        return status;
    }

    /** Switches an admin off: the account keeps everything but cannot sign in until it is switched on again. */
    public void disable(Instant now) {
        this.status = "DISABLED";
        this.updatedAt = now;
    }

    /** Switches a disabled admin back on. */
    public void enable(Instant now) {
        this.status = "ACTIVE";
        this.updatedAt = now;
    }

    /** The address to show people: the real one, also for a deleted account (whose {@code email} is a placeholder). */
    public String getContactEmail() {
        return emailBeforeDeletion != null ? emailBeforeDeletion : email;
    }

    /**
     * Soft delete: the data stays, but the account can no longer sign in and its email is free for a new account (the address
     * moves to {@code emailBeforeDeletion}).
     */
    public void markDeleted(Instant now) {
        if (emailBeforeDeletion == null) {
            this.emailBeforeDeletion = email;
            this.email = "deleted-" + id + "@deleted.invalid";
        }
        this.status = "DELETED";
        this.deletedAt = now;
        this.updatedAt = now;
    }

    public Set<InvestmentIndustry> getInvestmentFocus() {
        return investmentFocus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
