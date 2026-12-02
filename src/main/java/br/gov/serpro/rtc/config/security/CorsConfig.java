package br.gov.serpro.rtc.config.security;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configura o CORS a partir da variável de ambiente {@code CORS_ORIGENS}
 * (origens separadas por vírgula, ex.: {@code https://meu-app.vercel.app}).
 * Sem a variável nenhuma origem é liberada, o que mantém o comportamento
 * anterior (chamadas de navegador de outras origens continuam bloqueadas).
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${application.cors.origens:}") String origens) {

        List<String> origensPermitidas = Arrays.stream(origens.split(","))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList();

        CorsConfiguration configuracao = new CorsConfiguration();
        configuracao.setAllowedOrigins(origensPermitidas);
        configuracao.setAllowedMethods(List.of("GET", "POST", "OPTIONS"));
        configuracao.setAllowedHeaders(List.of("Content-Type", "Accept"));
        configuracao.setExposedHeaders(List.of("x-warning-dados-simulados", "X-CALC-APP-VERSION", "X-CALC-DB-VERSION"));
        configuracao.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", configuracao);
        return fonte;
    }
}
