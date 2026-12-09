package com.proyecto.servicios.dto;

import lombok.Data;
import java.time.LocalDate;
import java.math.BigDecimal;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Data
public class ClienteUpdateDTO {
    @Size(min = 2, max = 50) @Pattern(regexp = "^$|^[\\p{L}][\\p{L} .'-]*$")
    private String nombre;
    @Size(max = 50) @Pattern(regexp = "^$|^[\\p{L}][\\p{L} .'-]*$")
    private String segundoNombre;
    @Size(min = 2, max = 50) @Pattern(regexp = "^$|^[\\p{L}][\\p{L} .'-]*$")
    private String apellidoPaterno;
    @Size(min = 2, max = 50) @Pattern(regexp = "^$|^[\\p{L}][\\p{L} .'-]*$")
    private String apellidoMaterno;
    private LocalDate fechaNacimiento;
    private String sexo;
    private String nacionalidad;
    private String estadoCivil;
    
    @Size(max = 254) @Email
    private String correo;
    @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono móvil debe tener exactamente 10 dígitos")
    private String telefonoMovil;
    @Pattern(regexp = "^$|^[0-9]{10}$", message = "El teléfono alternativo debe tener 10 dígitos o dejarse vacío")
    private String telefonoAlternativo;
    
    @Size(max = 60)
    private String ocupacion;
    @Size(max = 100) @Pattern(regexp = "^$|^[\\p{L}\\p{N} .,'&()/-]+$")
    private String empresa;
    @Positive @Digits(integer = 10, fraction = 2)
    private BigDecimal ingresoMensual;
    
    // Datos de domicilio
    @Size(min = 2, max = 150)
    private String calle;
    @Size(max = 20) @Pattern(regexp = "^$|^[\\p{L}\\p{N} .#/-]+$")
    private String numeroExterior;
    @Size(max = 20) @Pattern(regexp = "^$|^[\\p{L}\\p{N} .#/-]+$")
    private String numeroInterior;
    @Size(max = 100)
    private String colonia;
    @Pattern(regexp = "^[0-9]{5}$", message = "El código postal debe tener cinco dígitos")
    private String codigoPostal;
    @Size(max = 100)
    private String municipio;
    @Size(max = 100)
    private String estado;
    @Size(max = 50)
    private String pais;
    private Integer asentamientoId;
    private Short paisId;
}
