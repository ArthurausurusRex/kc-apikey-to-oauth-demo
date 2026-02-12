package com.example.keycloak.authenticator.credential.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class DeviceSecretCredentialData {
    

    private final String deviceId;
    private final String deviceName;

    @JsonCreator
    public DeviceSecretCredentialData(@JsonProperty("deviceName") String deviceName, @JsonProperty("deviceId") String deviceId) {
        this.deviceName = deviceName;
        this.deviceId  = deviceId;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public String getDeviceId() {
        return deviceId;
    }
}