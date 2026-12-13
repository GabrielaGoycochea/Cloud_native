package cl.eventos.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collections;

@Configuration
public class SecurityConfig {

    // Valores que vienen en el claim "extension_roles" del token de Azure AD B2C
    public static final String ROL_ADMIN = "ADMIN";       // todos los endpoints, excepto descargar tickets
    public static final String ROL_DESCARGA = "DESCARGA"; // solo endpoints de descargar tickets

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/error").permitAll()
                // Rol DESCARGA: unicamente los endpoints de descarga de tickets
                .requestMatchers(HttpMethod.GET,
                        "/api/tickets/*/descargar",
                        "/api/tickets/evento/*/descargar",
                        "/api/tickets/usuario/*/descargar").hasRole(ROL_DESCARGA)
                // Rol ADMIN: el resto de los endpoints
                .requestMatchers("/api/**").hasRole(ROL_ADMIN)
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String rol = jwt.getClaimAsString("extension_roles");
            if (rol == null || rol.isBlank()) {
                return Collections.<GrantedAuthority>emptyList();
            }
            return Collections.<GrantedAuthority>singletonList(
                new SimpleGrantedAuthority("ROLE_" + rol.trim().toUpperCase()));
        });
        return converter;
    }
}
