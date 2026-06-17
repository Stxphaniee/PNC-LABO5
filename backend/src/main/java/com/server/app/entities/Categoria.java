package com.server.app.entities;

import jakarta.persistence.*;
import lombok.*;

@Table(name = "categorias")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Builder
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String tipo; // Ingreso / Egreso

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "categoria_padre_id", nullable = true)
    private Categoria categoriaPadre;
}
