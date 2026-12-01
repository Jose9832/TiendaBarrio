package org.surta.backend.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "proveedor")
@Getter
@Setter
@NoArgsConstructor
public class Proveedor {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String nombre;

    private String telefono;

    private String direccion;

    @Column(nullable = false)
    private boolean activo = true;
}
