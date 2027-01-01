package com.kaucjuszGo.domain.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import com.kaucjuszGo.core.exception.InsufficientPointsException;
import com.kaucjuszGo.core.exception.InvalidPointOperationException;
import com.kaucjuszGo.domain.pet.PetEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, unique = true)
    private UUID id;

    @Column(name = "firebase_uid", nullable = false, unique = true, length = 128)
    private String firebaseUid;

    @Column(name = "photo_url", length = 1024) 
    private String photoUrl;

    @Column(name = "nickname", length = 50)
    private String nickname;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "region", length = 100)
    private String region;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private UserRole role = UserRole.USER;

    @Column(name = "current_points", nullable = false)
    private Integer currentPoints = 0;

    @Column(name = "lifetime_points", nullable = false)
    private Integer lifetimePoints = 0;

    @Column(name = "current_streak", nullable = false)
    private Integer currentStreak = 0;

    @Column(name = "last_scan_date")
    private LocalDate lastScanDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private PetEntity pet;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (currentPoints == null) {
            currentPoints = 0;
        }
        if (lifetimePoints == null) {
            lifetimePoints = 0;
        }
        if (currentStreak == null) {
            currentStreak = 0;
        }
    }

    public String getFirebaseId() {
        return firebaseUid;
    }

    public void setFirebaseId(String firebaseId) {
        this.firebaseUid = firebaseId;
    }

    public Integer getTotalPoints() {
        return lifetimePoints;
    }

    public void setTotalPoints(Integer totalPoints) {
        this.lifetimePoints = totalPoints;
    }

    public void creditPoints(int amount) {
        if (amount <= 0) {
            throw new InvalidPointOperationException("Invalid point operation");
        }

        this.setCurrentPoints(Math.addExact(this.currentPoints, amount));
        this.setLifetimePoints(Math.addExact(this.lifetimePoints, amount));
    }

    public void recordScanStreak(LocalDate scanDate) {
        Objects.requireNonNull(scanDate, "scanDate must not be null");

        if (this.lastScanDate == null) {
            this.currentStreak = 1;
            this.lastScanDate = scanDate;
            return;
        }

        if (!scanDate.isAfter(this.lastScanDate)) {
            if (this.currentStreak == null || this.currentStreak <= 0) {
                this.currentStreak = 1;
            }
            return;
        }

        if (this.lastScanDate.plusDays(1).equals(scanDate)) {
            int baseStreak = (this.currentStreak == null || this.currentStreak < 0) ? 0 : this.currentStreak;
            this.currentStreak = Math.addExact(baseStreak, 1);
        } else {
            this.currentStreak = 1;
        }
        this.lastScanDate = scanDate;
    }

    public void debitPoints(int amount) {
        if (amount <= 0) {
            throw new InvalidPointOperationException("Invalid point operation");
        }

        if (currentPoints < amount) {
            throw new InsufficientPointsException(
                    "Insufficient points - missing " + (amount - currentPoints) + " points");
        }

        this.setCurrentPoints(Math.subtractExact(this.currentPoints, amount));
    }
}
