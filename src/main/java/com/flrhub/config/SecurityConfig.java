package com.flrhub.config;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/api/health", "/b2b", "/b2b/login", "/b2b/register", "/css/**", "/images/**").permitAll()
                .requestMatchers("/b2b/dashboard").authenticated()
                .anyRequest().permitAll()
            )
            .formLogin(form -> form
                .loginPage("/b2b/login")
                .loginProcessingUrl("/b2b/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .defaultSuccessUrl("/b2b/dashboard", true)
                .failureUrl("/b2b/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/b2b/logout")
                .logoutSuccessUrl("/b2b/login?logout")
                .permitAll()
            )
            .build();
    }

    @Bean
    public UserDetailsService userDetailsService(JdbcTemplate jdbcTemplate) {
        return email -> jdbcTemplate.query(
            """
            SELECT email, password, type, status
            FROM users
            WHERE email = ?
            """,
            rs -> {
                if (!rs.next()) {
                    throw new UsernameNotFoundException("User not found");
                }

                String type = rs.getString("type");
                String status = rs.getString("status");

                if (!List.of("Admin", "Builder", "Installer").contains(type)) {
                    throw new DisabledException("B2B access only");
                }

                if (!"Activated".equals(status)) {
                    throw new DisabledException("Account is not activated");
                }

                return User.withUsername(rs.getString("email"))
                    .password(rs.getString("password"))
                    .authorities(new SimpleGrantedAuthority("ROLE_" + type.toUpperCase()))
                    .build();
            },
            email
        );
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
