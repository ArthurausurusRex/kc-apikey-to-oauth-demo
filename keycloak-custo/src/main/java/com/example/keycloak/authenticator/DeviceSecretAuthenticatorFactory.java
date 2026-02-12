package com.example.keycloak.authenticator;

import java.util.Collections;
import java.util.List;

import org.keycloak.Config.Scope;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;

/**
 * Factory for the Device Secret Authenticator used in Direct Grant flows.
 * Validates a submitted deviceId + deviceSecret pair against stored credentials for the resolved user.
 */
public class DeviceSecretAuthenticatorFactory implements AuthenticatorFactory {
    public static final String PROVIDER_ID = "device-secret-authenticator";
    private static final DeviceSecretAuthenticator SINGLETON = new DeviceSecretAuthenticator();

    @Override
    public DeviceSecretAuthenticator create(KeycloakSession session) {
        return SINGLETON;
    }

    @Override
    public void init(Scope config) {
        // no-op: no configurable global settings
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // no-op
    }

    @Override
    public void close() {
        // no-op
    }

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public String getHelpText() {
        return "Authenticates a user by validating a deviceId + deviceSecret credential pair (e.g. unlocked via biometrics).";
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        // Currently no per-execution configuration needed
        return Collections.emptyList();
    }

    @Override
    public String getDisplayType() {
        return "Device Secret Authenticator";
    }

    @Override
    public String getReferenceCategory() {
        // Category used for grouping credentials / executions
        return "device-secret";
    }

    @Override
    public boolean isConfigurable() {
        // No admin UI config beyond enabling/disabling requirement
        return false;
    }

    @Override
    public Requirement[] getRequirementChoices() {
        // Typical choices for non-optional authenticator in Direct Grant
        return new Requirement[] { Requirement.REQUIRED, Requirement.ALTERNATIVE, Requirement.DISABLED };
    }

    @Override
    public boolean isUserSetupAllowed() {
        // Users don't self-configure this; credentials are managed via API/admin
        return false;
    }
}
