#!/bin/bash

# Quick start script for Keycloak development environment

set -e

echo "=== Keycloak Extensions Quick Start ==="
echo ""

# Check prerequisites
echo "Checking prerequisites..."

if ! command -v java &> /dev/null; then
    echo "Error: Java is not installed. Please install Java 17 or higher."
    exit 1
fi

if ! command -v mvn &> /dev/null; then
    echo "Error: Maven is not installed. Please install Maven 3.6 or higher."
    exit 1
fi

if ! command -v docker &> /dev/null; then
    echo "Error: Docker is not installed. Please install Docker."
    exit 1
fi

echo "✓ Java: $(java -version 2>&1 | head -n 1)"
echo "✓ Maven: $(mvn -version | head -n 1)"
echo "✓ Docker: $(docker --version)"
echo ""

# Build extensions
echo "Building Keycloak extensions..."
mvn clean package -q
echo "✓ Extensions built successfully"
echo ""

# Start services
echo "Starting Keycloak and PostgreSQL..."
docker compose up
echo "✓ Services started"
echo ""

# Wait for Keycloak to be ready
echo "Waiting for Keycloak to be ready (this may take a minute)..."
TIMEOUT=360
ELAPSED=0
while ! docker compose exec -T keycloak curl -sf http://localhost:8080/health/ready > /dev/null 2>&1; do
    if [ $ELAPSED -ge $TIMEOUT ]; then
        echo "Error: Keycloak failed to start within ${TIMEOUT} seconds"
        echo "Check logs with: docker compose logs keycloak"
        exit 1
    fi
    sleep 5
    ELAPSED=$((ELAPSED + 5))
    echo -n "."
done
echo ""
echo "✓ Keycloak is ready"
echo ""

# Display access information
echo "=== Keycloak is running ==="
echo ""
echo "  Admin Console: http://localhost:8080"
echo "  Username: admin"
echo "  Password: admin"
echo ""
echo "To view logs:"
echo "  docker compose logs -f keycloak"
echo ""
echo "To stop:"
echo "  docker compose down"
echo ""
