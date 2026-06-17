package com.server.app.services;

import com.server.app.entities.Categoria;
import com.server.app.entities.Cuenta;
import com.server.app.entities.Movimiento;
import com.server.app.entities.User;
import com.server.app.exceptions.BadRequestException;
import com.server.app.exceptions.ConfictException;
import com.server.app.exceptions.NotFoundException;
import com.server.app.repositories.CategoriaRepository;
import com.server.app.repositories.CuentaRepository;
import com.server.app.repositories.MovimientoRepository;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

@Service
@AllArgsConstructor
public class FinanzasService {

    private final CuentaRepository cuentaRepository;
    private final CategoriaRepository categoriaRepository;
    private final MovimientoRepository movimientoRepository;
    private final UserService userService;

    public List<Cuenta> obtenerCuentas(int usuarioId) {
        return cuentaRepository.findByUsuarioId(usuarioId);
    }

    @Transactional
    public Cuenta crearCuenta(int usuarioId, Cuenta cuentaDto) {
        User user = userService.findById(usuarioId);

        Cuenta cuenta = Cuenta.builder()
                .alias(cuentaDto.getAlias())
                .moneda(cuentaDto.getMoneda() != null ? cuentaDto.getMoneda().toUpperCase() : "USD")
                .saldoBase(cuentaDto.getSaldoBase() != null ? cuentaDto.getSaldoBase() : BigDecimal.ZERO)
                .tipo(cuentaDto.getTipo() != null ? cuentaDto.getTipo().toUpperCase() : "AHORRO")
                .usuario(user)
                .build();

        return cuentaRepository.save(cuenta);
    }

    public Page<Movimiento> obtenerMovimientosPaginados(int usuarioId, int page, int size, LocalDateTime start, LocalDateTime end) {
        // Ordenar por fecha descendente (más recientes primero)
        Pageable pageable = PageRequest.of(page, size, Sort.by("fecha").descending());

        if (start != null && end != null) {
            return movimientoRepository.findByCuentaUsuarioIdAndFechaBetween(usuarioId, start, end, pageable);
        }

        return movimientoRepository.findByCuentaUsuarioId(usuarioId, pageable);
    }

    @Transactional
    public void realizarTransferencia(int usuarioId, int cuentaOrigenId, int cuentaDestinoId, BigDecimal monto, String descripcion) {
        if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("El monto de la transferencia debe ser mayor a cero");
        }

        Cuenta cuentaOrigen = cuentaRepository.findById(cuentaOrigenId)
                .orElseThrow(() -> new NotFoundException("Cuenta de origen no encontrada"));

        Cuenta cuentaDestino = cuentaRepository.findById(cuentaDestinoId)
                .orElseThrow(() -> new NotFoundException("Cuenta de destino no encontrada"));

        // Validar propiedad de la cuenta origen
        if (cuentaOrigen.getUsuario().getId() != usuarioId) {
            throw new ConfictException("No tienes permisos sobre la cuenta de origen");
        }

        // Validar fondos suficientes
        if (cuentaOrigen.getSaldoBase().compareTo(monto) < 0) {
            throw new ConfictException("Fondos insuficientes en la cuenta de origen");
        }

        // Obtener tasa de cambio
        BigDecimal tasaCambio = obtenerTasaDeCambio(cuentaOrigen.getMoneda(), cuentaDestino.getMoneda());
        BigDecimal montoDestino = monto.multiply(tasaCambio).setScale(2, RoundingMode.HALF_UP);

        // Actualizar saldos
        cuentaOrigen.setSaldoBase(cuentaOrigen.getSaldoBase().subtract(monto));
        cuentaDestino.setSaldoBase(cuentaDestino.getSaldoBase().add(montoDestino));

        cuentaRepository.save(cuentaOrigen);
        cuentaRepository.save(cuentaDestino);

        // Obtener o crear categoría especial para transferencias
        Categoria catTransferencia = categoriaRepository.findByTipo("EGRESO").stream()
                .filter(c -> c.getNombre().equalsIgnoreCase("Transferencia"))
                .findFirst()
                .orElseGet(() -> {
                    Categoria c = Categoria.builder()
                            .nombre("Transferencia")
                            .tipo("EGRESO")
                            .build();
                    return categoriaRepository.save(c);
                });

        Categoria catTransferenciaIngreso = categoriaRepository.findByTipo("INGRESO").stream()
                .filter(c -> c.getNombre().equalsIgnoreCase("Transferencia"))
                .findFirst()
                .orElseGet(() -> {
                    Categoria c = Categoria.builder()
                            .nombre("Transferencia")
                            .tipo("INGRESO")
                            .build();
                    return categoriaRepository.save(c);
                });

        // Registrar movimientos
        String desc = (descripcion != null && !descripcion.isBlank()) ? descripcion : "Transferencia entre cuentas";

        // Egreso en cuenta origen
        Movimiento movEgreso = Movimiento.builder()
                .monto(monto.negate())
                .monedaOriginal(cuentaOrigen.getMoneda())
                .tasaCambio(BigDecimal.ONE)
                .fecha(LocalDateTime.now())
                .descripcion(desc + " (a cuenta " + cuentaDestino.getAlias() + ")")
                .cuenta(cuentaOrigen)
                .categoria(catTransferencia)
                .build();

        // Ingreso en cuenta destino
        Movimiento movIngreso = Movimiento.builder()
                .monto(montoDestino)
                .monedaOriginal(cuentaOrigen.getMoneda())
                .tasaCambio(tasaCambio)
                .fecha(LocalDateTime.now())
                .descripcion(desc + " (de cuenta " + cuentaOrigen.getAlias() + ")")
                .cuenta(cuentaDestino)
                .categoria(catTransferenciaIngreso)
                .build();

        movimientoRepository.save(movEgreso);
        movimientoRepository.save(movIngreso);
    }

    public List<Categoria> obtenerCategorias() {
        List<Categoria> categorias = categoriaRepository.findAll();
        if (categorias.isEmpty()) {
            // Inicializar categorías por defecto
            String[][] valoresDefault = {
                    {"Salario", "INGRESO"},
                    {"Inversiones", "INGRESO"},
                    {"Otros Ingresos", "INGRESO"},
                    {"Alimentación", "EGRESO"},
                    {"Transporte", "EGRESO"},
                    {"Servicios Públicos", "EGRESO"},
                    {"Salud", "EGRESO"},
                    {"Educación", "EGRESO"},
                    {"Entretenimiento", "EGRESO"}
            };
            for (String[] val : valoresDefault) {
                Categoria c = Categoria.builder()
                        .nombre(val[0])
                        .tipo(val[1])
                        .build();
                categoriaRepository.save(c);
            }
            categorias = categoriaRepository.findAll();
        }
        return categorias;
    }

    private BigDecimal obtenerTasaDeCambio(String deMoneda, String aMoneda) {
        if (deMoneda.equalsIgnoreCase(aMoneda)) return BigDecimal.ONE;

        // Simulador de conversión de monedas comunes
        String clave = deMoneda.toUpperCase() + "_" + aMoneda.toUpperCase();
        return switch (clave) {
            case "USD_EUR" -> new BigDecimal("0.92");
            case "EUR_USD" -> new BigDecimal("1.09");
            case "USD_SVC" -> new BigDecimal("8.75");
            case "SVC_USD" -> new BigDecimal("0.11");
            case "EUR_SVC" -> new BigDecimal("9.50");
            case "SVC_EUR" -> new BigDecimal("0.10");
            default -> BigDecimal.ONE;
        };
    }
}
