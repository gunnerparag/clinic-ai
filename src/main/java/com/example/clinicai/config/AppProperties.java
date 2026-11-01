package com.example.clinicai.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Clinic clinic, Safety safety, Knowledge knowledge) {
    public record Clinic(String timezone, int bookingHorizonDays, int maxActiveBookings,
                         int proposalTtlMinutes, int cancellationWindowHours, String demoPassword) {}
    public record Safety(int maxMessageLength, int rateLimitPerMinute, int chatRetentionHours) {}
    public record Knowledge(String uploadDir, int maxUrlBytes, List<String> allowedHosts) {}
}
