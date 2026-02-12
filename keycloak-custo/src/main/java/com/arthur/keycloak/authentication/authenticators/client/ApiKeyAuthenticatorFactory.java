package com.arthur.keycloak.authentication.authenticators.client;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.keycloak.Config;
import org.keycloak.authentication.ClientAuthenticator;
import org.keycloak.authentication.ClientAuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel.Requirement;
import org.keycloak.models.ClientModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.representations.idm.ClientRepresentation;
import org.keycloak.protocol.oidc.OIDCClientSecretConfigWrapper;
import org.keycloak.protocol.oidc.OIDCLoginProtocol;

public class ApiKeyAuthenticatorFactory implements ClientAuthenticatorFactory {

  @Override
  public ClientAuthenticator create(KeycloakSession session) {
    return new ApiKeyAuthenticator();
  }

  // Remove this method if it doesn't exist in your 26.2.7 interface:
  @Override
  public ClientAuthenticator create() {
    return new ApiKeyAuthenticator();
  }

  @Override
  public void init(Config.Scope config) {}

  @Override
  public void postInit(KeycloakSessionFactory factory) {}

  @Override
  public void close() {}

  @Override
  public String getId() {
    return ApiKeyAuthenticator.PROVIDER_ID;
  }

  @Override
  public String getDisplayType() {
    return "Client Id and API Key";
  }

  @Override
  public String getHelpText() {
    return "Validates confidential clients based on 'client_id' and 'api_key'.";
  }

  @Override
  public String getReferenceCategory() {
    return "client-auth";
  }

  @Override
  public Requirement[] getRequirementChoices() {
    return new Requirement[] { Requirement.REQUIRED, Requirement.ALTERNATIVE, Requirement.DISABLED };
  }

  @Override
  public boolean isUserSetupAllowed() {
    return false;
  }

  @Override
  public boolean isConfigurable() {
    return false;
  }

  @Override
  public List<ProviderConfigProperty> getConfigProperties() {
    return Collections.emptyList();
  }

  @Override
  public List<ProviderConfigProperty> getConfigPropertiesPerClient() {
    return Collections.emptyList();
  }

  @Override
  public Map<String, Object> getAdapterConfiguration(ClientModel client) {
    return Collections.emptyMap();
  }

  @Override
  public Set<String> getProtocolAuthenticatorMethods(String loginProtocol) {
    if (OIDCLoginProtocol.LOGIN_PROTOCOL.equals(loginProtocol)) {
      Set<String> results = new LinkedHashSet<>();
      results.add("client_api_key_post");
      results.add("client_api_key_basic");
      return results;
    }
    return Collections.emptySet();
  }
}