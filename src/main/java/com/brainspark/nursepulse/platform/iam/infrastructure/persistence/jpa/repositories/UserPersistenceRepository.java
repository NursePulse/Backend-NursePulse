package com.brainspark.nursepulse.platform.iam.infrastructure.persistence.jpa.repositories;

import com.brainspark.nursepulse.platform.iam.infrastructure.persistence.jpa.entities.UserPersistenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data repository for IAM user persistence entities.
 */
@Repository
public interface UserPersistenceRepository extends JpaRepository<UserPersistenceEntity, Long>
{
    /**
     * This method is responsible for finding the user by username.
     * @param username The username.
     * @return The user object.
     */
    Optional<UserPersistenceEntity> findByUsername(String username);

    /**
     * This method is responsible for finding the user by their email verification token.
     * @param verificationToken The verification token.
     * @return The user object.
     */
    Optional<UserPersistenceEntity> findByVerificationToken(String verificationToken);

    /**
     * This method is responsible for finding the user by their password reset token.
     * @param resetToken The reset token.
     * @return The user object.
     */
    Optional<UserPersistenceEntity> findByResetToken(String resetToken);

    /**
     * This method is responsible for finding the user by their email.
     * @param email The email.
     * @return The user object.
     */
    Optional<UserPersistenceEntity> findByEmail(String email);

    /**
     * This method is responsible for checking if the user exists by username.
     * @param username The username.
     * @return True if the user exists, false otherwise.
     */
    boolean existsByUsername(String username);

    /**
     * This method is responsible for checking if a user exists by email.
     * @param email The email.
     * @return True if the user exists, false otherwise.
     */
    boolean existsByEmail(String email);

    /**
     * This method is responsible for checking if a user exists by phone.
     * @param phone The phone.
     * @return True if the user exists, false otherwise.
     */
    boolean existsByPhone(String phone);

}
