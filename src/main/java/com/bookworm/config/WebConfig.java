package com.bookworm.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** Abre a interface React (static/index.html, gerada por frontend/) na raiz da aplicação: /api/v1/. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }

    /**
     * Serve o contrato openapi.yaml (copiado do repositório pelo Maven para o classpath) ao Swagger UI.
     * Fica em um diretório próprio (contract/), então nenhum outro arquivo do classpath
     * (ex.: application.yml) é exposto.
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/openapi.yaml").addResourceLocations("classpath:/contract/");
    }
}
