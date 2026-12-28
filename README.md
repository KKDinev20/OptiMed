# OptiMed
[![CI](https://github.com/KKDinev20/OptiMed/actions/workflows/ci.yml/badge.svg)](https://github.com/KKDinev20/OptiMed/actions/workflows/ci.yml)
![Coverage](.github/badges/jacoco.svg)
![Branch coverage](.github/badges/branches.svg)
---
OptiMed is a healthcare management system for patients, doctors and admins. Patients book appointments and see their medical history, doctors manage their schedule, records and prescriptions, and admins oversee users and appointments.

It is made of two Spring Boot services:

- **`optimed`**: the main web app (server-rendered with Thymeleaf). It handles accounts, appointments, medical records, prescriptions and reviews.
- **`optimed-notifications`**: a small REST service that stores notifications for patients and doctors. The main app calls it over HTTP with OpenFeign.

## Architecture

```mermaid
flowchart LR
    B[Browser] -->|HTTP, Thymeleaf pages| M["optimed<br/>:8080"]
    M -->|OpenFeign REST calls| N["optimed-notifications<br/>:8081"]
    M --> DB1[(MySQL<br/>optimed)]
    N --> DB2[(MySQL<br/>optimed-notifications)]
```

Each service has its own database. The main app calls the notifications service synchronously, so if that service is down, the actions that send a notification (cancelling or rescheduling an appointment) fail too.

## Features

**Patients**
- Register, complete a profile and log in
- Find doctors by specialization and book an appointment in one of the doctor's time slots
- Reschedule or cancel their own appointments
- See their medical history and prescriptions
- Review doctors

**Doctors**
- Set their specialization, working days and time slots
- Approve, reject, cancel or reschedule appointments with their patients
- Add medical records and prescriptions for patients they treat
- See their own dashboard: today's, booked and cancelled appointments, upcoming appointments and notifications

**Admins**
- Dashboard with charts of appointments by status
- Manage users and appointments (edit, reschedule, cancel, delete)

**Notifications service**
- Stores the notifications the main app sends: cancelled and rescheduled appointments, and daily reminders
- REST API with HATEOAS links:

| Method | Path | Does |
|---|---|---|
| `POST` | `/api/notifications?email=…&message=…` | Create a notification |
| `GET` | `/api/notifications/email/{email}` | List notifications for one recipient |
| `POST` | `/api/notifications/register?email=…` | Register a recipient if they don't exist yet |

**Scheduled jobs** (in the main app)
- Every hour, appointments still unconfirmed 24 hours after their start time are cancelled
- Every day at 08:00, doctors are notified about tomorrow's appointments

## Security

- **Role-based access**: three roles (`ADMIN`, `DOCTOR`, `PATIENT`). URL rules in `SecurityConfig` and `@PreAuthorize` on each controller limit every area to its role.
- **Ownership checks**: role checks alone would let any doctor open any patient. `AccessGuard` checks that the logged-in user owns what they're accessing: a patient's own appointments, a doctor's own appointments and reviews, and records and prescriptions only for patients the doctor has an appointment with. Anything else returns **403**.
- **CSRF protection** on every form and JavaScript request.
- **Passwords** are hashed with BCrypt.
- **Sessions** are stored in MySQL with Spring Session JDBC, and each user can only be logged in once at a time.
- **No secrets in the repo**: database credentials come from environment variables.

## Tech stack

| Area | Used |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.4 (Web MVC, Security, Data JPA, Validation) |
| Service-to-service | Spring Cloud OpenFeign, Spring HATEOAS |
| Sessions | Spring Session JDBC |
| Database | MySQL 8, Hibernate |
| Frontend | Thymeleaf, Bootstrap 5, Chart.js |
| Testing | JUnit 5, Mockito, MockMvc, Spring Security Test |
| Build | Maven (wrapper included) |

## Running it locally

### Prerequisites

- Java 17
- MySQL 8, running on `localhost:3306`

You don't need to create the databases. Both services create their own (`optimed` and `optimed-notifications`) on first start.

### 1. Clone the repository

```bash
git clone https://github.com/KKDinev20/OptiMed
cd OptiMed
```

### 2. Set the environment variables

| Variable | Required | Default |
|---|---|---|
| `DB_PASSWORD` | Yes | (empty) |
| `DB_USERNAME` | No | `root` |
| `DB_URL` | No | the local database for each service |
| `NOTIFICATIONS_URL` | No | `http://localhost:8081` (used by the main app) |

macOS / Linux:

```bash
export DB_PASSWORD=your-mysql-password
```

Windows (PowerShell):

```powershell
$env:DB_PASSWORD = "your-mysql-password"
```

### 3. Start both services

Start the notifications service first, in its own terminal:

```bash
cd optimed-notifications
./mvnw spring-boot:run
```

Then the main app, in a second terminal:

```bash
cd optimed
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd` instead of `./mvnw`.

### 4. Open the app

- Web app: http://localhost:8088
- Notifications API: http://localhost:8081/api/notifications/email/{email}

### Demo accounts

An admin account is created on first start:

| Role | Username | Password |
|---|---|---|
| Admin | `admin` | `admin123` |

This is for local demos only; change it before deploying anywhere. To try the doctor and patient views, register an account and pick the role on the sign-up page. You'll be asked to complete your profile after the first login.

## Running the tests

```bash
cd optimed && ./mvnw test
cd ../optimed-notifications && ./mvnw test
```

The unit and MockMvc tests cover the service layer and controllers, including access checks. `OptimedApplicationTests` starts the whole app, so it needs MySQL running and `DB_PASSWORD` set.

## Project structure

```
OptiMed/
├── optimed/                      # main web app
│   └── src/main/java/com/optimed/
│       ├── client/               # Feign client for the notifications service
│       ├── config/               # database seeder (demo admin)
│       ├── dto/                  # request and response objects
│       ├── entity/               # JPA entities and enums
│       ├── exception/            # custom exceptions and global handler
│       ├── repository/           # Spring Data repositories
│       ├── scheduler/            # scheduled jobs
│       ├── security/             # Spring Security configuration
│       ├── service/              # business logic, including AccessGuard
│       └── web/                  # MVC and REST controllers
└── optimed-notifications/        # notifications REST service
```

## License

See [LICENSE](LICENSE).
