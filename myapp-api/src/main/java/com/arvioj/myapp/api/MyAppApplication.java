package com.arvioj.myapp.api;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto de entrada. @EntityScan apunta al paquete de entidades, que vive en
 * el jar myapp-domain y no en este modulo. Sin eso Hibernate no las
 * encuentra: por omision solo busca bajo el paquete de la aplicacion.
 */
@OpenAPIDefinition(info = @Info(
        title = "Vestidor API",
        version = "v1",
        description = "Clóset digital: prendas, looks y trueques en el tianguis."
))
@EnableScheduling
@EntityScan("com.arvioj.myapp.domain.entity")
@EnableJpaRepositories(basePackages = {
        "com.arvioj.myapp.api.repository",
        "com.arvioj.myapp.domain.repository"
})
@SpringBootApplication
public class MyAppApplication {
    public static void main(String[] args) {
        SpringApplication.run(MyAppApplication.class, args);
    }
}
