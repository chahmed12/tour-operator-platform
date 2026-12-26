package com.demo.booking.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Authentification Basic des clients. Chaque client n'accede qu'a ses reservations.
 * Les secrets proviennent de variables d'environnement (valeurs de dev uniquement).
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.authenticationEntryPoint(new ProblemDetailAuthEntryPoint()));
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder encoder,
                                                 org.springframework.core.env.Environment env) {
        String clientPassword = env.getProperty("APP_CLIENT_PASSWORD", "client-dev");
        UserDetails client = User.withUsername("client-1")
                .password(encoder.encode(clientPassword))
                .roles("CLIENT")
                .build();
        UserDetails client2 = User.withUsername("client-2")
                .password(encoder.encode(env.getProperty("APP_CLIENT2_PASSWORD", "client2-dev")))
                .roles("CLIENT")
                .build();
        return new InMemoryUserDetailsManager(client, client2);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
