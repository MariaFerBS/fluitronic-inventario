package com.fluitronic.inventario.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;
import java.util.Collection;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean
    public AuthenticationSuccessHandler rolRedirectSuccessHandler() {
        return new AuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Authentication authentication
            ) throws IOException, ServletException {
                Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
                String targetUrl = "/catalogo";

                for (GrantedAuthority authority : authorities) {
                    String role = authority.getAuthority();
                    if ("ROLE_ADMINISTRADOR".equals(role) || "ROLE_JEFE_ALMACEN".equals(role)) {
                        targetUrl = "/dashboard";
                        break;
                    } else if ("ROLE_TECNICO_MANTENIMIENTO".equals(role)) {
                        targetUrl = "/taller/pedidos";
                        break;
                    }
                }
                response.sendRedirect(request.getContextPath() + targetUrl);
            }
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Recursos estáticos y rutas públicas de autenticación/recuperación (CUS-01)
                .requestMatchers(
                    "/login",
                    "/recuperar-password",
                    "/recuperar-password/**",
                    "/css/**",
                    "/js/**",
                    "/img/**",
                    "/error"
                ).permitAll()
                // Separación estricta de vistas y endpoints por rol
                .requestMatchers("/taller/**").hasRole("TECNICO_MANTENIMIENTO")
                .requestMatchers(
                    "/almacen/bandeja",
                    "/almacen/recepcion",
                    "/almacen/recepcion/**",
                    "/almacen/pedidos/*/despachar",
                    "/almacen/pedidos/*/derivar-compras",
                    "/almacen/pedidos/*/confirmar-entrega",
                    "/almacen/herramientas/devolver",
                    "/api/almacen/insumo/**"
                ).hasRole("JEFE_ALMACEN")
                .requestMatchers(
                    "/dashboard",
                    "/dashboard/**",
                    "/almacen/proveedores/**",
                    "/almacen/kardex/**",
                    "/almacen/herramientas/notificar-devolucion",
                    "/almacen/pedidos/*/servicio-terminado",
                    "/almacen/pedidos/*/vale",
                    "/almacen/pedidos/*/vale/pdf",
                    "/compras/**",
                    "/api/almacen/proveedor/alta-rapida",
                    "/api/almacen/insumo-proveedor"
                ).hasAnyRole("JEFE_ALMACEN", "ADMINISTRADOR")
                .requestMatchers("/admin/**").hasRole("ADMINISTRADOR")
                .requestMatchers("/catalogo/**", "/api/inventario/**", "/api/notificaciones/**", "/ws-fluitronic/**")
                    .hasAnyRole("TECNICO_MANTENIMIENTO", "JEFE_ALMACEN", "ADMINISTRADOR")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .usernameParameter("correo")
                .passwordParameter("password")
                .successHandler(rolRedirectSuccessHandler())
                .failureUrl("/login?error=true")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )
            .sessionManagement(session -> session
                .invalidSessionUrl("/login?expired=true")
                .maximumSessions(2)
                .expiredUrl("/login?expired=true")
            )
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/acceso-denegado")
            );

        return http.build();
    }
}
