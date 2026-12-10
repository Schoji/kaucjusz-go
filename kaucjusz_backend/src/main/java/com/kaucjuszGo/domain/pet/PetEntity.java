package com.kaucjuszGo.domain.pet;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

import com.kaucjuszGo.domain.user.UserEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pets")
@Getter
@Setter
@NoArgsConstructor
public class PetEntity {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
  
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, unique = true)
    private UUID id;

    @OneToOne()
    @JoinColumn(name = "user_id", unique = true, nullable = false)
    private UserEntity user;

    @Column(name = "name", nullable = false, length = 50)
    private String name = "Kaucjusz";

    @Column(name = "level", nullable = false)
    private Integer level = 1;

    @Column(name = "xp", nullable = false)
    private Integer experience = 0;

    @Column(name = "base_hunger", nullable = false)
    private Integer baseHunger = 100;

    @Column(name = "base_mood", nullable = false)
    private Integer baseMood = 100;

    @Column(name = "rng_seed", nullable = false, updatable = false, length = 64)
    private String rngSeed;

    @Column(name = "action_seq", nullable = false)
    private Long actionSeq = 0L;

    @Column(name = "last_interaction_at", nullable = false)
    private Instant lastInteractionAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void prePersist() {
        if (name == null || name.isBlank()) {
            name = "Kaucjusz";
        }
        if (rngSeed == null || rngSeed.isBlank()){
            byte[] bytes = new byte[32];
            SECURE_RANDOM.nextBytes(bytes);
            rngSeed = HexFormat.of().formatHex(bytes);
        }
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        createdAt = createdAt.truncatedTo(ChronoUnit.SECONDS);

        if (actionSeq == null){
            actionSeq = 0L;
        }
        if (lastInteractionAt == null) {
            lastInteractionAt = createdAt;
        } else {
            lastInteractionAt = lastInteractionAt.truncatedTo(ChronoUnit.SECONDS);
        }
        if (level == null) {
            level = 1;
        }
        if (experience == null) {
            experience = 0;
        }
        if (baseHunger == null) {
            baseHunger = 100;
        }
        if (baseMood == null) {
            baseMood = 100;
        }
    }

    public Integer getXp() {
        return experience;
    }

    public void setXp(Integer xp) {
        this.experience = xp;
    }

    public Instant getLastFed() {
        return lastInteractionAt;
    }

    public void setLastFed(Instant lastFed) {
        this.lastInteractionAt = lastFed;
    }
}
