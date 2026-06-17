package com.server.app.entities;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Table(name = "cuentas")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Builder
public class Cuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @Column(nullable = false)
    private String alias;

    @Column(nullable = false)
    private String moneda; // Ej: USD, EUR, SVC

    @Column(name = "saldo_base", nullable = false)
    private BigDecimal saldoBase;

    @Column(nullable = false)
    private String tipo; // Ahorro / Corriente

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "usuario_id", nullable = false)
    private User usuario;
}
