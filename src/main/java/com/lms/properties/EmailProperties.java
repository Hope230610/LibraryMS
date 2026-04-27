package com.lms.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "lms.email")
@Data
public class EmailProperties {
    private String verificationUrl;
    private String resetPasswordUrl;
}