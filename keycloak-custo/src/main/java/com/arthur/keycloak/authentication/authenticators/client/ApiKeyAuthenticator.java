package com.arthur.keycloak.authentication.authenticators.client;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jboss.logging.Logger;
import org.keycloak.OAuth2Constants;
import org.keycloak.authentication.AuthenticationFlowError;
import org.keycloak.authentication.ClientAuthenticationFlowContext;
import org.keycloak.authentication.authenticators.client.AbstractClientAuthenticator;
import org.keycloak.models.AuthenticationExecutionModel;
import org.keycloak.models.ClientModel;
import org.keycloak.protocol.oidc.OIDCClientSecretConfigWrapper;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.util.BasicAuthHelper;
import org.keycloak.utils.StringUtil;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.MultivaluedMap;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.HttpHeaders;

public class ApiKeyAuthenticator extends AbstractClientAuthenticator{
  private static final Logger LOG = Logger.getLogger(ApiKeyAuthenticator.class);
    public static final String PROVIDER_ID = "client-api-key";

    //For testing purposes let's first hardcode the APIKEy :
    private static final String API_KEY_PARAM = "api_key";

     @Override
  public void authenticateClient(ClientAuthenticationFlowContext context) {
    String clientId = null;
    String apiKey = null;

    String authorizationHeader = context.getHttpRequest().getHttpHeaders().getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION);

    MediaType mediaType = context.getHttpRequest().getHttpHeaders().getMediaType();
    boolean hasFormData = mediaType != null && mediaType.isCompatible(MediaType.APPLICATION_FORM_URLENCODED_TYPE);
    MultivaluedMap<String, String> formData = hasFormData ? context.getHttpRequest().getDecodedFormParameters() : null;

    if (authorizationHeader != null) {
      // For testing: use Basic auth password field as api key
      String[] usernameSecret = BasicAuthHelper.RFC6749.parseHeader(authorizationHeader);
      if (usernameSecret != null) {
        clientId = usernameSecret[0];
        apiKey = usernameSecret[1];
      } else {
        if (formData != null && !formData.containsKey(OAuth2Constants.CLIENT_ID)) {
          Response challengeResponse = Response.status(Response.Status.UNAUTHORIZED)
            .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"" + context.getRealm().getName() + "\"")
            .build();
          context.challenge(challengeResponse);
          return;
        }
      }
    }

    if (formData != null) {
      if (formData.containsKey(OAuth2Constants.CLIENT_ID)) {
        clientId = formData.getFirst(OAuth2Constants.CLIENT_ID);
      }
      if (formData.containsKey(API_KEY_PARAM)) {
        apiKey = formData.getFirst(API_KEY_PARAM);
      }
    }

    if (clientId == null) {
      clientId = context.getSession().getAttribute("client_id", String.class);
    }

    if (clientId == null) {
      Response challengeResponse = org.keycloak.authentication.authenticators.client.ClientAuthUtil.errorResponse(
        Response.Status.BAD_REQUEST.getStatusCode(),
        "invalid_client",
        "Missing client_id parameter"
      );
      context.challenge(challengeResponse);
      return;
    }

    context.getEvent().client(clientId);

    ClientModel client = context.getSession().clients().getClientByClientId(context.getRealm(), clientId);
    LOG.infof("ApiKeyAuthenticator invoked for clientId=%s (apiKeyPresent=%s)", clientId, apiKey != null);

    if (client == null) {
      context.failure(AuthenticationFlowError.CLIENT_NOT_FOUND, null);
      return;
    }

    context.setClient(client);
    context.getSession().getContext().setClient(client);
    LOG.infof("after set: context.getClient=%s sessionContextClient=%s",
  context.getClient() != null ? context.getClient().getClientId() : null,
  context.getSession().getContext().getClient() != null ? context.getSession().getContext().getClient().getClientId() : null
);
    if (!client.isEnabled()) {
      context.failure(AuthenticationFlowError.CLIENT_DISABLED, null);
      return;
    }

    // Optional: if you ONLY want confidential clients to use this, reject public clients here instead of success()
    if (client.isPublicClient()) {
      context.failure(AuthenticationFlowError.ACCESS_DENIED, null);
      return;
    }

    if (StringUtil.isBlank(apiKey)) {
      Response challengeResponse = org.keycloak.authentication.authenticators.client.ClientAuthUtil.errorResponse(
        Response.Status.UNAUTHORIZED.getStatusCode(),
        "unauthorized_client",
        "Invalid client or Invalid client credentials"
      );
      context.challenge(challengeResponse);
      return;
    }

    // Hardcoded validation for first test
    if (!"TEST_API_KEY".equals(apiKey)) {
      Response challengeResponse = org.keycloak.authentication.authenticators.client.ClientAuthUtil.errorResponse(
        Response.Status.UNAUTHORIZED.getStatusCode(),
        "unauthorized_client",
        "Invalid client or Invalid client credentials"
      );
      context.failure(AuthenticationFlowError.INVALID_CLIENT_CREDENTIALS, challengeResponse);
      return;
    }
    LOG.infof("Success");

    context.success();
  }

  @Override
  public String getDisplayType() {
    return "Client Id and API Key";
  }

  @Override
  public boolean isConfigurable() {
    return false;
  }

  @Override
  public AuthenticationExecutionModel.Requirement[] getRequirementChoices() {
    return REQUIREMENT_CHOICES;
  }

  @Override
  public String getHelpText() {
    return "Validates confidential clients based on 'client_id' and 'api_key' sent in request parameters or via Basic auth password (for testing).";
  }

  @Override
  public String getId() {
    return PROVIDER_ID;
  }

  @Override
  public Set<String> getProtocolAuthenticatorMethods(String loginProtocol) {
    if (OIDCLoginProtocol.LOGIN_PROTOCOL.equals(loginProtocol)) {
      Set<String> results = new LinkedHashSet<>();
      // This is optional, but helps document the supported “methods”
      results.add("client_api_key_post");
      results.add("client_api_key_basic");
      return results;
    }
    return Collections.emptySet();
  }

  // @Override
  // public String getProtocolAuthenticatorMethod(ClientRepresentation client) {
  //     return "client_api_key_post"
  // }

  @Override
  public boolean supportsSecret() {
    return false; // This is not the standard client_secret
  }

  @Override
  public List<ProviderConfigProperty> getConfigPropertiesPerClient() {
    return Collections.emptyList();
  }

  @Override
  public Map<String, Object> getAdapterConfiguration(ClientModel client) {
    // Do not expose API keys (should be shown only once at creation).
  return Collections.emptyMap();
  }

  @Override
  public List<ProviderConfigProperty> getConfigProperties() {
            return new LinkedList<>();

  }
}
