# kc-testing
Repo to test and demonstrate Keycloak and OAuth/OIDC related stuff

## Overview

This repository provides a complete setup for developing and testing custom Keycloak extensions (SPIs) with Docker support.

## Features

- Maven project structure for building Keycloak custom SPIs
- Docker Compose configuration for running Keycloak locally
- Example Event Listener SPI implementation
- PostgreSQL database integration
- Direct Grant Authenticator + custom credential (device secret)
- Realm-level REST enrollment endpoint secured for admin tokens
- **API Key Authentication**: Custom endpoint for JWT token issuance using API keys
- Comprehensive integration tests using Java 11+ HttpClient

## Prerequisites

- Java 17 or higher
- Maven 3.6 or higher
- Docker and Docker Compose

## Project Structure

```
.
├── pom.xml                           # Maven project configuration
├── docker-compose.yml                # Docker Compose configuration
├── src/
│   └── main/
│       ├── java/
│       │   └── com/example/keycloak/
│       │       └── events/           # Example Event Listener SPI
│       └── resources/
│           └── META-INF/services/    # SPI registration files
└── target/                           # Build output (generated)
```

## Getting Started

### Quick Start

For the fastest setup, use the provided start script:

```bash
./start.sh
```

This script will:
1. Check prerequisites (Java, Maven, Docker)
2. Build the extensions
3. Start Keycloak and PostgreSQL
4. Wait for Keycloak to be ready
5. Display access information

Alternatively, you can use Make commands:

```bash
make start    # Build and start everything
make logs     # View Keycloak logs
make restart  # Rebuild and restart Keycloak
make stop     # Stop all services
make help     # Show all available commands
```

### Manual Setup

### 1. Build the Extensions

First, build the custom Keycloak extensions:

```bash
mvn clean package
```

This will create `target/keycloak-extensions.jar` containing your custom SPIs.

### 2. Start Keycloak with Docker Compose

Start Keycloak and PostgreSQL:

```bash
docker-compose up -d
```

This will:
- Start Keycloak on http://localhost:8080
- Start PostgreSQL on localhost:5432
- Automatically load your custom extensions from `target/keycloak-extensions.jar`

### 3. Access Keycloak

- **URL**: http://localhost:8080
- **Admin Username**: `admin`
- **Admin Password**: `admin`

### 4. Verify Extension Loading

Check the Keycloak logs to verify your extensions are loaded:

```bash
docker-compose logs -f keycloak
```

Look for log messages related to your custom SPI providers.

## Developing Custom Extensions

### Example: Event Listener SPI

This repository includes an example Event Listener SPI that logs all user and admin events. The implementation consists of:

1. **Provider** (`CustomEventListenerProvider.java`): Implements the event handling logic
2. **Factory** (`CustomEventListenerProviderFactory.java`): Creates provider instances
3. **Registration** (META-INF/services): Registers the SPI with Keycloak

### Creating Your Own SPI

1. Create your SPI implementation in `src/main/java/com/example/keycloak/`
2. Implement the required provider and factory interfaces
3. Register your factory in `src/main/resources/META-INF/services/`
4. Rebuild with `mvn clean package`
5. Restart Keycloak with `docker-compose restart keycloak`

### Available SPI Types

Keycloak supports many SPI types:
- Event Listener
- Authentication
- User Storage
- Theme
- Protocol Mapper
- And many more...

