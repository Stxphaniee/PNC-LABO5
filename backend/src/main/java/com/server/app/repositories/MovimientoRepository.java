package com.server.app.repositories;

import com.server.app.entities.Movimiento;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

    Page<Movimiento> findByCuentaUsuarioId(int usuarioId, Pageable pageable);

    Page<Movimiento> findByCuentaUsuarioIdAndFechaBetween(
            int usuarioId,
            LocalDateTime start,
            LocalDateTime end,
            Pageable pageable
    );
}
