package com.victor.demo.controller;

import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.InputStream;
import java.time.Duration;

@RestController
public class MediaController {

    private final MinioClient minioClient;
    private final String bucket;

    public MediaController(MinioClient minioClient,
                           @Value("${minio.bucket-products}") String bucket) {
        this.minioClient = minioClient;
        this.bucket = bucket;
    }

    @GetMapping("/media/**")
    public ResponseEntity<InputStreamResource> get(HttpServletRequest request) {
        String path = request.getRequestURI().substring("/media/".length());
        int slash = path.indexOf('/');
        if (slash < 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        String requestedBucket = path.substring(0, slash);
        String object = path.substring(slash + 1);
        if (!bucket.equals(requestedBucket) || object.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        try {
            StatObjectResponse stat = minioClient.statObject(
                    StatObjectArgs.builder().bucket(bucket).object(object).build());
            InputStream stream = minioClient.getObject(
                    GetObjectArgs.builder().bucket(bucket).object(object).build());

            String contentType = stat.contentType() == null
                    ? MediaType.APPLICATION_OCTET_STREAM_VALUE
                    : stat.contentType();

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .contentLength(stat.size())
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                    .body(new InputStreamResource(stream));
        } catch (ErrorResponseException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo leer la imagen", e);
        }
    }
}
