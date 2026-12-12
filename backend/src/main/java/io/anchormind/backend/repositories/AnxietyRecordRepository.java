package io.anchormind.backend.repositories;

import io.anchormind.backend.domain.entities.AnxietyRecord;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnxietyRecordRepository extends BaseRepository<AnxietyRecord, Long> {

    @Query("SELECT ar FROM AnxietyRecord ar " +
            "JOIN FETCH ar.user u " +
            "LEFT JOIN FETCH u.clinic " +
            "WHERE ar.active = true " +
            "ORDER BY ar.timeStamp DESC")
    List<AnxietyRecord> findAllActiveWithUserAndClinic();

    @Query("SELECT ar FROM AnxietyRecord ar " +
            "JOIN FETCH ar.user u " +
            "LEFT JOIN FETCH u.clinic " +
            "WHERE u.id = :userId AND ar.active = true " +
            "ORDER BY ar.timeStamp DESC")
    List<AnxietyRecord> findByUserId(@Param("userId") Long userId);

    @Query("SELECT ar FROM AnxietyRecord ar " +
            "JOIN FETCH ar.user u " +
            "LEFT JOIN FETCH u.clinic c " +
            "WHERE c.id = :clinicId AND ar.active = true " +
            "ORDER BY ar.timeStamp DESC")
    List<AnxietyRecord> findAllByClinicId(@Param("clinicId") Long clinicId);
}
