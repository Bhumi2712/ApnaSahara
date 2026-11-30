# Docker and deployment notes

## Local Compose

Requirements: Docker Engine and the Compose plugin. From the repository root:

```powershell
Copy-Item .env.example .env
docker compose config
docker compose up --build
```

The backend is published on `8000`; Nginx serves the web demo on `3000`. Compose DNS resolves the backend as `backend`; the Nginx `/api/` and `/health` locations proxy to that service. The web container waits until the backend health check passes. The backend health check reports Firebase status but remains healthy when Firebase is not configured (memory fallback mode).

No database volume is defined. The in-memory fallback loses all data on process restart. Firebase configuration is not mounted by default; this avoids requiring a credential file for a demo and means Firestore/FCM are unavailable unless configured separately. To use Firebase locally, mount the credential file read-only via an untracked Compose override and set `FIREBASE_CREDENTIALS_PATH` to its in-container path. Never bake or commit the credential into an image.

Set `SECRET_KEY` to a private random value even in shared environments. Production mode rejects the development placeholder/short JWT secret. Set `CORS_ORIGINS` to the exact browser origins, separated by commas. The default origins are local development only.

## Independent hosting

The frontend and API can be hosted separately:

1. Build `backend/` using `backend/Dockerfile`; start command is `uvicorn main:app --host 0.0.0.0 --port 8000` from the image working directory. Expose `/health` as the platform health check.
2. Set backend `APP_ENV=production`, `SECRET_KEY`, `CORS_ORIGINS`, and optional Firebase/LLM configuration in the hosting platform. Mount Firebase credentials as a secret only if needed.
3. Build `web-demo/` using `web-demo/Dockerfile`; Nginx forwards `/api/` and `/health` to a service named `backend`, which is appropriate only when both containers share a network with that DNS name. For independent hosts, configure an HTTPS reverse proxy to the API host or configure the frontend API base URL before adding backend calls. The current browser demo does not call the API for its contact/reminder demo state.
4. For Android builds targeting a deployed API, pass `-PAPNASAHARA_API_BASE_URL=https://<api-host>/api/`. Use HTTPS in production.

No hosting provider or public URL is configured here. Deployment is not complete until a platform is selected, secrets and allowed origins are set, services are deployed, and health/API/device flows are verified.

## Static validation

When Docker is unavailable, inspect Compose interpolation with `docker compose config` and build/run each image on a Docker-enabled machine. This project has no database volume because current backend persistence is Firebase-or-memory, not a local database container.
