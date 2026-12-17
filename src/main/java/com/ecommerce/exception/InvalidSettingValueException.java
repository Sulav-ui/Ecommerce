package com.ecommerce.exception;

import com.ecommerce.enums.SettingKey;

public class InvalidSettingValueException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidSettingValueException(String message) {

        super(message);
    }

    public InvalidSettingValueException(
            SettingKey settingKey,
            String reason
    ) {

        super(
                "Invalid value for setting "
                        + settingKey
                        + ": "
                        + reason
        );
    }

    public InvalidSettingValueException(
            String message,
            Throwable cause
    ) {

        super(message, cause);
    }
}