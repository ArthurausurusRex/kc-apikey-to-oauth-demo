#!/bin/bash

# Script to configure User Profile with API Key attributes
# This script adds managed attributes to the User Profile configuration

KEYCLOAK_URL="${KEYCLOAK_URL:-http://localhost:8080}"
REALM_NAME="${REALM_NAME:-master}"
ADMIN_USERNAME="${ADMIN_USERNAME:-admin}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-admin}"

echo "=========================================="
echo "Configure User Profile for API Keys"
echo "=========================================="
echo "Keycloak URL: $KEYCLOAK_URL"
echo "Realm: $REALM_NAME"
echo ""

# Get admin token
echo "Getting admin token..."
ADMIN_TOKEN=$(curl -s -X POST "${KEYCLOAK_URL}/realms/master/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=${ADMIN_USERNAME}" \
  -d "password=${ADMIN_PASSWORD}" \
  -d "grant_type=password" \
  -d "client_id=admin-cli" | jq -r '.access_token')

if [ "$ADMIN_TOKEN" = "null" ] || [ -z "$ADMIN_TOKEN" ]; then
  echo "❌ Failed to get admin token"
  exit 1
fi
echo "✅ Admin token obtained"
echo ""

# Get current User Profile configuration
echo "Getting current User Profile configuration..."
CURRENT_PROFILE=$(curl -s -X GET "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users/profile" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Accept: application/json")

echo "✅ Retrieved current profile"
echo ""

# Add our custom attributes to the profile
echo "Adding API key attributes to User Profile..."

# Check if attributes already exist
if echo "$CURRENT_PROFILE" | jq -e '.attributes[] | select(.name == "api_key_hash")' > /dev/null 2>&1; then
  echo "⚠️  api_key_hash attribute already exists"
else
  # Add api_key_hash attribute
  CURRENT_PROFILE=$(echo "$CURRENT_PROFILE" | jq '.attributes += [{
    "name": "api_key_hash",
    "displayName": "API Key Hash",
    "validations": {},
    "permissions": {
      "view": ["admin"],
      "edit": ["admin"]
    },
    "multivalued": false
  }]')
  echo "✅ Added api_key_hash attribute"
fi

if echo "$CURRENT_PROFILE" | jq -e '.attributes[] | select(.name == "merchant_id")' > /dev/null 2>&1; then
  echo "⚠️  merchant_id attribute already exists"
else
  # Add merchant_id attribute
  CURRENT_PROFILE=$(echo "$CURRENT_PROFILE" | jq '.attributes += [{
    "name": "merchant_id",
    "displayName": "Merchant ID",
    "validations": {},
    "permissions": {
      "view": ["admin", "user"],
      "edit": ["admin"]
    },
    "multivalued": false
  }]')
  echo "✅ Added merchant_id attribute"
fi

echo ""
echo "Updating User Profile configuration..."

# Update the User Profile
HTTP_CODE=$(curl -s -w "%{http_code}" -o /tmp/profile_response.txt -X PUT \
  "${KEYCLOAK_URL}/admin/realms/${REALM_NAME}/users/profile" \
  -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  -H "Content-Type: application/json" \
  -d "$CURRENT_PROFILE")

if [ "$HTTP_CODE" = "200" ]; then
  echo "✅ User Profile updated successfully"
else
  echo "❌ Failed to update User Profile. HTTP Code: $HTTP_CODE"
  cat /tmp/profile_response.txt
  exit 1
fi

echo ""
echo "=========================================="
echo "✅ User Profile configured successfully!"
echo "=========================================="
echo ""
echo "The following attributes are now managed:"
echo "  - api_key_hash (admin only)"
echo "  - merchant_id (visible to users, editable by admin)"
echo ""
