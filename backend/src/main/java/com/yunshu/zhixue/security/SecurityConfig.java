package com.yunshu.zhixue.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 双端独立安全过滤器链：
 * <ul>
 *   <li>{@code /api/portal/**} → 学员端 JWT（aud=portal）</li>
 *   <li>{@code /api/admin/**} → 管理端 JWT（aud=admin）</li>
 *   <li>OpenAPI / 健康检查 / error → 公开</li>
 * </ul>
 *
 * <p>同域分区部署（D20），不配置 CORS；无状态会话，禁用表单登录与 CSRF。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public RestAuthenticationEntryPoint restAuthenticationEntryPoint(SecurityErrorWriter writer) {
        return new RestAuthenticationEntryPoint(writer);
    }

    @Bean
    public RestAccessDeniedHandler restAccessDeniedHandler(SecurityErrorWriter writer) {
        return new RestAccessDeniedHandler(writer);
    }

    @Bean
    @Order(1)
    public SecurityFilterChain portalSecurityFilterChain(
            HttpSecurity http,
            JwtTokenProvider tokenProvider,
            TokenBlacklistService blacklistService,
            ObjectProvider<LoginUserLoader> userLoaderProvider,
            SecurityErrorWriter errorWriter,
            RestAuthenticationEntryPoint entryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {

        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(
                TokenAudience.PORTAL, tokenProvider, blacklistService, userLoaderProvider, errorWriter);

        http.securityMatcher("/api/portal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 认证接口与公开浏览接口放行（P-A* 全部公开、P-B01~B04 公开浏览、P-S01 公开，D4-23）
                        .requestMatchers("/api/portal/v1/auth/**").permitAll()
                        .requestMatchers(org.springframework.http.HttpMethod.GET,
                                "/api/portal/v1/subjects/**",
                                "/api/portal/v1/questions/**",
                                "/api/portal/v1/settings").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain adminSecurityFilterChain(
            HttpSecurity http,
            JwtTokenProvider tokenProvider,
            TokenBlacklistService blacklistService,
            ObjectProvider<LoginUserLoader> userLoaderProvider,
            SecurityErrorWriter errorWriter,
            RestAuthenticationEntryPoint entryPoint,
            RestAccessDeniedHandler accessDeniedHandler) throws Exception {

        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(
                TokenAudience.ADMIN, tokenProvider, blacklistService, userLoaderProvider, errorWriter);

        http.securityMatcher("/api/admin/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 登录与刷新令牌公开；profile / logout 需要有效 accessToken
                        .requestMatchers(HttpMethod.POST,
                                "/api/admin/v1/auth/login",
                                "/api/admin/v1/auth/refresh").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    @Order(3)
    public SecurityFilterChain publicSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(
                        "/actuator/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/error")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
