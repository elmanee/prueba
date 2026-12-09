package com.proyecto.servicios.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.config.Customizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtAuthFilter jwtAuthFilter;

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"status\":401,\"error\":\"No autorizado\",\"message\":\"El token es inválido o expiró. Inicia sesión nuevamente.\"}");
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"status\":403,\"error\":\"Acceso denegado\",\"message\":\"Tu usuario no tiene el rol o permiso requerido.\"}");
                        }))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/catalogos/**").permitAll()
                        .requestMatchers("/auth/logout", "/auth/me").authenticated()
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/productos", "/productos/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/clientes/registro").permitAll()
                        .requestMatchers("/api/v1/servicios/transacciones/*/conciliar").hasRole("EJECUTIVO")
                        .requestMatchers("/api/v1/servicios/transacciones/**").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/api/v1/servicios/**").hasRole("CLIENTE")
                        .requestMatchers("/api/v1/clientes/baja").hasRole("EJECUTIVO")
                        .requestMatchers("/api/v1/clientes/**").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/api/v1/cuentas/**").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/api/v1/usuarios/cambiar-password").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/api/v1/usuarios/buscar").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/api/v1/usuarios/gestionar-rol").hasAuthority("PERM_GESTION_ROLES")
                        .requestMatchers("/api/v1/usuarios/restablecimiento").hasAuthority("PERM_RESTABLECIMIENTO")
                        .requestMatchers("/api/v1/usuarios/**").hasRole("EJECUTIVO")
                        .requestMatchers("/api/simulacion/**").hasAnyRole("CLIENTE", "EJECUTIVO")
                        .requestMatchers("/personas", "/personasActualiza", "/personasElimina").hasRole("EJECUTIVO")
                        .anyRequest().authenticated()
                );

        http.addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
