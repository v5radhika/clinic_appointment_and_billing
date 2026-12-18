# Production Deployment Guide

## 1. Prerequisites

- Docker & Docker Compose installed
- A domain name pointed to your server (e.g. `clinic.yourdomain.com`)
- SSL certificates for your domain (Let's Encrypt or purchased)

## 2. Configure Environment

```bash
cp .env.example .env
# Edit .env with real values:
#   DB_PASSWORD - strong database password
#   JWT_SECRET - 32+ character random string
#   ADMIN_EMAIL / ADMIN_PASSWORD - admin login credentials
```

Generate a strong JWT secret:
```bash
openssl rand -base64 32
```

## 3. SSL Certificates

Place your certificates in the `ssl/` directory:
```
ssl/
  clinic.crt
  clinic.key
```

For Let's Encrypt (free):
```bash
certbot certonly --standalone -d clinic.yourdomain.com
# Then copy the generated cert/key to ssl/
```

Update `nginx/default.conf` with your actual domain name instead of `clinic.local`.

## 4. Build & Run

```bash
# Build and start all services
docker compose up -d --build

# Check status
docker compose ps

# View logs
docker compose logs -f app
```

## 5. Access

- **Frontend UI:** https://clinic.yourdomain.com/
- **Swagger API docs:** https://clinic.yourdomain.com/swagger-ui/index.html
- **Health check:** https://clinic.yourdomain.com/actuator/health

**Default admin login:** `admin@clinic.local` / `Admin@12345` (change immediately)

## 6. First-Time Setup

1. Log in as admin
2. Change the admin password
3. Create staff accounts via the Staff page
4. Create services via the Services page
5. Set working hours for each staff member
6. Customers can then register and book appointments

## 7. Maintenance

```bash
# View logs
docker compose logs -f

# Restart app
docker compose restart app

# Stop all services
docker compose down

# Backup database
docker compose exec db pg_dump -U clinic clinic > backup_$(date +%F).sql
```

## 8. Security Checklist

- [ ] Change `JWT_SECRET` to a strong random value
- [ ] Change `ADMIN_PASSWORD` after first login
- [ ] Use HTTPS (SSL certificates configured)
- [ ] Restrict database access (not exposed to public internet)
- [ ] Set up regular database backups
- [ ] Monitor application logs for errors
- [ ] Keep Docker images and dependencies updated

## 9. CI/CD

GitHub Actions workflow is configured in `.github/workflows/ci.yml`. It runs on push/PR to `main`:
- Builds the project with Maven
- Runs unit + integration tests (Testcontainers PostgreSQL)
- Builds Docker image
- Runs OWASP dependency scan

Add the workflow file via GitHub UI if it wasn't pushed (PAT scope limitation).

## 10. Scaling

For multiple app instances behind a load balancer:
- Add ShedLock to `ReminderJob` to prevent duplicate reminder runs
- Use Redis for session/token caching if needed
- Use a managed PostgreSQL service (AWS RDS, Azure Database, etc.)
