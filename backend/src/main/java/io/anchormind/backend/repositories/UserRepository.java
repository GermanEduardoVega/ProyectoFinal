package io.anchormind.backend.repositories;

import io.anchormind.backend.domain.entities.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends BaseRepository<User, Long> {
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.clinic WHERE u.username = :username AND u.active = true")
    Optional<User> findActiveByUsername(@Param("username") String username);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.clinic WHERE LOWER(u.email) = LOWER(:email) AND u.active = true")
    Optional<User> findActiveByEmail(@Param("email") String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.clinic WHERE u.id = :id AND u.active = true")
    Optional<User> findActiveById(@Param("id") Long id);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);
}
