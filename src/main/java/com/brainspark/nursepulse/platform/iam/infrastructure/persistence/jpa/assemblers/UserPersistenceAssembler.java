package com.brainspark.nursepulse.platform.iam.infrastructure.persistence.jpa.assemblers;

import com.brainspark.nursepulse.platform.iam.domain.model.aggregates.User;
import com.brainspark.nursepulse.platform.iam.infrastructure.persistence.jpa.entities.UserPersistenceEntity;

import java.util.HashSet;

/**
 * Static assembler between IAM user domain and persistence representations.
 */
public final class UserPersistenceAssembler {

    private UserPersistenceAssembler() {
    }

    public static User toDomainFromPersistence(UserPersistenceEntity entity) {
        if (entity == null) return null;
        var domain = new User();
        domain.setId(entity.getId());
        domain.setUsername(entity.getUsername());
        domain.setPassword(entity.getPassword());
        domain.setFirstName(entity.getFirstName());
        domain.setLastName(entity.getLastName());
        domain.setEmail(entity.getEmail());
        domain.setPhone(entity.getPhone());
        domain.setAge(entity.getAge());
        domain.setEmailVerified(entity.isEmailVerified());
        domain.setVerificationToken(entity.getVerificationToken());
        domain.setVerificationTokenExpiresAt(entity.getVerificationTokenExpiresAt());
        domain.setResetToken(entity.getResetToken());
        domain.setResetTokenExpiresAt(entity.getResetTokenExpiresAt());
        domain.setRoles(entity.getRoles().stream()
                .map(RolePersistenceAssembler::toDomainFromPersistence)
                .collect(java.util.stream.Collectors.toSet()));
        return domain;
    }

    public static UserPersistenceEntity toPersistenceFromDomain(User user) {
        if (user == null) return null;
        var entity = new UserPersistenceEntity();
        // Only set ID if the user is being updated (has a non-null ID)
        // For new users, leave ID null to allow JPA to generate it
        if (user.getId() != null) {
            entity.setId(user.getId());
        }
        entity.setUsername(user.getUsername());
        entity.setPassword(user.getPassword());
        entity.setFirstName(user.getFirstName());
        entity.setLastName(user.getLastName());
        entity.setEmail(user.getEmail());
        entity.setPhone(user.getPhone());
        entity.setAge(user.getAge());
        entity.setEmailVerified(user.isEmailVerified());
        entity.setVerificationToken(user.getVerificationToken());
        entity.setVerificationTokenExpiresAt(user.getVerificationTokenExpiresAt());
        entity.setResetToken(user.getResetToken());
        entity.setResetTokenExpiresAt(user.getResetTokenExpiresAt());
        entity.setRoles(user.getRoles() == null
                ? new HashSet<>()
                : user.getRoles().stream()
                .map(RolePersistenceAssembler::toPersistenceFromDomain)
                .collect(java.util.stream.Collectors.toSet()));
        return entity;
    }
}
