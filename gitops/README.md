# GitOps Configuration & Sync Guide

All application configuration values (`app.pricing.*`, `server.port`, `spring.h2.console.*`, `spring.jpa.*`, `springdoc.*`) are externalized in Git under `gitops/` so changes are version-controlled, peer-reviewed, and auditable.

## Structure
- `gitops/config/base/pricing-config.yml` — shared defaults loaded via `spring.config.import` in [application.yml](../src/main/resources/application.yml).
- `gitops/config/environments/{local,dev,prod}/pricing-config.yml` — environment-specific overrides selected by `APP_ENV` (defaults to `local`).
- `gitops/k8s/` — Kustomize base + `dev`/`prod` overlays mounting the GitOps `ConfigMap` at `/config/pricing-config.yml` (`GITOPS_CONFIG_FILE`).
- `gitops/argocd/application.yaml` — declarative ArgoCD `Application` syncing `gitops/k8s/overlays/prod`.

## How Spring Boot Loads Values from GitOps
[application.yml](../src/main/resources/application.yml) imports:
1. `optional:file:./gitops/config/base/pricing-config.yml`
2. `optional:file:./gitops/config/environments/${APP_ENV:local}/pricing-config.yml`
3. `optional:file:${GITOPS_CONFIG_FILE:/config/pricing-config.yml}`

### Switch Environments Locally
```powershell
$env:APP_ENV = "prod"
.\mvnw.cmd spring-boot:run
```
Or pass a custom mounted GitOps config file path:
```powershell
$env:GITOPS_CONFIG_FILE = "./gitops/config/environments/prod/pricing-config.yml"
.\mvnw.cmd spring-boot:run
```
