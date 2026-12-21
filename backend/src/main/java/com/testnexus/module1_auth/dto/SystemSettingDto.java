package com.testnexus.module1_auth.dto;

import com.testnexus.module1_auth.entity.SystemSetting;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public class SystemSettingDto {

    public static class Response {
        private final Long id; private final String key; private final String value;
        private final String description; private final String type; private final LocalDateTime updatedAt;
        public Response(SystemSetting s) {
            this.id = s.getId(); this.key = s.getSettingKey(); this.value = s.getSettingValue();
            this.description = s.getDescription(); this.type = s.getSettingType(); this.updatedAt = s.getUpdatedAt();
        }
        public Long getId() { return id; } public String getKey() { return key; }
        public String getValue() { return value; } public String getDescription() { return description; }
        public String getType() { return type; } public LocalDateTime getUpdatedAt() { return updatedAt; }
    }

    public static class UpdateRequest {
        @NotNull private String value; private String description; private String settingType;
        public UpdateRequest() {}
        public String getValue() { return value; } public void setValue(String v) { this.value = v; }
        public String getDescription() { return description; } public void setDescription(String d) { this.description = d; }
        public String getSettingType() { return settingType; } public void setSettingType(String t) { this.settingType = t; }
    }
}
