# LuxeRetail – Flash Sale Inventory & Order Microservices

Two independent Java 17 / Spring Boot REST microservices for a flash-sale retail scenario.

## Services

| Service | Port | Main endpoints |
|---|---:|---|
| Inventory Service | 8081 | `/api/inventory`, `/api/inventory/{id}`, `/api/inventory/deduct`, `/api/inventory/restore` |
| Order Service | 8082 | `/api/orders`, `/api/orders/{id}`, `/api/orders/{id}/cancel` |

The Order Service calls the Inventory Service using `INVENTORY_SERVICE_URL`. For local Docker Compose, this is configured to `http://inventory-service:8081`. In ECS Service Connect, configure it as `http://inventory-api:8081`.

## Run locally

Requirements: Java 17 and Docker Desktop.

```bash
docker compose up --build
```

Local endpoints:
- Inventory: `http://localhost:8083/api/inventory`
- Orders: `http://localhost:8084/api/orders`

## GitHub Actions CI/CD

The workflow `.github/workflows/ci.yml` performs:
1. Maven build and tests for both services.
2. SonarQube Cloud analysis and quality gate when `SONAR_TOKEN` is configured.
3. Docker image builds.
4. Trivy scans that fail the pipeline for fixable HIGH/CRITICAL findings.
5. Optional AWS ECR push and ECS deployment using GitHub OIDC.

Configure these GitHub repository variables after AWS resources exist:

- `AWS_ROLE_ARN` – IAM role trusted by GitHub OIDC.
- `AWS_REGION` – e.g. `ap-south-1`.
- `ECR_REPOSITORY_INVENTORY` – `luxeretail-inventory`.
- `ECR_REPOSITORY_ORDER` – `luxeretail-order`.
- `ECS_CLUSTER` – ECS cluster name.
- `ECS_SERVICE_INVENTORY` – Inventory ECS service name.
- `ECS_SERVICE_ORDER` – Order ECS service name.
- `DEPLOY_TO_ECS` – set to `true` only after ECS services and IAM role are ready.

Configure `SONAR_TOKEN` under GitHub repository Secrets to enable SonarQube analysis.

## AWS deployment notes

Use Amazon ECR for the two images and Amazon ECS Fargate for the services. Create an ECS Service Connect namespace and expose the Inventory Service as `inventory-api:8081`. Set the Order Service environment variable `INVENTORY_SERVICE_URL=http://inventory-api:8081`. Use an Application Load Balancer for public HTTP access. Keep the Order Service internal where possible.

The current sample configuration uses H2 in-memory databases. It is suitable for a demonstration but does not retain data after a task restart. For persistent production data, configure Amazon RDS for PostgreSQL and inject credentials through AWS Secrets Manager or Systems Manager Parameter Store. Do not commit secrets to Git.
