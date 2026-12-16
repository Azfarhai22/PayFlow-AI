# PayFlow AI

**AI-powered Payment and Transaction Management System** built using Java 21, Spring Boot 3, and a microservices architecture.

PayFlow AI aims to provide secure payment processing, wallet management, transaction tracking, and AI-powered financial insights.

## Project Architecture

The application follows a microservices architecture:

- **API Gateway** – Central entry point for client requests and JWT authentication.
- **Identity Service** – User registration, login, JWT authentication, and refresh-token management.
- **Wallet Service** – Wallet management, balance operations, transaction history, and idempotent debit/credit processing.
- **Payment Service** – Payment orchestration, payment status management, wallet integration, and recovery processing.
- **Frontend** – React-based fintech dashboard (in development).

## Current Progress

### Backend

- Identity Service with registration and login APIs.
- Password encryption using BCrypt.
- JWT access and refresh token authentication.
- API Gateway authentication and request routing.
- Wallet Service with balance management.
- Wallet idempotency and duplicate-request protection.
- Payment Service with payment orchestration.
- Secure service-to-service JWT authentication.
- Payment recovery worker with recovery leases.
- Payment ownership and authorization checks.
- Unit and integration testing using JUnit 5 and Mockito.

### Security & Testing

Latest individually executed service test results:

| Service | Tests Passed |
|---|---:|
| API Gateway | 23/23 |
| Identity Service | 40/40 |
| Wallet Service | 107/107 |
| Payment Service | 106/106 |
| **Total** | **276/276** |

*These are individual service test runs, not a single combined execution.*

## Tech Stack

### Backend
- Java 21
- Spring Boot 3
- Spring Security
- Spring Data JPA
- Spring Cloud Gateway
- REST APIs
- JWT Authentication
- Maven

### Database
- PostgreSQL

### Testing
- JUnit 5
- Mockito
- Spring Boot Test
- MockRestServiceServer

### Frontend
- React
- TypeScript
- Vite
- Tailwind CSS
- React Router
- Axios
- Recharts
- Lucide React

### Development & Deployment
- Git and GitHub
- Docker
- Docker Compose

## Identity Service API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/auth/register` | Register a new user |
| POST | `/api/v1/auth/login` | Authenticate user and generate JWT |
| POST | `/api/v1/auth/refresh` | Refresh authentication tokens |
| POST | `/api/v1/auth/logout` | Logout and revoke refresh token |

### Registration Request

```json
{
  "fullName": "Rahul Sharma",
  "email": "rahul@example.com",
  "password": "YourSecurePassword"
}
```

### Login Request

```json
{
  "email": "rahul@example.com",
  "password": "YourSecurePassword"
}
```

**Login Response:** Returns user details and authentication tokens.

## Project Goals

- Build a secure microservices-based payment platform.
- Implement reliable and idempotent financial transactions.
- Handle concurrent requests and payment recovery safely.
- Integrate AI for meaningful financial insights.
- Develop a premium fintech dashboard.
- Deploy a publicly accessible application.

## Development Status

<text>Backend security and core service development are progressing. Cross-service integration, coordinated public UUID migration, frontend integration, and AI functionality remain part of the development roadmap.</text>

---

**Project:** PayFlow AI
**Repository:** [Azfarhai22/PayFlow-AI](https://github.com/Azfarhai22/PayFlow-AI)