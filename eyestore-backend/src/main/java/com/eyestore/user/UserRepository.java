package com.eyestore.user;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByPhone(String phone);
    boolean existsByEmailIgnoreCase(String email);

    @Query("SELECT u FROM User u WHERE LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%')) " +
           "OR u.phone LIKE CONCAT('%', :q, '%')")
    List<User> searchUsers(@Param("q") String q);

    @Query("SELECT u.phone FROM User u " +
           "JOIN UserRole ur ON ur.userId = u.id " +
           "JOIN Role r ON r.id = ur.roleId " +
           "WHERE r.name = :roleName AND u.status = com.eyestore.user.UserStatus.ACTIVE " +
           "AND u.phone IS NOT NULL AND u.phone <> '' " +
           "ORDER BY u.createdAt ASC")
    List<String> findActivePhonesByRole(@Param("roleName") String roleName);
}
