package com.kaucjuszGo.domain.pet;

import java.time.Instant;
import java.util.UUID;

import org.springframework.data.domain.Persistable;

import com.kaucjuszGo.domain.user.UserEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "processed_pet_operations")
@Getter
@Setter
@NoArgsConstructor
public class ProcessedPetOperationEntity implements Persistable<UUID> {
    @Id
    @Column(name = "operation_id", nullable = false, updatable = false)
    private UUID operationId; 

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private UserEntity user;
    
    @Column(name = "processed_at", nullable = false, updatable = false) 
    private Instant processedAt;

    @Transient 
    private boolean isNew = true;

    @Override 
    public UUID getId(){
        return operationId;
    }

    @Override 
    public boolean isNew(){
        return isNew;
    }

    @PostPersist
    @PostLoad
    private void markNotNew() {
        this.isNew = false;
    }
}
