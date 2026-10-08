# Fashion E-Commerce Platform

**Development of a Personalized Fashion E-Commerce Web Platform with Product Recommendation System**

> 🏗️ **Current Status**: Initial project skeleton — architecture and system design in progress.

---

## Overview

A full-stack web application for fashion e-commerce with personalized user experience and an intelligent product recommendation system.

The platform will support:
- Product browsing, search, and filtering
- Shopping cart and order management
- User account and profile management
- Personalized product recommendations based on user behavior
- Admin dashboard for product and order management

> This repository is currently in the **skeleton phase**. Business features will be designed and implemented after Requirement Analysis and System Design are complete.

---

## Tech Stack

### Backend
| Technology | Version | Role |
|------------|---------|------|
| Java | 21 | Language |
| Spring Boot | 3.5.16 | Application framework |
| Maven | 3.x | Build tool |
| Spring Web | — | REST API |
| Spring Data JPA | — | Data access layer |
| Spring Security | — | Authentication & authorization |
| Spring Validation | — | Input validation |
| Flyway | — | Database migration |
| Lombok | — | Boilerplate reduction |
| PostgreSQL | 16 | Primary database |

### Frontend
| Technology | Version | Role |
|------------|---------|------|
| React | 18 | UI framework |
| TypeScript | 5.x | Language |
| Vite | 5.x | Build tool & dev server |

### Infrastructure (Planned)
| Technology | Role |
|------------|------|
| Docker | Containerization |
| Docker Compose | Local development orchestration |

> **Possible future additions** (pending System Design): Redis, RabbitMQ, object storage.

---

## Repository Structure

```
hcl-fashion-ecommerce/
├── backend/                        # Spring Boot API (Java 21, Maven)
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/conglapdev/fashionecommerce/
│   │   │   │   └── FashionEcommerceApplication.java
│   │   │   └── resources/
│   │   │       ├── application.yml          # Base config
│   │   │       ├── application-dev.yml      # Dev profile
│   │   │       ├── application-prod.yml     # Prod profile
│   │   │       └── db/migration/            # Flyway migrations (empty)
│   │   └── test/
│   │       ├── java/com/conglapdev/fashionecommerce/
│   │       │   └── FashionEcommerceApplicationTests.java
│   │       └── resources/
│   │           └── application-test.yml     # H2 in-memory for tests
│   ├── pom.xml
│   └── mvnw / mvnw.cmd
│
├── frontend/                       # Vite + React + TypeScript
│   ├── src/
│   │   ├── App.tsx
│   │   └── main.tsx
│   ├── package.json
│   └── vite.config.ts
│
├── infrastructure/                 # Infrastructure-as-code (planned)
│   ├── docker/
│   │   ├── backend/
│   │   └── frontend/
│   └── README.md
│
├── docs/                           # Project documentation
│   ├── mo-ta-do-an.md              # Project description (Vietnamese)
│   ├── PLAN-fashion-ecommerce.md   # Project plan
│   ├── requirements/               # Requirement analysis (planned)
│   ├── architecture/               # Architecture design (planned)
│   ├── database/                   # Database design (planned)
│   ├── api/                        # API design (planned)
│   ├── recommendation/             # Recommendation system design (planned)
│   └── diagrams/                   # UML / architecture diagrams (planned)
│
├── docker-compose.yml              # Local dev: PostgreSQL service
├── .env.example                    # Environment variable reference
└── README.md                       # This file
```

---

## Prerequisites

| Tool | Minimum Version | Notes |
|------|----------------|-------|
| Java (JDK) | 21 | [Download Temurin 21](https://adoptium.net/) |
| Node.js | 20.17+ | [Download Node.js](https://nodejs.org/) |
| npm | 9+ | Bundled with Node.js |
| Docker Desktop | Latest | [Download Docker](https://www.docker.com/products/docker-desktop/) |
| Git | Latest | |

---

## Getting Started

### 1. Clone the repository

```bash
git clone <repository-url>
cd hcl-fashion-ecommerce
```

### 2. Set up environment variables

```bash
cp .env.example .env
# Edit .env with your local values
```

### 3. Start the development database

```bash
docker compose up -d
```

> The PostgreSQL database will be available at `localhost:5432`.

### 4. Run the Backend

```bash
cd backend

# Windows
.\mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

> API will be available at `http://localhost:8080/api`

### 5. Run the Frontend

```bash
cd frontend
npm install
npm run dev
```

> Frontend dev server will be available at `http://localhost:5173`

### 6. Run Backend Tests

```bash
cd backend

# Windows
.\mvnw.cmd test

# macOS / Linux
./mvnw test
```

> Tests use H2 in-memory database — no PostgreSQL connection required.

---

## Product Data Pipeline

Seed data is crawled from Tiki (Vietnamese marketplace) so the catalog contains
real Vietnamese product names, prices, and seller photos.

| Script | Purpose |
|--------|---------|
| `scripts/crawl-tiki.js` | Crawl products + download images → `crawled_products.json` |
| `scripts/download-images.js` | Re-download images from `sourceUrl` (for a fresh clone) |
| `scripts/qa-report.js` | Generate `QA-REPORT.md` data-quality summary |
| `scripts/dry-run-seed.js` | Verify seed logic without touching the database |
| `scripts/seed-categories-brands.js` | Insert category tree + brands |
| `scripts/seed-products.js` | Insert products, variants, images, tags, inventory |

**Images are not committed** (632 MB). `crawled_products.json` *is* committed and
stores each image's `sourceUrl`, so a new machine can rebuild the image set:

```bash
node scripts/download-images.js      # idempotent — skips files already present
```

Seeding (after Flyway migrations have created the schema):

```bash
npm install pg                       # once
node scripts/dry-run-seed.js         # sanity check, no DB writes
node scripts/seed-categories-brands.js
node scripts/seed-products.js
```

The scripts read `DATABASE_URL` when provided, otherwise they reuse the same
`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD` values as the backend.
Cloudinary requires `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and
`CLOUDINARY_API_SECRET`.

When the deterministic assets already exist in `hcl-fashion/products`, restore
their database references without uploading, overwriting, or deleting assets:

```powershell
$env:CLOUDINARY_REUSE_EXISTING='true'
node scripts/seed-products.js
```

---

## Project Status

| Phase | Status |
|-------|--------|
| Project Skeleton | ✅ Complete |
| Requirement Analysis | 🔄 In Progress |
| System Architecture Design | ⏳ Planned |
| Database Design | ⏳ Planned |
| API Design | ⏳ Planned |
| Backend Implementation | ⏳ Planned |
| Frontend Implementation | ⏳ Planned |
| Recommendation System | ⏳ Planned |
| Testing | ⏳ Planned |
| Deployment | ⏳ Planned |

---

## Author

**Hoàng Công Lập**

---

*This project is a university graduation thesis.*
