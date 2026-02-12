package com.example.keycloak.authenticator;

import org.keycloak.credential.CredentialProviderFactory;
import org.keycloak.models.KeycloakSession;

public class DeviceSecretCredentialProviderFactory implements CredentialProviderFactory<DeviceSecretCredentialProvider> {

    public static final String PROVIDER_ID="device-secret";

    @Override
    public DeviceSecretCredentialProvider create(KeycloakSession session) {
        return new DeviceSecretCredentialProvider(session);
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }
    
}
