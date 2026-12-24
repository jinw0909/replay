package com.replay.domain.player.service;

import com.replay.global.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

@Component
public class ProfileImageProcessor {

    private static final long MAX_FILE_SIZE = 512 * 1024;

    private static final int MAX_DIMENSION = 512;

    public byte[] process(MultipartFile file) {

        if (file.isEmpty()
                || file.getSize() > MAX_FILE_SIZE) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.profile.invalidImageSize"
            );
        }

        try (
                ImageInputStream input =
                        ImageIO.createImageInputStream(
                                new ByteArrayInputStream(file.getBytes())
                        )
        ) {

            if (input == null) {
                throw invalidImage();
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReaders(input);

            if (!readers.hasNext()) {
                throw invalidImage();
            }

            ImageReader reader = readers.next();

            try {

                if (!reader.getFormatName()
                        .equalsIgnoreCase("JPEG")) {

                    throw invalidImage();
                }

                reader.setInput(input, true, true);

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);

                if (width <= 0
                        || height <= 0
                        || width > MAX_DIMENSION
                        || height > MAX_DIMENSION) {

                    throw invalidImage();
                }

                BufferedImage image = reader.read(0);

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream();

                if (!ImageIO.write(image, "jpg", output)) {
                    throw invalidImage();
                }

                return output.toByteArray();

            } finally {

                reader.dispose();
            }

        } catch (IOException e) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.profile.invalidImage",
                    e
            );
        }
    }

    private ApiException invalidImage() {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "error.profile.invalidImage"
        );
    }
}