package com.proyecto.servicios.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class MailjetEmailService {
    private static final String SEND_API = "https://api.mailjet.com/v3.1/send";

    @Value("${app.mailjet.api-key:}")
    private String apiKey;

    @Value("${app.mailjet.secret-key:}")
    private String secretKey;

    @Value("${app.mailjet.from:}")
    private String remitente;

    @Value("${app.mailjet.from-name:GPago}")
    private String nombreRemitente;

    private final RestClient client = RestClient.create();

    public boolean estaConfigurado() {
        return noVacio(apiKey) && noVacio(secretKey) && noVacio(remitente);
    }

    public void enviarTexto(String destinatario, String asunto, String texto) {
        if (!estaConfigurado()) {
            throw new IllegalStateException("Mailjet no está configurado.");
        }

        Map<String, Object> mensaje = Map.of(
                "From", Map.of("Email", remitente, "Name", nombreRemitente),
                "To", List.of(Map.of("Email", destinatario)),
                "Subject", asunto,
                "TextPart", texto
        );
        Map<String, Object> payload = Map.of("Messages", List.of(mensaje));

        try {
            client.post()
                    .uri(SEND_API)
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers -> headers.setBasicAuth(apiKey, secretKey))
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException ex) {
            log.warn("Falló el envío HTTPS de correo por Mailjet ({}): {}",
                    ex.getClass().getSimpleName(), ex.getMessage());
            throw ex;
        }
    }

    private boolean noVacio(String valor) {
        return valor != null && !valor.isBlank();
    }
}

