package com.arvioj.myapp.api.service.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CORSConfiguration;
import software.amazon.awssdk.services.s3.model.CORSRule;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.PutBucketCorsRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.UUID;

/**
 * Sube y sirve fotos de items/looks via S3 con URLs firmadas: PUT firmado
 * para subir desde el cliente sin que el archivo pase por el backend, y GET
 * firmado para mostrarla despues sin abrir el bucket al publico.
 */
@Service
@RequiredArgsConstructor
public class ObjectStorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${app.aws.s3.bucket}")
    private String bucket;

    /** Crea el bucket al arrancar si no existe -- en floci esto es instantaneo y gratis. */
    @PostConstruct
    public void ensureBucketExists() {
        try {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        } catch (Exception ignored) {
            // ya existe, no pasa nada
        }

        // Sin esto, el navegador no puede subir directo al bucket con la
        // URL firmada: el preflight (OPTIONS) del PUT falla por CORS,
        // igual que pasaria contra un bucket real de S3 sin configurar.
        s3Client.putBucketCors(PutBucketCorsRequest.builder()
                .bucket(bucket)
                .corsConfiguration(CORSConfiguration.builder()
                        .corsRules(CORSRule.builder()
                                .allowedMethods("GET", "PUT", "HEAD")
                                .allowedOrigins("*")
                                .allowedHeaders("*")
                                .build())
                        .build())
                .build());
    }

    /** Genera una key unica y una URL firmada para que el cliente suba la foto directo a S3. */
    public UploadUrl createUploadUrl(String originalFilename) {
        String key = "items/" + UUID.randomUUID() + "-" + originalFilename;

        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(
                PutObjectPresignRequest.builder()
                        .signatureDuration(Duration.ofMinutes(10))
                        .putObjectRequest(putRequest)
                        .build());

        return new UploadUrl(key, presigned.url().toString());
    }

    public String getDownloadUrl(String key) {
        if (key == null) return null;

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofHours(1))
                .getObjectRequest(b -> b.bucket(bucket).key(key))
                .build();

        PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(presignRequest);
        return presigned.url().toString();
    }

    public record UploadUrl(String key, String uploadUrl) {}
}
