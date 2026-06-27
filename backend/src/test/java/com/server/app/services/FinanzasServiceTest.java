package com.server.app.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

@ExtendWith(MockitoExtension.class)
public class FinanzasServiceTest {

    @Mock
    private CuentaRepository cuentaRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private MovimientoRepository movimientoRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private FinanzasService finanzasService;

    @Test
    void testCrearCuenta_Success() {
        // Arrange
        User user = User.builder().id(1).username("owner").build();
        Cuenta cuentaDto = Cuenta.builder()
                .alias("Mi Ahorro")
                .moneda("USD")
                .saldoBase(BigDecimal.TEN)
                .tipo("AHORRO")
                .build();

        Cuenta savedCuenta = Cuenta.builder()
                .id(10)
                .alias("Mi Ahorro")
                .moneda("USD")
                .saldoBase(BigDecimal.TEN)
                .tipo("AHORRO")
                .usuario(user)
                .build();

        when(userService.findById(1)).thenReturn(user);
        when(cuentaRepository.save(any(Cuenta.class))).thenReturn(savedCuenta);

        // Act
        Cuenta result = finanzasService.crearCuenta(1, cuentaDto);

        // Assert
        assertNotNull(result);
        assertEquals(10, result.getId());
        assertEquals("Mi Ahorro", result.getAlias());
        assertEquals("USD", result.getMoneda());
        assertEquals(user, result.getUsuario());
        verify(cuentaRepository, times(1)).save(any(Cuenta.class));
    }

    @Test
    void testRealizarTransferencia_Success_SameCurrency() {
        // Arrange
        User user = User.builder().id(1).build();
        Cuenta cuentaOrigen = Cuenta.builder()
                .id(101)
                .alias("Origen")
                .moneda("USD")
                .saldoBase(new BigDecimal("100.00"))
                .usuario(user)
                .build();

        Cuenta cuentaDestino = Cuenta.builder()
                .id(102)
                .alias("Destino")
                .moneda("USD")
                .saldoBase(new BigDecimal("50.00"))
                .usuario(user)
                .build();

        Categoria catEgreso = Categoria.builder().id(1L).nombre("Transferencia").tipo("EGRESO").build();
        Categoria catIngreso = Categoria.builder().id(2L).nombre("Transferencia").tipo("INGRESO").build();

        when(cuentaRepository.findById(101)).thenReturn(Optional.of(cuentaOrigen));
        when(cuentaRepository.findById(102)).thenReturn(Optional.of(cuentaDestino));
        when(categoriaRepository.findByTipo("EGRESO")).thenReturn(Collections.singletonList(catEgreso));
        when(categoriaRepository.findByTipo("INGRESO")).thenReturn(Collections.singletonList(catIngreso));

        // Act
        finanzasService.realizarTransferencia(1, 101, 102, new BigDecimal("30.00"), "Transferencia test");

        // Assert
        assertEquals(new BigDecimal("70.00"), cuentaOrigen.getSaldoBase());
        assertEquals(new BigDecimal("80.00"), cuentaDestino.getSaldoBase());
        verify(cuentaRepository, times(1)).save(cuentaOrigen);
        verify(cuentaRepository, times(1)).save(cuentaDestino);
        verify(movimientoRepository, times(2)).save(any(Movimiento.class));
    }

