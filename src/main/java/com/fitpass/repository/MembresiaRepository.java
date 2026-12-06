package com.fitpass.repository;

import com.fitpass.entity.Membresia;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface MembresiaRepository extends JpaRepository<Membresia, Long> {

    Optional<Membresia> findFirstByUsuarioIdAndActivaTrueAndFechaFinGreaterThanEqualOrderByIdDesc(Long usuarioId, LocalDate fecha);

    List<Membresia> findByUsuarioIdOrderByIdDesc(Long usuarioId);

    Optional<Membresia> findTopByUsuarioIdAndEstadoPagoIgnoreCaseOrderByIdDesc(Long usuarioId, String estadoPago);

    boolean existsByUsuarioIdAndEstadoPagoIgnoreCase(Long usuarioId, String estadoPago);

    boolean existsByUsuarioIdAndActivaTrueAndEstadoPagoIgnoreCaseAndFechaFinGreaterThanEqual(Long usuarioId, String estadoPago, LocalDate fecha);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Membresia m WHERE m.usuario.id = :usuarioId AND UPPER(m.estadoPago) = UPPER(:estadoPago) ORDER BY m.id DESC")
    List<Membresia> findByUsuarioIdAndEstadoPagoForUpdate(@Param("usuarioId") Long usuarioId, @Param("estadoPago") String estadoPago);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Membresia m WHERE m.id = :id")
    Optional<Membresia> findByIdForUpdate(@Param("id") Long id);
}
