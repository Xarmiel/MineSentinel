package com.sentinelmine.config;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @NonNull
    private final AuthInterceptor authInterceptor;

    public WebMvcConfig(@NonNull AuthInterceptor authInterceptor) {
        this.authInterceptor = authInterceptor;
    }

    @Override
    public void addInterceptors(@NonNull InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/login",
                        "/logout",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/favicon.ico"
                );
    }

    // Actuator no pasa por los interceptores de MVC: este filtro aplica la misma regla
    // (/actuator/health público; info y metrics con sesión o X-API-Key).
    @Bean
    public FilterRegistrationBean<Filter> filtroActuator() {
        FilterRegistrationBean<Filter> registro = new FilterRegistrationBean<>((req, res, chain) -> {
            boolean permitido;
            try {
                permitido = authInterceptor.preHandle((HttpServletRequest) req, (HttpServletResponse) res, this);
            } catch (java.io.IOException e) {
                throw e;
            } catch (Exception e) {
                throw new jakarta.servlet.ServletException(e);
            }
            if (permitido) {
                chain.doFilter(req, res);
            }
        });
        registro.addUrlPatterns("/actuator/*");
        return registro;
    }
}
