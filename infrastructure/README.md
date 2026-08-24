# Infrastructure

This directory contains all infrastructure-as-code and deployment configuration.

## Structure (Planned)

```
infrastructure/
├── docker/
│   ├── backend/        # Backend Dockerfile(s) and related config
│   └── frontend/       # Frontend Dockerfile(s) and related config
└── README.md           # This file
```

## Status

🚧 **Infrastructure configuration is planned for a later phase.**

The current `docker-compose.yml` at the project root provides a minimal
PostgreSQL development service for local development.

Full infrastructure configuration (Dockerfiles, orchestration, monitoring)
will be designed and implemented after System Design is finalized.

## Planned Contents (Post System Design)

- `docker/backend/Dockerfile` — Multi-stage build for Spring Boot API
- `docker/frontend/Dockerfile` — Multi-stage build for Vite + React (served via Nginx)
- Additional services as determined by System Design
