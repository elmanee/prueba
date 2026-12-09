package com.proyecto.servicios.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

@Entity
@Table(name = "usuarios")
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class Usuario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id", nullable = false, unique = true)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Cliente cliente;

    @NotBlank @Email
    @Column(nullable = false, length = 150, unique = true)
    private String correo;

    @NotBlank
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String estatus = "ACTIVO";

    @Builder.Default
    @Column(name = "rol", nullable = false, length = 10)
    private String rol = "CLIENTE";

    @Builder.Default
    @Column(name = "version_token", nullable = false)
    private Long versionToken = 0L;

    @Builder.Default
    @Column(name = "permiso_edicion_clientes", nullable = false)
    private Boolean permisoEdicionClientes = false;

    @Builder.Default
    @Column(name = "permiso_historial_ajeno", nullable = false)
    private Boolean permisoHistorialAjeno = false;

    @Builder.Default
    @Column(name = "permiso_consulta_clientes", nullable = false)
    private Boolean permisoConsultaClientes = false;

    @Builder.Default
    @Column(name = "permiso_restablecimiento", nullable = false)
    private Boolean permisoRestablecimiento = false;

    @Builder.Default
    @Column(name = "permiso_gestion_roles", nullable = false)
    private Boolean permisoGestionRoles = false;

    @Builder.Default
    @Column(name = "permiso_fondeo_demo", nullable = false)
    private Boolean permisoFondeoDemo = false;
}
