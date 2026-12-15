package com.kaucjuszGo.domain;

import java.util.Locale;

public enum DetectedImageFormat {
        JPEG(".jpg"),
        PNG(".png");

        public final String extension;

        DetectedImageFormat(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }

        public boolean matchesImageIoFormat(String imageIoFormatName) {
            if (imageIoFormatName == null) {
                return false;
            }
            String normalized = imageIoFormatName.trim().toLowerCase(Locale.ROOT);
            return switch (this) {
                case JPEG -> "jpeg".equals(normalized) || "jpg".equals(normalized);
                case PNG -> "png".equals(normalized);
            };
        }
    }