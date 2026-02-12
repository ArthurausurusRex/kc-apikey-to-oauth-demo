package com.example.keycloak.admin;

import com.example.keycloak.authenticator.DeviceSecretCredentialProvider;
import com.example.keycloak.authenticator.DeviceSecretCredentialProviderFactory;
import org.keycloak.credential.CredentialProvider;
import com.example.keycloak.authenticator.credential.DeviceSecretCredentialModel;
import com.example.keycloak.authenticator.credential.dto.DeviceSecretCredentialData;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.ClientModel;
import org.keycloak.models.RoleModel;
import org.keycloak.services.managers.AppAuthManager;
import org.keycloak.services.managers.AuthenticationManager;
import org.keycloak.services.resource.RealmResourceProvider;

@Path("")
public class DeviceSecretRealmResourceProvider implements RealmResourceProvider {

    private final KeycloakSession session;

    public DeviceSecretRealmResourceProvider(KeycloakSession session) {
        this.session = session;
    }

    @Override
    public Object getResource() {
        return this;
    }

    @Override
    public void close() { /* no-op */ }



    // DTO for enroll request when user is provided in the URL
    public static class EnrollDeviceRequest {
        public String deviceId;
        public String deviceName;
        public String deviceSecret;
    }

    @POST
    @Path("users/{userId}/enroll")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response enrollDeviceForUser(@PathParam("userId") String userId, EnrollDeviceRequest req, @Context KeycloakSession ignored) {
        // Authenticate caller using Bearer token
        Response authz = authenticateAndAuthorize();
        if (authz != null) return authz;

        if (isBlank(userId) || req == null || isBlank(req.deviceId) || isBlank(req.deviceSecret)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("userId (path), deviceId and deviceSecret are required").build();
        }
        RealmModel realm = session.getContext().getRealm();
        UserModel user = resolveUser(realm, userId, null);
        if (user == null) {
            return Response.status(Response.Status.NOT_FOUND).entity("User not found").build();
        }
        return createCredentialForUser(realm, user, req.deviceId, req.deviceName, req.deviceSecret);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private Response authenticateAndAuthorize() {
        AuthenticationManager.AuthResult auth = new AppAuthManager.BearerTokenAuthenticator(session).authenticate();
        if (auth == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .header("WWW-Authenticate", "Bearer realm=\"" + session.getContext().getRealm().getName() + "\"")
                    .entity("Bearer token required")
                    .build();
        }

        // Authorize: require realm-management client role 'manage-users' or 'realm-admin'
        RealmModel realm = session.getContext().getRealm();
        ClientModel realmMgmt = realm.getClientByClientId("realm-management");
        if (realmMgmt == null) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity("realm-management client not found in realm")
                    .build();
        }
        RoleModel manageUsers = realmMgmt.getRole("manage-users");
        RoleModel realmAdmin = realmMgmt.getRole("realm-admin");
        boolean authorized = (manageUsers != null && auth.getUser().hasRole(manageUsers))
                || (realmAdmin != null && auth.getUser().hasRole(realmAdmin));
        if (!authorized) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity("Insufficient permissions. 'manage-users' (or 'realm-admin') role required")
                    .build();
        }
        return null;
    }

    private UserModel resolveUser(RealmModel realm, String userId, String username) {
        UserModel user = null;
        if (!isBlank(userId)) {
            user = session.users().getUserById(realm, userId);
        }
        if (user == null && !isBlank(username)) {
            user = session.users().getUserByUsername(realm, username);
        }
        return user;
    }

    private Response createCredentialForUser(RealmModel realm, UserModel user, String deviceId, String deviceName, String deviceSecret) {
        // Enforce unique deviceId per user
        boolean exists = user.credentialManager()
                .getStoredCredentialsByTypeStream(DeviceSecretCredentialModel.TYPE)
                .map(DeviceSecretCredentialModel::createFromCredentialModel)
                .map(DeviceSecretCredentialModel::getDeviceSecretCredentialData)
                .map(DeviceSecretCredentialData::getDeviceId)
                .anyMatch(id -> deviceId.equals(id));
        if (exists) {
            return Response.status(Response.Status.CONFLICT).entity("Device with this deviceId already enrolled").build();
        }

        DeviceSecretCredentialModel model = DeviceSecretCredentialModel.createDeviceSecret(
                deviceId,
                deviceName != null ? deviceName : deviceId,
                deviceSecret
        );

        DeviceSecretCredentialProvider provider = (DeviceSecretCredentialProvider) session
                .getProvider(CredentialProvider.class, DeviceSecretCredentialProviderFactory.PROVIDER_ID);
        if (provider == null) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .entity("DeviceSecretCredentialProvider not available. Check SPI registration and deployment.")
                    .build();
        }
        provider.createCredential(realm, user, model);

        return Response.status(Response.Status.CREATED)
                .entity("Created device credential: " + model.getId())
                .build();
    }
}
