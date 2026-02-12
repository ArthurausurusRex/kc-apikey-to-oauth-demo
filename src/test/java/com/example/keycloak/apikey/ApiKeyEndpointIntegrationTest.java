package com.example.keycloak.apikey;

import com.example.keycloak.util.ApiKeyUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class ApiKeyEndpointIntegrationTest {

    private static final String KEYCLOAK_URL = System.getenv().getOrDefault("KEYCLOAK_URL", "http://localhost:8080");
    private static final String REALM_NAME = System.getenv().getOrDefault("REALM_NAME", "master");
    private static final String ADMIN_USERNAME = System.getenv().getOrDefault("ADMIN_USERNAME", "admin");
    private static final String ADMIN_PASSWORD = System.getenv().getOrDefault("ADMIN_PASSWORD", "admin");
    
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static HttpClient httpClient;
    
    private static String adminToken;
    private static String clientId;
    private static String clientUuid;
    private static String apiKey;
    private static String apiKeyHash;
    private static String apiKeyId;
    private static String merchantId;
    private static String username;
    private static String userId;

    @BeforeAll
    public static void setup() {
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        
        // Generate test data
        long timestamp = System.currentTimeMillis();
        apiKey = "sk_live_test_" + timestamp;
        apiKeyHash = ApiKeyUtil.hashApiKey(apiKey);
        apiKeyId = "test_" + timestamp;
        merchantId = "merchant_test_" + timestamp;
        username = "api-user-" + apiKeyId;
        clientId = "test-client-" + timestamp;
        
        System.out.println("===========================================");
        System.out.println("API Key Endpoint Integration Test");
        System.out.println("===========================================");
        System.out.println("Keycloak URL: " + KEYCLOAK_URL);
        System.out.println("Realm: " + REALM_NAME);
        System.out.println("Client ID: " + clientId);
        System.out.println("Username: " + username);
        System.out.println("API Key: " + apiKey);
        System.out.println("===========================================");
    }

    @Test
    @Order(1)
    public void testGetAdminToken() throws Exception {
        
        String formData = String.format(
            "username=%s&password=%s&grant_type=password&client_id=admin-cli",
            ADMIN_USERNAME, ADMIN_PASSWORD
        );
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/realms/master/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formData))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), "Should get admin token");
        
        JsonNode json = objectMapper.readTree(response.body());
        adminToken = json.get("access_token").asText();
        
        assertNotNull(adminToken, "Admin token should not be null");
        assertFalse(adminToken.isEmpty(), "Admin token should not be empty");
        
        System.out.println("✅ Admin token obtained");
    }

    @Test
    @Order(2)
    public void testCreateClient() throws Exception {
        
        String clientJson = String.format("""
            {
                "clientId": "%s",
                "enabled": true,
                "publicClient": true,
                "directAccessGrantsEnabled": true,
                "standardFlowEnabled": false,
                "implicitFlowEnabled": false,
                "serviceAccountsEnabled": false,
                "redirectUris": ["*"],
                "webOrigins": ["*"],
                "protocolMappers": [
                    {
                        "name": "merchant_id",
                        "protocol": "openid-connect",
                        "protocolMapper": "oidc-usermodel-attribute-mapper",
                        "consentRequired": false,
                        "config": {
                            "userinfo.token.claim": "true",
                            "user.attribute": "merchant_id",
                            "id.token.claim": "true",
                            "access.token.claim": "true",
                            "claim.name": "merchant_id",
                            "jsonType.label": "String"
                        }
                    }
                ]
            }
            """, clientId);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/clients"))
                .header("Authorization", "Bearer " + adminToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(clientJson))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, response.statusCode(), "Should create client");
        
        // Get client UUID
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/clients?clientId=" + clientId))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        
        HttpResponse<String> getResponse = httpClient.send(getRequest, HttpResponse.BodyHandlers.ofString());
        JsonNode json = objectMapper.readTree(getResponse.body());
        clientUuid = json.get(0).get("id").asText();
        
        System.out.println("✅ Client created: " + clientUuid);
    }

    @Test
    @Order(3)
    public void testCreateUser() throws Exception {
        
        // Create user
        String userJson = String.format("""
            {
                "username": "%s",
                "enabled": true,
                "credentials": [{
                    "type": "password",
                    "value": "%s",
                    "temporary": false
                }]
            }
            """, username, apiKey);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/users"))
                .header("Authorization", "Bearer " + adminToken)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(userJson))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(201, response.statusCode(), "Should create user");
        
        // Get user ID
        HttpRequest getRequest = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/users?username=" + username))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        
        HttpResponse<String> getResponse = httpClient.send(getRequest, HttpResponse.BodyHandlers.ofString());
        JsonNode json = objectMapper.readTree(getResponse.body());
        userId = json.get(0).get("id").asText();
        
        System.out.println("✅ User created: " + userId);
        
        // Update user with attributes
        System.out.println("  Setting user attributes...");
        HttpRequest getUserRequest = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/users/" + userId))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        
        HttpResponse<String> getUserResponse = httpClient.send(getUserRequest, HttpResponse.BodyHandlers.ofString());
        JsonNode userNode = objectMapper.readTree(getUserResponse.body());
        
        ObjectNode objNode = (ObjectNode) userNode;
        ObjectNode attributes = objNode.putObject("attributes");
        ArrayNode apiKeyHashArray = attributes.putArray("api_key_hash");
        apiKeyHashArray.add(apiKeyHash);
        ArrayNode merchantIdArray = attributes.putArray("merchant_id");
        merchantIdArray.add(merchantId);
        
        HttpRequest updateRequest = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/admin/realms/" + REALM_NAME + "/users/" + userId))
                .header("Authorization", "Bearer " + adminToken)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(userNode)))
                .build();
        
        HttpResponse<String> updateResponse = httpClient.send(updateRequest, HttpResponse.BodyHandlers.ofString());
        assertEquals(204, updateResponse.statusCode(), "Should update user attributes");
        System.out.println("✅ Attributes set successfully");
    }

    @Test
    @Order(4)
    public void testAuthenticateWithApiKey() throws Exception {
        
        String formData = String.format("api_key=%s&client_id=%s", apiKey, clientId);
        
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(KEYCLOAK_URL + "/realms/" + REALM_NAME + "/protocol/openid-connect/token/apikey"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formData))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), "Should authenticate successfully");
        
        JsonNode json = objectMapper.readTree(response.body());
        String accessToken = json.get("access_token").asText();
        assertNotNull(accessToken, "Access token should not be null");
        assertFalse(accessToken.isEmpty(), "Access token should not be empty");
        
        System.out.println("✅ Successfully obtained access token");
        
        // Decode and verify token claims
        String[] parts = accessToken.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
        JsonNode tokenClaims = objectMapper.readTree(payload);
        
        String merchantIdInToken = tokenClaims.get("merchant_id").asText();
        String usernameInToken = tokenClaims.get("preferred_username").asText();
        
        assertEquals(merchantId, merchantIdInToken, "merchant_id should match");
        assertEquals(username, usernameInToken, "preferred_username should match");
        
        System.out.println("  ✅ merchant_id: " + merchantIdInToken + " (matches)");
        System.out.println("  ✅ preferred_username: " + usernameInToken + " (matches)");
    }

    
}
