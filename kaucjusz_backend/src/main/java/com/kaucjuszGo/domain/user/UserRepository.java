package com.kaucjuszGo.domain.user;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    public Optional<UserEntity> findUserByFirebaseUid(String firebaseId);

    boolean existsByFirebaseUid(String firebaseUid);

    @Query("SELECT u.role FROM UserEntity u WHERE u.firebaseUid = :firebaseUid AND u.deletedAt IS NULL")
    Optional<UserRole> findActiveRoleByFirebaseUid(@Param("firebaseUid") String firebaseUid);

    @Query("SELECT u.id FROM UserEntity u WHERE u.firebaseUid = :firebaseUid AND u.deletedAt IS NULL")
    Optional<UUID> findActiveIdByFirebaseUid(@Param("firebaseUid") String firebaseUid);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UserEntity u WHERE u.id = :id")
    Optional<UserEntity> findByIdForUpdate(@Param("id") UUID id);
}
