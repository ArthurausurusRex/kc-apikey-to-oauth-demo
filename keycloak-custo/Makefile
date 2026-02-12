.PHONY: help build clean start stop restart logs shell test

help: ## Show this help message
	@echo "Available targets:"
	@grep -E '^[a-zA-Z_-]+:.*?## .*$$' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*?## "}; {printf "  %-15s %s\n", $$1, $$2}'

build: ## Build the Keycloak extensions
	mvn clean package

clean: ## Clean build artifacts
	mvn clean
	rm -rf target/

test: ## Run integration tests
test: restart
	./configure-user-profile.sh
	mvn test -DskipTests=false

start: build ## Build extensions and start Keycloak with Docker Compose
	docker compose up -d
	@echo "Waiting for Keycloak to start..."
	@timeout 120 sh -c 'until docker compose exec -T keycloak curl -sf http://localhost:8080/health/ready > /dev/null 2>&1; do sleep 2; done' || echo "Timeout waiting for Keycloak"
	@echo ""
	@echo "Keycloak is running at http://localhost:8080"
	@echo "Admin credentials: admin / admin"

stop: ## Stop all services
	docker compose down

restart: ## Restart Keycloak service (useful after rebuilding extensions)
	mvn clean package
	docker compose restart keycloak
	@echo "Waiting for Keycloak to restart..."
	@sleep 10

logs: ## Show Keycloak logs
	docker compose logs -f keycloak

shell: ## Open a shell in the Keycloak container
	docker compose exec keycloak /bin/bash

ps: ## Show running containers
	docker compose ps

rebuild: clean build restart ## Clean, rebuild, and restart everything
