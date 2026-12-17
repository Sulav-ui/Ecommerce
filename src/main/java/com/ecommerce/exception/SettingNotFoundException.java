package com.ecommerce.exception;

import com.ecommerce.enums.SettingKey;

public class SettingNotFoundException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SettingNotFoundException(String message) {

        super(message);
    }

    public SettingNotFoundException(SettingKey settingKey) {

        super("Application setting not found: " + settingKey);
    }

    public SettingNotFoundException(
            String message,
            Throwable cause
    ) {

        super(message, cause);
    }
}