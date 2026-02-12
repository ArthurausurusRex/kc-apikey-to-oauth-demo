package com.example.keycloak.authenticator;

import org.keycloak.authentication.AuthenticationFlowContext;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.CredentialValidator;
import org.keycloak.events.Errors;
import org.keycloak.credential.CredentialProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.representations.idm.OAuth2ErrorRepresentation;


import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;

public class DeviceSecretAuthenticator implements Authenticator, CredentialValidator<DeviceSecretCredentialProvider> {
    
    public Response errorResponse(int status, String error, String errorDescription) {
        OAuth2ErrorRepresentation errorRep = new OAuth2ErrorRepresentation(error, errorDescription);
        return Response.status(status).entity(errorRep).type(MediaType.APPLICATION_JSON_TYPE).build();
    }

    @Override
    public void close() {

    }

    @Override
    public DeviceSecretCredentialProvider getCredentialProvider(KeycloakSession session) {
        return (DeviceSecretCredentialProvider) session.getProvider(CredentialProvider.class, DeviceSecretCredentialProviderFactory.PROVIDER_ID);
    }

    @Override
    public void authenticate(AuthenticationFlowContext context) {
        MultivaluedMap<String, String> inputData = context.getHttpRequest().getDecodedFormParameters();
        String deviceId = inputData.getFirst("deviceId");
        String deviceSecret = inputData.getFirst("deviceSecret");

        if (deviceId == null || deviceSecret == null) {
            if (context.getUser() != null) {
                context.getEvent().user(context.getUser());
            } 
            context.getEvent().error(Errors.INVALID_USER_CREDENTIALS);
            Response challengeResponse = errorResponse(Response.Status.UNAUTHORIZED.getStatusCode(), "invalid_grant", "Invalid user credentials");
            context.failure(AuthenticationFlowError.INVALID_USER, challengeResponse);
            return;
        }
        DeviceSecretCredentialProvider provider = getCredentialProvider(context.getSession());
        boolean valid = provider.isValidDeviceSecret(context.getRealm(), context.getUser(), deviceId, deviceSecret);
        if (!valid) {
            context.getEvent().user(context.getUser());
            context.getEvent().error(Errors.INVALID_USER_CREDENTIALS);
            Response challengeResponse = errorResponse(Response.Status.UNAUTHORIZED.getStatusCode(), "invalid_grant", "Invalid user credentials");
            context.failure(AuthenticationFlowError.INVALID_USER, challengeResponse);
            return;
        }

        context.success();
    }

    @Override
    public void action(AuthenticationFlowContext context) {
       
    }

    @Override
    public boolean requiresUser() {
        return true;
    }

    @Override
    public boolean configuredFor(KeycloakSession session, RealmModel realm, UserModel user) {
        DeviceSecretCredentialProvider provider = getCredentialProvider(session);
        return provider != null && provider.isConfiguredFor(realm, user, provider.getType());
    }

    @Override
    public void setRequiredActions(KeycloakSession session, RealmModel realm, UserModel user) {
        throw new UnsupportedOperationException("Unimplemented method 'setRequiredActions'");
    }
    
}