See the [Keycloak SPI documentation](https://www.keycloak.org/docs/latest/server_development/) for details.

### Device secret enrollment API

This project adds a custom credential type (device secret) and exposes a realm-scoped REST API to enroll a device for a user. It requires an admin access token with realm-management roles.

THIS IS NOT PRODUCTION READY : 
- Storing device secret in plain text instead of hasing it properly
- Missing user management interfaces
- Add a required Action to allow management of it

- Base path: `/realms/{realm}/device-secret`
- New endpoint with user in URL:
	- POST `/realms/{realm}/device-secret/users/{userId}/enroll`
	- Body:
		`{ "deviceId": "<string>", "deviceName": "<optional string>", "deviceSecret": "<string>" }`
- Legacy endpoint (kept for compatibility):
	- POST `/realms/{realm}/device-secret/enroll`
	- Body:
		`{ "userId": "<user-id or omit if username>", "username": "<username or omit if userId>", "deviceId": "<string>", "deviceName": "<optional string>", "deviceSecret": "<string>" }`

Authorization
- Send `Authorization: Bearer <token>`
- Token must have either `realm-management` client role `manage-users` or `realm-admin` in the target realm.

Notes
- Keycloak does not provide a public SPI to add custom endpoints under `/admin` yet; the endpoint is exposed under the realm path and secured to admin tokens instead.
- Device IDs are enforced to be unique per user. Re-enrolling with the same `deviceId` returns HTTP 409.

## API Key Authentication

This project includes a custom API Key authentication endpoint that allows users to obtain JWT tokens using API keys instead of traditional username/password credentials.

### Overview

The API Key feature provides:
- Custom REST endpoint for API key authentication
- SHA-256 hashing of API keys for secure storage
- JWT token generation with custom claims (e.g., `merchant_id`)
- Support for different API key prefixes (`sk_live_`, `partner_sk_`)
- User attribute-based API key management

### Endpoint

**POST** `/realms/{realm}/protocol/openid-connect/token/apikey`

**Request Parameters:**
- `api_key`: The API key value (e.g., `sk_live_abc123...`)
- `client_id`: The client ID

**Example Request:**

```bash
curl -X POST "http://localhost:8080/realms/master/protocol/openid-connect/token/apikey" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "api_key=sk_live_abc123def456ghi789jkl" \
  -d "client_id=my-client"
```

**Response:**

```json
{
  "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCIgOiAiSldU...",
  "expires_in": 300,
  "refresh_expires_in": 1800,
  "refresh_token": "eyJhbGciOiJIUzI1NiIsInR5cCIgOiAiSldU...",
  "token_type": "Bearer",
  "id_token": "eyJhbGciOiJSUzI1NiIsInR5cCIgOiAiSldU...",
  "scope": "openid profile email"
}
```

The access token includes custom claims like `merchant_id` from user attributes.

### Client Setup

Clients must be configured to enable direct access grants and include protocol mappers for custom user attributes.

**Creating a client with protocol mappers:**

```bash
curl -X POST "http://localhost:8080/admin/realms/master/clients" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "clientId": "my-api-client",
    "enabled": true,
    "publicClient": true,
    "directAccessGrantsEnabled": true,
    "standardFlowEnabled": false,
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
  }'
```

**Protocol Mapper Configuration:**

The `oidc-usermodel-attribute-mapper` maps user attributes to JWT token claims:

- **name**: Display name of the mapper (e.g., `merchant_id`)
- **protocol**: Must be `openid-connect`
- **protocolMapper**: Use `oidc-usermodel-attribute-mapper` for user attributes
- **config.user.attribute**: Source user attribute name (e.g., `merchant_id`)
- **config.claim.name**: Target claim name in the JWT token (e.g., `merchant_id`)
- **config.access.token.claim**: Include in access tokens (`true`)
- **config.id.token.claim**: Include in ID tokens (`true`)
- **config.userinfo.token.claim**: Include in userinfo endpoint response (`true`)
- **config.jsonType.label**: Data type of the claim (`String`, `int`, `boolean`, etc.)

This ensures that the `merchant_id` user attribute is automatically included in all tokens issued for this client.

### User Setup

Users must have the following attributes set:
- `api_key_hash`: SHA-256 hash of the API key (hex encoded)
- `merchant_id`: Merchant identifier (included in JWT)

**Creating a user with API key:**

```bash
# 1. Generate API key and hash
API_KEY="sk_live_abc123def456ghi789jkl"
API_KEY_HASH=$(echo -n "$API_KEY" | openssl dgst -sha256 -hex | awk '{print $2}')

# 2. Create user via Keycloak Admin API
curl -X POST "http://localhost:8080/admin/realms/master/users" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "username": "api-user-001",
    "enabled": true,
    "credentials": [{
      "type": "password",
      "value": "'"${API_KEY}"'",
      "temporary": false
    }]
  }'

# 3. Update user with attributes (after getting user ID)
# See API_KEY_USAGE.md for complete examples
```

### Testing

Helper scripts are provided:
- `./test-api-key.sh`: Automated integration test (creates client, user, authenticates, cleans up)
- `./fetch-user.sh <username>`: View user details and attributes

See [API_KEY_USAGE.md](API_KEY_USAGE.md) for detailed usage examples and complete workflow.

### Security Considerations

- API keys are hashed using SHA-256 before storage
- Keys should follow the pattern: `sk_live_<random>` or `partner_sk_<random>`
- Store API keys securely and never commit them to version control
- Use HTTPS in production to prevent key interception
- Implement key rotation policies for production use

## API Key Authentication with User Profile

### Overview

The API key authentication now uses **Keycloak User Profile** for managed attributes instead of unmanaged user attributes. This provides better validation, permissions control, and integration with Keycloak's admin UI.

### Setup Process

#### 1. Configure User Profile (One-time per realm)

Run the configuration script to add managed attributes:

```bash
./configure-user-profile.sh
```

This script will:
- Add `api_key_hash` attribute (admin-only, stores SHA-256 hash)
- Add `merchant_id` attribute (visible to users, editable by admin)

#### 2. Create Users with API Keys

Once User Profile is configured, create users with attributes directly:

```bash
# Generate API key and hash
API_KEY="sk_live_abc123def456ghi789jkl"
API_KEY_HASH=$(echo -n "$API_KEY" | openssl dgst -sha256 -hex | awk '{print $2}')

# Create user with managed attributes
curl -X POST "http://localhost:8080/admin/realms/master/users" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "username": "api-user-001",
    "enabled": true,
    "credentials": [{
      "type": "password",
      "value": "'"${API_KEY}"'",
      "temporary": false
    }],
    "attributes": {
      "api_key_hash": ["'"${API_KEY_HASH}"'"],
      "merchant_id": ["merchant_12345"]
    }
  }'
```

### Benefits of User Profile Approach

1. **Declarative Schema**: Attributes are defined in the realm configuration
2. **Validation**: Built-in validation support for attribute values
3. **Permissions**: Fine-grained control over who can view/edit attributes
4. **UI Integration**: Attributes appear properly in Keycloak Admin Console
5. **API Consistency**: Uses standard Keycloak REST API patterns

### Key Differences from Unmanaged Attributes

| Aspect | Unmanaged Attributes | Managed (User Profile) |
|--------|---------------------|------------------------|
| Definition | No schema | Defined in User Profile |
| Validation | None | Configurable |
| Permissions | All or nothing | Per-attribute control |
| Admin UI | Generic display | Proper labels & groups |
| API | Same endpoint | Same endpoint, validated |

### Attribute Configuration

#### api_key_hash
- **Type**: String
- **Permissions**: Admin only (view & edit)
- **Purpose**: Stores SHA-256 hash of API key
- **Validation**: None (hash is always valid format)

#### merchant_id  
- **Type**: String
- **Permissions**: 
  - View: Admin & User
  - Edit: Admin only
- **Purpose**: Merchant identifier included in JWT tokens
- **Validation**: None (can be customized)

### Migration from Unmanaged Attributes

If you have existing users with unmanaged attributes:

1. Run `./configure-user-profile.sh` to add attribute definitions
2. Existing attribute values are preserved
3. New users must comply with User Profile schema
4. Optionally, update existing users to ensure compliance

### Troubleshooting User Profile

#### Attributes not appearing after user creation

**Cause**: User Profile not configured in realm

**Solution**: Run `./configure-user-profile.sh`

#### Permission denied when viewing attributes

**Cause**: Attribute permissions restrict access

**Solution**: Check User Profile configuration for attribute permissions

#### Validation errors when creating users

**Cause**: Attribute values don't match validation rules

**Solution**: Check User Profile configuration for required format/pattern

## Development Workflow

1. Make changes to your extension code
2. Rebuild: `mvn clean package`
3. Restart Keycloak: `docker-compose restart keycloak`
4. Test your changes in Keycloak admin console or through API calls

## Running Tests

### Java Integration Tests

Run the JUnit integration tests:

```bash
# Run all tests
mvn test

# Run specific test
mvn test -Dtest=ApiKeyEndpointIntegrationTest

# Or use Make target
make test
```

The integration tests will:
1. Get an admin token
2. Create a test client
3. Create a test user with API key credentials
4. Authenticate using the API key endpoint
5. Verify JWT token claims (merchant_id, username)
6. Clean up (delete user and client)

**Test Configuration:**

Set environment variables to customize test execution:

```bash
export KEYCLOAK_URL=http://localhost:8080
export REALM_NAME=master
export ADMIN_USERNAME=admin
export ADMIN_PASSWORD=admin

mvn test
```

### Bash Integration Tests

Run the shell script tests:

```bash
# Full integration test (creates client, user, authenticates, cleans up)
./test-api-key.sh

# Fetch user details and verify attributes
./fetch-user.sh <username>
```

### Test Output

Successful test output:

```
===========================================
API Key Endpoint Integration Test
===========================================

[1/5] Getting admin token...
✅ Admin token obtained

[2/5] Creating client...
✅ Client created: f5a1bcc6-39fd-41fc-832f-ea1343030537

[3/5] Creating user...
✅ User created: caf83782-9a21-4cc8-8d8a-4c7929427b12
  Setting user attributes...
✅ Attributes set successfully

[4/5] Authenticating with API key...
✅ Successfully obtained access token
  ✅ merchant_id: merchant_test_1764319509429 (matches)
  ✅ preferred_username: api-user-test_1764319509429 (matches)

[5/5] Cleanup...
✅ User deleted
✅ Client deleted

===========================================
✅ All tests completed successfully!
===========================================
```

## Stopping the Environment

To stop all services:

```bash
docker-compose down
```

To stop and remove all data (including PostgreSQL data):

```bash
docker-compose down -v
```

## Configuration

### Keycloak Configuration

Edit `docker-compose.yml` to customize:
- Admin credentials (`KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_PASSWORD`)
- Port mappings
- Database connection settings
- JVM options

### Maven Configuration

Edit `pom.xml` to:
- Change Keycloak version
- Add additional dependencies
- Modify Java version

## Troubleshooting

### Extension Not Loading

1. Check that `target/keycloak-extensions.jar` exists
2. Verify the JAR contains your classes: `jar tf target/keycloak-extensions.jar`
3. Check SPI registration files in META-INF/services
4. Review Keycloak logs: `docker-compose logs keycloak`

### Build Issues

1. Ensure Java 17+ is installed: `java -version`
2. Ensure Maven is installed: `mvn -version`
3. Clean and rebuild: `mvn clean package`

### Docker Issues

1. Ensure Docker is running: `docker info`
2. Check container status: `docker-compose ps`
3. View logs: `docker-compose logs`

## Resources

- [Keycloak Documentation](https://www.keycloak.org/documentation)
- [Keycloak Server Development Guide](https://www.keycloak.org/docs/latest/server_development/)
- [Keycloak GitHub Repository](https://github.com/keycloak/keycloak)

## License

This project is provided as-is for testing and demonstration purposes.
