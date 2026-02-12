package com.example.keycloak.authenticator;

import org.jboss.logging.Logger;
import org.keycloak.common.util.Time;
import org.keycloak.credential.CredentialInput;
import org.keycloak.credential.CredentialInputValidator;
import org.keycloak.credential.CredentialModel;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.credential.CredentialTypeMetadata;
import org.keycloak.credential.CredentialTypeMetadataContext;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserCredentialModel;
import org.keycloak.models.UserModel;

import com.example.keycloak.authenticator.credential.DeviceSecretCredentialModel;
import com.example.keycloak.authenticator.credential.dto.DeviceSecretCredentialData;

public class DeviceSecretCredentialProvider implements CredentialProvider<DeviceSecretCredentialModel>, CredentialInputValidator {
    private static final Logger logger = Logger.getLogger(DeviceSecretCredentialProvider.class);

    protected KeycloakSession session;

    public DeviceSecretCredentialProvider(KeycloakSession session) {
        this.session = session;
    }
    
    
    @Override
    public String getType() {
        return DeviceSecretCredentialModel.TYPE;
    }

    @Override
    public boolean supportsCredentialType(String credentialType) {
        return getType().equals(credentialType);
    }


    @Override
    public boolean isConfiguredFor(RealmModel realm, UserModel user, String credentialType) {
        if (!supportsCredentialType(credentialType)) return false;
        return user.credentialManager().getStoredCredentialsByTypeStream(credentialType).findAny().isPresent();
    }

    // Validate device secret using CredentialInput 
    @Override
    public boolean isValid(RealmModel realm, UserModel user, CredentialInput input) {
        if (!(input instanceof UserCredentialModel)) {
            logger.debug("Expected instance of UserCredentialModel for CredentialInput");
            return false;
        }
        if (!input.getType().equals(getType())) {
            return false;
        }
        String challengeResponse = input.getChallengeResponse();
        if (challengeResponse == null) {
            return false;
        }
        // If a specific credentialId is provided, validate only that credential. This is the
        // recommended path when a user can have multiple device secrets (one per device).
        String credentialId = input.getCredentialId();
        if (credentialId != null) {
            CredentialModel credentialModel = user.credentialManager().getStoredCredentialById(credentialId);
            if (credentialModel == null || !getType().equals(credentialModel.getType())) {
                return false;
            }
            DeviceSecretCredentialModel cm = getCredentialFromModel(credentialModel);
            return cm.getDeviceSecretSecretData().getDeviceSecret().equals(challengeResponse);
        }

        // No credentialId provided. We cannot disambiguate across multiple device credentials safely.
        // Prefer calling isValidDeviceSecret(realm, user, deviceId, deviceSecret) from the authenticator.
        logger.debug("No credentialId provided for device secret validation; returning false to avoid ambiguous match.");
        return false;
    }

     /**
     * Validate device secret against a stored credential matching the provided deviceId.
     */
    public boolean isValidDeviceSecret(RealmModel realm, UserModel user, String deviceId, String deviceSecret) {
        return user.credentialManager()
            .getStoredCredentialsByTypeStream(getType())
            .map(this::getCredentialFromModel)
            .filter(cm -> {
                DeviceSecretCredentialData data = cm.getDeviceSecretCredentialData();
                return data != null && data.getDeviceId() != null && data.getDeviceId().equals(deviceId);
            })
            .anyMatch(cm -> cm.getDeviceSecretSecretData().getDeviceSecret().equals(deviceSecret));
    }

    @Override
    public CredentialModel createCredential(RealmModel realm, UserModel user,
            DeviceSecretCredentialModel credentialModel) {
        if (credentialModel.getCreatedDate()==null) {
            credentialModel.setCreatedDate(Time.currentTimeMillis());
        }
        return user.credentialManager().createStoredCredential(credentialModel);
    }


    @Override
    public boolean deleteCredential(RealmModel realm, UserModel user, String credentialId) {
        return user.credentialManager().removeStoredCredentialById(credentialId);
    }


    @Override
    public DeviceSecretCredentialModel getCredentialFromModel(CredentialModel model) {
        return DeviceSecretCredentialModel.createFromCredentialModel(model);
    }


    @Override
    public CredentialTypeMetadata getCredentialTypeMetadata(CredentialTypeMetadataContext metadataContext) {
         return CredentialTypeMetadata.builder()
                .type(getType())
                .category(CredentialTypeMetadata.Category.TWO_FACTOR)
                .displayName(DeviceSecretCredentialProviderFactory.PROVIDER_ID)
                .helpText("device-secret-text")
                .createAction(DeviceSecretAuthenticatorFactory.PROVIDER_ID)
                .removeable(false)
                .build(session);
    }

}