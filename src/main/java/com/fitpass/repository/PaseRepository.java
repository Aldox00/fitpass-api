package com.fitpass.repository;

import com.fitpass.entity.Pase;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaseRepository extends JpaRepository<Pase, Long> {

    List<Pase> findByUsuarioIdOrderByFechaCheckInDesc(Long usuarioId);
    List<Pase> findByGimnasioIdOrderByFechaCheckInDesc(Long gimnasioId);
    List<Pase> findByGimnasioIdAndFechaCheckInBetween(Long gimnasioId, LocalDateTime inicio, LocalDateTime fin);

    Optional<Pase> findFirstByUsuarioIdAndFechaCheckOutIsNullOrderByFechaCheckInDesc(Long usuarioId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pase p WHERE p.usuario.id = :usuarioId AND p.fechaCheckOut IS NULL ORDER BY p.fechaCheckIn DESC")
    List<Pase> findAbiertosByUsuarioIdForUpdate(@Param("usuarioId") Long usuarioId);
}
