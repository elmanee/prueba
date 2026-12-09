package com.proyecto.servicios.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.UUID;

public record OtpVerificationDTO(@NotNull @JsonAlias("challengeId") UUID desafioId,
                                 @NotBlank @Pattern(regexp = "\\d{6}") @JsonAlias("codigo") String codigoOtp,
                                 String plataforma) {}
