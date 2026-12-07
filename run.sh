#!/usr/bin/env bash
set -euo pipefail

export APP_ENV="${1:-${APP_ENV:-local}}"

echo "Starting Mortgage Pricing Exception Service (APP_ENV=${APP_ENV})..."
echo "Web Console : http://localhost:8080/"
echo "Runbook UI  : http://localhost:8080/runbook.html"
echo "Swagger UI  : http://localhost:8080/swagger-ui.html"
echo "H2 Console  : http://localhost:8080/h2-console"

chmod +x ./mvnw
exec ./mvnw spring-boot:run
