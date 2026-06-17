package com.server.app.controllers;

import com.server.app.dto.response.Pagination;
import com.server.app.dto.response.PaginationMeta;
import com.server.app.entities.Categoria;
import com.server.app.entities.Cuenta;
import com.server.app.entities.Movimiento;
import com.server.app.entities.User;
import com.server.app.services.FinanzasService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/finanzas")
public class FinanzasController {

    private final FinanzasService finanzasService;

    public FinanzasController(FinanzasService finanzasService) {
        this.finanzasService = finanzasService;
    }

    @GetMapping("/cuentas")
    public ResponseEntity<List<Cuenta>> obtenerCuentas(Authentication authentication) {
        User user = (User) authentication.getPrincipal();
        return ResponseEntity.ok(finanzasService.obtenerCuentas(user.getId()));
    }

    @PostMapping("/cuentas")
    public ResponseEntity<Cuenta> crearCuenta(
            Authentication authentication,
            @Valid @RequestBody Cuenta cuentaDto
    ) {
        User user = (User) authentication.getPrincipal();
        return ResponseEntity.ok(finanzasService.crearCuenta(user.getId(), cuentaDto));
    }

    @GetMapping("/movimientos")
    public ResponseEntity<Pagination<Movimiento>> obtenerMovimientos(
            Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end
    ) {
        User user = (User) authentication.getPrincipal();
        Page<Movimiento> p = finanzasService.obtenerMovimientosPaginados(user.getId(), page, size, start, end);

        return ResponseEntity.ok(new Pagination<>(
                p.getContent(),
                new PaginationMeta(
                        p.getNumber(),
                        p.getSize(),
                        p.getTotalPages(),
                        p.getTotalElements()
                )
        ));
    }

    @PostMapping("/transferencias")
    public ResponseEntity<Map<String, String>> realizarTransferencia(
            Authentication authentication,
            @Valid @RequestBody TransferenciaRequest request
    ) {
        User user = (User) authentication.getPrincipal();
        finanzasService.realizarTransferencia(
                user.getId(),
                request.getCuentaOrigenId(),
                request.getCuentaDestinoId(),
                request.getMonto(),
                request.getDescripcion()
        );
        return ResponseEntity.ok(Map.of("message", "Transferencia realizada con éxito"));
    }

    @GetMapping("/categorias")
    public ResponseEntity<List<Categoria>> obtenerCategorias() {
        return ResponseEntity.ok(finanzasService.obtenerCategorias());
    }

    @Data
    public static class TransferenciaRequest {
        @NotNull(message = "La cuenta de origen es obligatoria")
        private Integer cuentaOrigenId;

        @NotNull(message = "La cuenta de destino es obligatoria")
        private Integer cuentaDestinoId;

        @NotNull(message = "El monto es obligatorio")
        @Positive(message = "El monto debe ser un número positivo")
        private BigDecimal monto;

        private String descripcion;
    }
}
