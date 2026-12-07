# Docker Quick Start Guide

Follow these simple steps to build and run the **Mortgage Pricing Exception Service** using Docker—no local Java or Maven installation required.

---

## Prerequisites
- [Docker Desktop](https://www.docker.com/products/docker-desktop/) (or Docker Engine + Docker Compose) installed and running.
- Port `8080` free on your machine (if you already started the app locally with `./mvnw spring-boot:run`, stop it first before running the container).

---

## Option 1: Run with Docker Compose (Easiest — One Command)

Open a terminal in the `docker` folder (or run with `-f docker/docker-compose.yml` from the project root) and run:

```bash
docker compose up --build
```

From the project root:

```bash
docker compose -f docker/docker-compose.yml up --build
```

- **Run in the background (detached mode)**:
  ```bash
  docker compose up --build -d
  ```
- **View logs** (if running in detached mode):
  ```bash
  docker compose logs -f
  ```
- **Stop and remove the container**:
  ```bash
  docker compose down
  ```

---

## Option 2: Run with Plain Docker Commands

1. **Build the Docker image** from the project root (compiles the app, runs all tests, and packages the runtime image):
   ```bash
   docker build -f docker/Dockerfile -t mortgage-pricing-exception-service .
   ```

2. **Start the container**:
   ```bash
   docker run --rm -p 8080:8080 --name mortgage-pricing-exception-service mortgage-pricing-exception-service
   ```
   *(Use `-d` after `run` if you want it to run in the background, and stop it later with `docker stop mortgage-pricing-exception-service`.)*

---

## Verify the App is Running

Once you see `Started PricingExceptionApplication` in the logs, open these URLs in your browser:

- **Web UI**: [http://localhost:8080/](http://localhost:8080/)
- **Swagger UI (API Docs)**: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **H2 Database Console**: [http://localhost:8080/h2-console](http://localhost:8080/h2-console)
  - JDBC URL: `jdbc:h2:mem:pricingdb`
  - Username: `sa`
  - Password: *(leave blank)*

---

## Quick Troubleshooting

- **Port `8080` already in use**:
  Stop any local instance running on `8080`, or map a different host port (for example, `8081`):
  ```bash
  docker run --rm -p 8081:8080 mortgage-pricing-exception-service
  ```
  Then open `http://localhost:8081/`.
- **Data resets when the container stops**:
  This service uses an in-memory H2 database with Flyway seed data (`APP-1001`, `APP-1002`, `APP-1003`, `rm.anna`, `reviewer.erik`, `viewer.sara`) so every fresh container starts cleanly without external databases.
- **Line endings on Windows (`./mvnw: not found`)**:
  Ensure `mvnw` uses LF (`\n`) line endings rather than CRLF (`\r\n`) before building the Docker image.
