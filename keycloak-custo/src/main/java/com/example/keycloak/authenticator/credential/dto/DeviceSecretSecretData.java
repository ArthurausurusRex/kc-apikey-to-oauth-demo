package com.example.keycloak.authenticator.credential.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class DeviceSecretSecretData {
    

    private final String deviceSecret; //Should be a hash in real life (DO NOT MESS THIS UP)

    @JsonCreator
    public DeviceSecretSecretData(@JsonProperty("deviceSecret") String deviceSecret) {
        this.deviceSecret = deviceSecret;
    }

    public String getDeviceSecret() {
        return deviceSecret;
    }

}