    @Test
    void testRealizarTransferencia_Success_DifferentCurrency() {
        // Arrange
        User user = User.builder().id(1).build();
        Cuenta cuentaOrigen = Cuenta.builder()
                .id(101)
                .alias("Origen")
                .moneda("USD")
                .saldoBase(new BigDecimal("100.00"))
                .usuario(user)
                .build();

        Cuenta cuentaDestino = Cuenta.builder()
                .id(102)
                .alias("Destino")
                .moneda("EUR") // USD to EUR exchange rate is 0.92
                .saldoBase(new BigDecimal("50.00"))
                .usuario(user)
                .build();

        Categoria catEgreso = Categoria.builder().id(1L).nombre("Transferencia").tipo("EGRESO").build();
        Categoria catIngreso = Categoria.builder().id(2L).nombre("Transferencia").tipo("INGRESO").build();

        when(cuentaRepository.findById(101)).thenReturn(Optional.of(cuentaOrigen));
        when(cuentaRepository.findById(102)).thenReturn(Optional.of(cuentaDestino));
        when(categoriaRepository.findByTipo("EGRESO")).thenReturn(Collections.singletonList(catEgreso));
        when(categoriaRepository.findByTipo("INGRESO")).thenReturn(Collections.singletonList(catIngreso));

        // Act
        finanzasService.realizarTransferencia(1, 101, 102, new BigDecimal("10.00"), "Convert USD to EUR");

        // Assert
        // USD 10.00 subtracted from origin
        assertEquals(new BigDecimal("90.00"), cuentaOrigen.getSaldoBase());
        // USD 10.00 * 0.92 = EUR 9.20 added to destination -> 50.00 + 9.20 = 59.20
        assertEquals(new BigDecimal("59.20"), cuentaDestino.getSaldoBase());
        verify(cuentaRepository, times(1)).save(cuentaOrigen);
        verify(cuentaRepository, times(1)).save(cuentaDestino);
        verify(movimientoRepository, times(2)).save(any(Movimiento.class));
    }

    @Test
    void testRealizarTransferencia_InvalidAmount() {
        // Act & Assert
        assertThrows(BadRequestException.class, () -> 
            finanzasService.realizarTransferencia(1, 101, 102, BigDecimal.ZERO, "Zero amount")
        );
        assertThrows(BadRequestException.class, () -> 
            finanzasService.realizarTransferencia(1, 101, 102, new BigDecimal("-5.00"), "Negative amount")
        );
        verify(cuentaRepository, never()).save(any(Cuenta.class));
    }

    @Test
    void testRealizarTransferencia_AccountNotFound() {
        // Arrange
        when(cuentaRepository.findById(101)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(NotFoundException.class, () -> 
            finanzasService.realizarTransferencia(1, 101, 102, BigDecimal.TEN, "Not found")
        );
        verify(cuentaRepository, never()).save(any(Cuenta.class));
    }

    @Test
    void testRealizarTransferencia_NotOwner() {
        // Arrange
        User anotherUser = User.builder().id(99).build();
        Cuenta cuentaOrigen = Cuenta.builder()
                .id(101)
                .moneda("USD")
                .usuario(anotherUser)
                .build();

        Cuenta cuentaDestino = Cuenta.builder()
                .id(102)
                .moneda("USD")
                .build();

        when(cuentaRepository.findById(101)).thenReturn(Optional.of(cuentaOrigen));
        when(cuentaRepository.findById(102)).thenReturn(Optional.of(cuentaDestino));

        // Act & Assert
        assertThrows(ConfictException.class, () -> 
            finanzasService.realizarTransferencia(1, 101, 102, BigDecimal.TEN, "Not owner")
        );
        verify(cuentaRepository, never()).save(any(Cuenta.class));
    }

    @Test
    void testRealizarTransferencia_InsufficientFunds() {
        // Arrange
        User user = User.builder().id(1).build();
        Cuenta cuentaOrigen = Cuenta.builder()
                .id(101)
                .moneda("USD")
                .saldoBase(new BigDecimal("5.00"))
                .usuario(user)
                .build();

        Cuenta cuentaDestino = Cuenta.builder()
                .id(102)
                .moneda("USD")
                .build();

        when(cuentaRepository.findById(101)).thenReturn(Optional.of(cuentaOrigen));
        when(cuentaRepository.findById(102)).thenReturn(Optional.of(cuentaDestino));

        // Act & Assert
        assertThrows(ConfictException.class, () -> 
            finanzasService.realizarTransferencia(1, 101, 102, BigDecimal.TEN, "Insufficient funds")
        );
        verify(cuentaRepository, never()).save(any(Cuenta.class));
    }
}
