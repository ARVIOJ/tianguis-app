package com.arvioj.myapp.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.ses.SesClient;

import java.net.URI;

/**
 * Todos los clientes de AWS apuntan al endpoint de floci
 * (app.aws.endpoint, por defecto http://localhost:4566) en vez de a AWS
 * real. Las credenciales son dummy porque floci no las valida -- para
 * pasar a produccion, solo se quita endpointOverride y se ponen
 * credenciales reales (o un rol de IAM); el resto del codigo no cambia.
 */
@Configuration
public class AwsConfig {

    @Value("${app.aws.endpoint}")
    private String endpoint;

    @Value("${app.aws.public-endpoint}")
    private String publicEndpoint;

    @Value("${app.aws.region}")
    private String region;

    @Value("${app.aws.access-key}")
    private String accessKey;

    @Value("${app.aws.secret-key}")
    private String secretKey;

    private StaticCredentialsProvider credentials() {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey));
    }

    @Bean
    public SesClient sesClient() {
        return SesClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(credentials())
                .build();
    }

    @Bean
    public S3Client s3Client() {
        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(credentials())
                // path-style para que funcione contra floci sin DNS wildcard
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean
    public S3Presigner s3Presigner() {
        // Usa el endpoint PUBLICO (localhost) porque las URLs firmadas las
        // consume el navegador directamente, fuera de la red de Docker --
        // "floci" como hostname solo lo resuelven los contenedores entre si.
        return S3Presigner.builder()
                .endpointOverride(URI.create(publicEndpoint))
                .region(Region.of(region))
                .credentialsProvider(credentials())
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }
}
