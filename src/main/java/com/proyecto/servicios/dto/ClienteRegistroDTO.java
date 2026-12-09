package com.proyecto.servicios.dto;

import lombok.Data;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.math.BigDecimal;

@Data
public class ClienteRegistroDTO {
    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres")
    @Pattern(regexp = "^[\\p{L}][\\p{L} .'-]*$", message = "Formato de nombre inválido")
    private String nombre;
    @jakarta.validation.constraints.Size(max = 50)
    @jakarta.validation.constraints.Pattern(regexp = "^$|^[\\p{L}][\\p{L} .'-]*$")
    private String segundoNombre;
    @NotBlank(message = "El apellido paterno es obligatorio")
    @Size(min = 2, max = 50, message = "El apellido paterno debe tener entre 2 y 50 caracteres")
    @Pattern(regexp = "^[\\p{L}][\\p{L} .'-]*$", message = "Formato de apellido paterno inválido")
    private String apellidoPaterno;
    @NotBlank(message = "El apellido materno es obligatorio")
    @Size(min = 2, max = 50, message = "El apellido materno debe tener entre 2 y 50 caracteres")
    @Pattern(regexp = "^[\\p{L}][\\p{L} .'-]*$", message = "Formato de apellido materno inválido")
    private String apellidoMaterno;
    @NotNull(message = "La fecha de nacimiento es obligatoria")
    private LocalDate fechaNacimiento;
    @NotBlank(message = "La entidad de nacimiento es obligatoria")
    @Size(min = 2, max = 40)
    private String entidadNacimiento;
    @NotBlank(message = "La CURP es obligatoria")
    @Size(min = 18, max = 18, message = "La CURP debe tener exactamente 18 caracteres")
    @Pattern(regexp = "^[A-Z0-9]{18}$", message = "Formato de CURP inválido")
    private String curp;
    @NotBlank(message = "El RFC es obligatorio")
    @Size(min = 12, max = 13, message = "El RFC debe tener 12 o 13 caracteres")
    @Pattern(regexp = "^[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}$", message = "Formato de RFC inválido")
    private String rfc;
    @NotNull(message = "El sexo es obligatorio")
    private Short sexoId;
    @Size(max = 20, message = "El sexo no puede exceder 20 caracteres")
    private String sexo;

    @NotNull(message = "La nacionalidad es obligatoria")
    private Short nacionalidadId;
    @Size(max = 50, message = "La nacionalidad no puede exceder 50 caracteres")
    private String nacionalidad;

    @NotNull(message = "El estado civil es obligatorio")
    private Short estadoCivilId;
    @Size(max = 50, message = "El estado civil no puede exceder 50 caracteres")
    private String estadoCivil;
    
    @JsonAlias("correoElectronico")
    @NotBlank(message = "El correo es obligatorio")
    @Size(max = 254, message = "El correo no puede exceder 254 caracteres")
    @Email(message = "El formato del correo no es válido")
    private String correo;
    @NotBlank(message = "El teléfono móvil es obligatorio")
    @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono móvil debe tener exactamente 10 dígitos")
    private String telefonoMovil;
    @Pattern(regexp = "^$|^[0-9]{10}$", message = "El teléfono alternativo debe tener 10 dígitos o dejarse vacío")
    private String telefonoAlternativo;
    
    @NotBlank(message = "La ocupación es obligatoria")
    @Size(max = 60, message = "La ocupación no puede exceder 60 caracteres")
    private String ocupacion;

    @NotBlank(message = "La empresa es obligatoria")
    @Size(max = 100, message = "La empresa no puede exceder 100 caracteres")
    @Pattern(regexp = "^[\\p{L}\\p{N} .,'&()/-]+$", message = "Formato de empresa inválido")
    private String empresa;

    @NotNull(message = "El ingreso mensual es obligatorio")
    @jakarta.validation.constraints.Positive(message = "El ingreso mensual debe ser mayor que cero")
    @jakarta.validation.constraints.Digits(integer = 10, fraction = 2, message = "El ingreso debe tener hasta 10 enteros y 2 decimales")
    private BigDecimal ingresoMensual;

    @NotNull(message = "El domicilio es obligatorio")
    @Valid
    private DomicilioRegistroDTO domicilio;
    
    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 6, max = 72, message = "La contraseña debe tener entre 6 y 72 caracteres")
    @JsonAlias("password")
    private String rawPassword;

    @Data
    public static class DomicilioRegistroDTO {
        @NotBlank @Size(min = 2, max = 150)
        private String calle;
        @NotBlank @Size(max = 20) @Pattern(regexp = "^[\\p{L}\\p{N} .#/-]+$", message = "Formato de número exterior inválido")
        private String numeroExterior;
        @Size(max = 20) @Pattern(regexp = "^$|^[\\p{L}\\p{N} .#/-]+$", message = "Formato de número interior inválido")
        private String numeroInterior;
        @Size(max = 100)
        private String colonia;
        @NotBlank @Pattern(regexp = "^[0-9]{5}$", message = "El código postal debe tener 5 dígitos")
        private String codigoPostal;
        @Size(max = 50)
        private String municipio;
        @Size(max = 50)
        private String estado;
        @Size(max = 50)
        private String pais;
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive
        private Integer asentamientoId;
        @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive
        private Short paisId;
    }
}
