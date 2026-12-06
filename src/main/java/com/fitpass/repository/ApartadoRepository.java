package com.fitpass.repository;

import com.fitpass.entity.Apartado;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ApartadoRepository extends JpaRepository<Apartado, Long> {

    List<Apartado> findByEstadoOrderByCreadoEnDesc(String estado);

    List<Apartado> findByUsuarioIdAndEstadoOrderByCreadoEnDesc(Long usuarioId, String estado);

    Optional<Apartado> findByUsuarioIdAndProductoIdAndEstado(Long usuarioId, Long productoId, String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Apartado a WHERE a.usuarioId = :usuarioId AND a.estado = :estado ORDER BY a.creadoEn DESC")
    List<Apartado> findByUsuarioIdAndEstadoForUpdate(@Param("usuarioId") Long usuarioId, @Param("estado") String estado);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Apartado a WHERE a.usuarioId = :usuarioId AND a.productoId = :productoId AND a.estado = :estado")
    Optional<Apartado> findByUsuarioIdAndProductoIdAndEstadoForUpdate(@Param("usuarioId") Long usuarioId,
                                                                      @Param("productoId") Long productoId,
                                                                      @Param("estado") String estado);
}
