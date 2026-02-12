package com.example.keycloak.apikey;

import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import com.example.keycloak.util.ApiKeyUtil;
import org.keycloak.common.ClientConnection;
import org.keycloak.events.EventBuilder;
import org.keycloak.models.*;
import org.keycloak.models.utils.KeycloakModelUtils;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;
import org.keycloak.protocol.oidc.TokenManager;
import org.keycloak.representations.AccessTokenResponse;
import org.keycloak.services.Urls;
import org.keycloak.services.managers.AuthenticationManager;
import org.keycloak.services.managers.AuthenticationSessionManager;
import org.keycloak.sessions.AuthenticationSessionModel;
import org.keycloak.sessions.RootAuthenticationSessionModel;

import java.util.Optional;

import static org.keycloak.models.UserSessionModel.SessionPersistenceState.TRANSIENT;


/**
 * JAX-RS resource for API key authentication and JWT issuance.
 * Exposes: POST /realms/{realm}/protocol/openid-connect/token/apikey
 */
@Path("/realms/{realm}/protocol/openid-connect/token/apikey")
public class ApiKeyEndpoint {

    private final KeycloakSession session;

    public ApiKeyEndpoint(KeycloakSession session) {
        this.session = session;
    }

    @POST
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.APPLICATION_JSON)
    public Response token(@PathParam("realm") String realmName,
                          @FormParam("api_key") String apiKey,
                          @FormParam("client_id") String clientId) {

        // 1. Lookup realm and client
        RealmModel realm = session.realms().getRealmByName(realmName);
        if (realm == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity("{\"error\":\"invalid_realm\"}").build();
        }

        // Set realm context for the session
        session.getContext().setRealm(realm);

        ClientModel client = session.clients().getClientByClientId(realm, clientId);
        if (client == null) {
            return Response.status(Response.Status.BAD_REQUEST).entity("{\"error\":\"invalid_client\"}").build();
        }

        // 2. Hash API key
        String apiKeyHash = ApiKeyUtil.hashApiKey(apiKey);

        // 3. Find user by API key hash (using custom credential or attribute)
        Optional<UserModel> user_maybe = session.users().searchForUserByUserAttributeStream(realm,"api_key_hash", apiKeyHash).findAny();
        if (user_maybe.isEmpty()) {
            return Response.status(Response.Status.UNAUTHORIZED).entity("{\"error\":\"invalid_api_key\"}").build();
        }
        UserModel user = user_maybe.get();
        if (!user.isEnabled()) {
            return Response.status(Response.Status.UNAUTHORIZED).entity("{\"error\":\"user_disabled\"}").build();
        }

        // 4. Create authentication session
        RootAuthenticationSessionModel rootAuthSession = new AuthenticationSessionManager(session).createAuthenticationSession(realm, false);
        AuthenticationSessionModel authSession = rootAuthSession.createAuthenticationSession(client);

        authSession.setAuthenticatedUser(user);
        authSession.setProtocol(OIDCLoginProtocol.LOGIN_PROTOCOL);
        authSession.setClientNote(OIDCLoginProtocol.ISSUER, Urls.realmIssuer(session.getContext().getUri().getBaseUri(), realm.getName()));
        authSession.setClientNote(OIDCLoginProtocol.SCOPE_PARAM, "openid");

        // 5. Create user session
        ClientConnection connection = session.getContext().getConnection();
        String sessionId = KeycloakModelUtils.generateId();
        UserSessionModel userSession = session.sessions().createUserSession(
                sessionId, 
                realm, 
                user, 
                user.getUsername(),
                connection.getRemoteAddr(), 
                "api-key-auth", 
                false, 
                null, 
                null, 
                TRANSIENT
        );

        // 6. Set client scopes and attach authentication session
        AuthenticationManager.setClientScopesInSession(session, authSession);
        ClientSessionContext clientSessionCtx = TokenManager.attachAuthenticationSession(session, userSession, authSession);


        // 8. Generate tokens
        TokenManager tokenManager = new TokenManager();
        EventBuilder eventBuilder = new EventBuilder(realm, session, connection);
        TokenManager.AccessTokenResponseBuilder responseBuilder = tokenManager
                .responseBuilder(realm, client, eventBuilder, session, userSession, clientSessionCtx);
        
        responseBuilder.generateAccessToken();
        
        
        AccessTokenResponse tokenResponse = responseBuilder
                .generateIDToken()
                .generateRefreshToken()
                .build();

        return Response.ok(tokenResponse).build();
    }

}
