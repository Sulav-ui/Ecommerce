package com.ecommerce.service;

import java.awt.image.BufferedImage;

import java.io.IOException;
import java.io.InputStream;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;

import java.util.Iterator;
import java.util.Locale;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;

import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.config.ImageStorageProperties;
import com.ecommerce.dto.StoredImageResponse;


@Service
public class LocalImageStorageService
        implements ImageStorageService {


    private static final Logger log =
            LoggerFactory.getLogger(
                    LocalImageStorageService.class
            );


    private final ImageStorageProperties properties;

    private final Path storageDirectory;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public LocalImageStorageService(
            ImageStorageProperties properties
    ) {

        this.properties = properties;

        try {

            Path directory = Path.of(
                    properties.getUploadDirectory()
            ).toAbsolutePath().normalize();

            Files.createDirectories(directory);

            this.storageDirectory =
                    directory.toRealPath();

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Could not initialize image storage",
                    ex
            );
        }
    }


    // ==========================================
    // 2. STORE IMAGE
    // ==========================================

    @Override
    public StoredImageResponse store(
            MultipartFile file
    ) {

        validateFile(file);

        ValidatedImage validatedImage =
                validateImageContent(file);

        String storageKey =
                UUID.randomUUID().toString()

                        + "."

                        + validatedImage.extension();

        Path destination =
                resolveStoragePath(storageKey);

        try {

            Files.createFile(destination);

            boolean written = ImageIO.write(

                    validatedImage.image(),

                    validatedImage.format(),

                    destination.toFile()
            );

            if (!written) {

                throw new IOException(
                        "Image encoder unavailable"
                );
            }

            long storedSize =
                    Files.size(destination);

            if (storedSize
                    > properties.getMaxFileSize()) {

                throw new ResponseStatusException(

                        HttpStatus.PAYLOAD_TOO_LARGE,

                        "Processed image exceeds "
                                + "the maximum file size"
                );
            }

            return new StoredImageResponse(

                    storageKey,

                    buildImageUrl(storageKey),

                    sanitizeOriginalFilename(
                            file.getOriginalFilename()
                    ),

                    validatedImage.contentType(),

                    storedSize,

                    validatedImage.image().getWidth(),

                    validatedImage.image().getHeight()
            );

        } catch (ResponseStatusException ex) {

            deleteQuietly(destination);

            throw ex;

        } catch (IOException ex) {

            deleteQuietly(destination);

            log.error(
                    "Failed to store product image",
                    ex
            );

            throw new ResponseStatusException(

                    HttpStatus.INTERNAL_SERVER_ERROR,

                    "Unable to store uploaded image"
            );
        }
    }


    // ==========================================
    // 3. LOAD IMAGE
    // ==========================================

    @Override
    public Resource load(
            String storageKey
    ) {

        Path filePath =
                resolveStoragePath(storageKey);

        if (!Files.isRegularFile(
                filePath,
                LinkOption.NOFOLLOW_LINKS
        )) {

            throw new ResponseStatusException(

                    HttpStatus.NOT_FOUND,

                    "Image file not found"
            );
        }

        try {

            Resource resource =
                    new UrlResource(
                            filePath.toUri()
                    );

            if (!resource.isReadable()) {

                throw new ResponseStatusException(

                        HttpStatus.NOT_FOUND,

                        "Image file not found"
                );
            }

            return resource;

        } catch (IOException ex) {

            throw new ResponseStatusException(

                    HttpStatus.INTERNAL_SERVER_ERROR,

                    "Unable to retrieve image"
            );
        }
    }


    // ==========================================
    // 4. DELETE IMAGE
    // ==========================================

    @Override
    public void delete(
            String storageKey
    ) {

        Path filePath =
                resolveStoragePath(storageKey);

        try {

            Files.deleteIfExists(filePath);

        } catch (IOException ex) {

            log.error(
                    "Failed to delete stored image",
                    ex
            );

            throw new ResponseStatusException(

                    HttpStatus.INTERNAL_SERVER_ERROR,

                    "Unable to delete image"
            );
        }
    }


    // ==========================================
    // 5. CHECK IMAGE EXISTENCE
    // ==========================================

    @Override
    public boolean exists(
            String storageKey
    ) {

        Path filePath =
                resolveStoragePath(storageKey);

        return Files.isRegularFile(

                filePath,

                LinkOption.NOFOLLOW_LINKS
        );
    }


    // ==========================================
    // 6. VALIDATE UPLOADED FILE
    // ==========================================

    private void validateFile(
            MultipartFile file
    ) {

        if (file == null || file.isEmpty()) {

            throw new IllegalArgumentException(
                    "Image file is required"
            );
        }

        if (file.getSize()
                > properties.getMaxFileSize()) {

            throw new ResponseStatusException(

                    HttpStatus.PAYLOAD_TOO_LARGE,

                    "Image file must not exceed 5 MB"
            );
        }
    }


    // ==========================================
    // 7. VALIDATE ACTUAL IMAGE CONTENT
    // ==========================================

    private ValidatedImage validateImageContent(
            MultipartFile file
    ) {

        try (

                InputStream inputStream =
                        file.getInputStream();

                ImageInputStream imageInputStream =
                        ImageIO.createImageInputStream(
                                inputStream
                        )
        ) {

            if (imageInputStream == null) {

                throw invalidImage();
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(
                            imageInputStream
                    );

            if (!readers.hasNext()) {

                throw invalidImage();
            }

            ImageReader reader =
                    readers.next();

            try {

                reader.setInput(
                        imageInputStream,
                        true,
                        true
                );

                String format =
                        reader.getFormatName()

                                .toLowerCase(Locale.ROOT);

                String extension;

                String contentType;

                String outputFormat;

                switch (format) {

                    case "jpeg", "jpg" -> {

                        extension = "jpg";

                        contentType = "image/jpeg";

                        outputFormat = "jpeg";
                    }

                    case "png" -> {

                        extension = "png";

                        contentType = "image/png";

                        outputFormat = "png";
                    }

                    default ->
                            throw new ResponseStatusException(

                                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,

                                    "Only JPEG and PNG images "
                                            + "are supported"
                            );
                }

                int width = reader.getWidth(0);

                int height = reader.getHeight(0);

                validateDimensions(
                        width,
                        height
                );

                BufferedImage image =
                        reader.read(0);

                if (image == null) {

                    throw invalidImage();
                }

                validateDimensions(

                        image.getWidth(),

                        image.getHeight()
                );

                return new ValidatedImage(

                        image,

                        outputFormat,

                        extension,

                        contentType
                );

            } finally {

                reader.dispose();
            }

        } catch (IOException ex) {

            throw invalidImage();
        }
    }


    // ==========================================
    // 8. VALIDATE IMAGE DIMENSIONS
    // ==========================================

    private void validateDimensions(

            int width,

            int height
    ) {

        if (width <= 0 || height <= 0) {

            throw invalidImage();
        }

        if (width > properties.getMaxWidth()

                || height > properties.getMaxHeight()) {

            throw new IllegalArgumentException(

                    "Image dimensions must not exceed "

                            + properties.getMaxWidth()

                            + " x "

                            + properties.getMaxHeight()
            );
        }
    }


    // ==========================================
    // 9. RESOLVE SECURE STORAGE PATH
    // ==========================================

    private Path resolveStoragePath(
            String storageKey
    ) {

        if (storageKey == null

                || !storageKey.matches(
                        "^[a-f0-9]{8}-"
                        + "[a-f0-9]{4}-"
                        + "[a-f0-9]{4}-"
                        + "[a-f0-9]{4}-"
                        + "[a-f0-9]{12}"
                        + "\\.(jpg|png)$"
                )) {

            throw new IllegalArgumentException(
                    "Invalid image storage key"
            );
        }

        Path resolvedPath =
                storageDirectory

                        .resolve(storageKey)

                        .normalize();

        if (!resolvedPath.startsWith(
                storageDirectory
        )) {

            throw new IllegalArgumentException(
                    "Invalid image storage path"
            );
        }

        return resolvedPath;
    }


    // ==========================================
    // 10. BUILD PUBLIC IMAGE URL
    // ==========================================

    private String buildImageUrl(
            String storageKey
    ) {

        String basePath =
                properties.getPublicBasePath();

        if (basePath.endsWith("/")) {

            return basePath + storageKey;
        }

        return basePath + "/" + storageKey;
    }


    // ==========================================
    // 11. SANITIZE ORIGINAL FILENAME
    // ==========================================

    private String sanitizeOriginalFilename(
            String filename
    ) {

        if (filename == null
                || filename.isBlank()) {

            return "image";
        }

        String normalized =
                filename.replace('\\', '/');

        int separator =
                normalized.lastIndexOf('/');

        if (separator >= 0) {

            normalized =
                    normalized.substring(
                            separator + 1
                    );
        }

        normalized = normalized.replaceAll(

                "[^a-zA-Z0-9._-]",

                "_"
        );

        if (normalized.isBlank()) {

            return "image";
        }

        if (normalized.length() > 255) {

            normalized =
                    normalized.substring(0, 255);
        }

        return normalized;
    }


    // ==========================================
    // 12. CLEAN UP FAILED UPLOAD
    // ==========================================

    private void deleteQuietly(
            Path path
    ) {

        try {

            Files.deleteIfExists(path);

        } catch (IOException ex) {

            log.warn(
                    "Failed to clean up image file: {}",
                    path.getFileName(),
                    ex
            );
        }
    }


    // ==========================================
    // 13. INVALID IMAGE EXCEPTION
    // ==========================================

    private ResponseStatusException invalidImage() {

        return new ResponseStatusException(

                HttpStatus.UNSUPPORTED_MEDIA_TYPE,

                "Uploaded file is not a valid "
                        + "supported image"
        );
    }


    // ==========================================
    // 14. INTERNAL VALIDATED IMAGE RECORD
    // ==========================================

    private record ValidatedImage(

            BufferedImage image,

            String format,

            String extension,

            String contentType

    ) {
    }

}